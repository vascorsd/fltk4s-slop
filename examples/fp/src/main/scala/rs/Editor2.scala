// Ported from fltk-rs `fltk/examples/editor2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/editor2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Editor2.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{Deferred, IO, Resource}
import cats.syntax.all.*
import fs2.concurrent.SignallingRef
import java.nio.file.{Files, Path}

import fltk.{App, FileDialogType, Key, MenuFlag, Printer, Shortcut}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/editor2.rs ("RustyEd"): an editor driven by messages,
  * with save state shown in the title and menu, file dialogs and printing.
  *
  * Rust's channel + `while app.wait() { r.recv() }` is the merged stream of
  * the menu's items, the editor's edits and the window's close requests,
  * handled one at a time by `handle`. The state (modified? which file?) is a
  * `SignallingRef`; dialogs are `gui.modal` calls, file I/O is IO. Quitting
  * completes `done` instead of calling `App.quit()`. Drag-and-drop is the
  * same core hook as in rs/editor.
  *
  * Deviation: upstream panics when saving fails (`unwrap`); here an alert
  * says so and the text stays unsaved.
  *
  * Save's inactive state and Quit's red label are set through `MenuItem`
  * setters, as upstream does. The macOS menu bar ignores those (see "The
  * macOS menu bar ignores item setters" in docs/manual/gotchas.md): FLTK's
  * menu array changes, and the self-test checks that, but the native menu
  * keeps showing the state of the last `add`.
  */
object Editor2 extends harness.FpExample:
  def name    = "rs/editor2"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Editor2.scala")

  enum Message:
    case Changed, New, Open, Save, SaveAs, Print, Quit, Cut, Copy, Paste, About

  final case class State(modified: Boolean, filename: Option[Path]):
    def displayName: String = filename.map(_.toString).getOrElse("(Untitled)")

  /** MyMenu. Ctrl as in upstream; on macOS `Shortcut.Command` (Cmd) is the usual choice. */
  val Menu: List[MenuEntry[Message]] =
    import Message.*
    List(
      MenuEntry("&File/&New...\t", New, Shortcut.Ctrl + Key.fromChar('n')),
      MenuEntry("&File/&Open...\t", Open, Shortcut.Ctrl + Key.fromChar('o')),
      MenuEntry("&File/&Save\t", Save, Shortcut.Ctrl + Key.fromChar('s')),
      MenuEntry("&File/Save &as...\t", SaveAs, Shortcut.Ctrl + Key.fromChar('w')),
      MenuEntry("&File/&Print...\t", Print, Shortcut.Ctrl + Key.fromChar('p'), MenuFlag.MenuDivider),
      MenuEntry("&File/&Quit\t", Quit, Shortcut.Ctrl + Key.fromChar('q')),
      MenuEntry("&Edit/Cu&t\t", Cut, Shortcut.Ctrl + Key.fromChar('x')),
      MenuEntry("&Edit/&Copy\t", Copy, Shortcut.Ctrl + Key.fromChar('c')),
      MenuEntry("&Edit/&Paste\t", Paste, Shortcut.Ctrl + Key.fromChar('v')),
      MenuEntry("&Help/&About\t", About)
    )

  /** MyEditor */
  private def myEditor(buf: fltk.TextBuffer): fltk.TextEditor =
    val editor = fltk.TextEditor(5, 35, 790, 560)
    editor.setBuffer(buf)
    if scala.util.Properties.isMac then editor.resize(5, 5, 790, 590)
    editor.scrollbarSize = 15
    editor.textFont = Font.Courier
    editor.linenumberWidth = 32
    editor.linenumberFgColor = Color(0x008b_8386)
    editor.when = CallbackTrigger.Changed
    editor

  final case class Ui(
      mainWin: Window,
      menu: Widget[fltk.SysMenuBar],
      editor: Widget[fltk.TextEditor],
      buf: fltk.TextBuffer,
      printable: fltk.TextDisplay,
      state: SignallingRef[IO, State],
      handled: SignallingRef[IO, Int],
      done: Deferred[IO, Unit],
      failed: IO[Nothing]
  )

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _       <- Resource.eval(gui.exec { App.setScheme(Scheme.Gtk); App.setBackground(211, 211, 211) })
      buf     <- Resource.make(gui.exec { val b = fltk.TextBuffer(); b.tabDistance = 4; b })(b => gui.exec(b.close()))
      mainWin <- gui.window { val w = fltk.Window().withSize(800, 600).withLabel("RustyEd"); w.centerScreen(); w }
      menu    <- mainWin.child { val m = fltk.SysMenuBar().withSize(800, 35); m.box = BoxType.FlatBox; m }
      items   <- menu.subscribeItems(Menu)
      _       <- Resource.eval(menu.exec(_.findItem("&File/&Save\t").get.deactivate()))
      editor  <- mainWin.child { val e = myEditor(buf); Editor.handleDragDrop(e); e }
      // only resize editor, not the menu bar
      _       <- Resource.eval(mainWin.exec { w => w.makeResizable(true); w.resizable(editor.core) } >> mainWin.show)
      // What shows when we attempt to print (a widget of its own, no parent)
      printable <- Resource.make(gui.exec(fltk.Group.unparented {
                     val p = fltk.TextDisplay()
                     p.box = BoxType.NoBox
                     p.scrollbarSize = 0
                     p.setBuffer(buf)
                     p
                   }))(p => gui.exec(p.delete()))
      edits   <- editor.subscribeCallbacks(_ => Message.Changed)
      quits   <- mainWin.subscribeCallbacks(_ => App.event == Event.Close).map(_.filter(identity).as(Message.Quit))
      state   <- Resource.eval(SignallingRef[IO].of(State(modified = false, filename = None)))
      handled <- Resource.eval(SignallingRef[IO].of(0))
      done    <- Resource.eval(Deferred[IO, Unit])
      ui0      = Ui(mainWin, menu, editor, buf, printable, state, handled, done, IO.never)
      failed  <- harness.Logic(
                   items.merge(edits).merge(quits).foreach(m => handle(gui, ui0)(m) >> handled.update(_ + 1)).compile.drain)
    yield ui0.copy(failed = failed)

  private def markSaved(ui: Ui, file: Path): IO[Unit] =
    ui.state.set(State(modified = false, filename = Some(file))) >> ui.menu.exec { m =>
      m.findItem("&File/&Save\t").get.deactivate()
      m.findItem("&File/&Quit\t").get.labelColor = Color.Black
    }

  /** Writes the buffer to `file` and marks it saved; on failure shows an alert. True if saved. */
  private def saveTo(gui: Gui, ui: Ui, file: Path): IO[Boolean] =
    gui.exec(ui.buf.saveFile(file.toString)).attempt.flatMap {
      case Right(_) => markSaved(ui, file) >> ui.mainWin.setLabel(s"$file - RustyEd").as(true)
      case Left(e: java.io.IOException) => gui.alert(s"An issue occured while saving the file: $e").as(false)
      case Left(e)                      => IO.raiseError(e)
    }

  /** "Save": saves to the current file, or asks for one. True if saved. */
  private def saveFile(gui: Gui, ui: Ui): IO[Boolean] =
    ui.state.get.flatMap(_.filename match
      case Some(f) => saveTo(gui, ui, f)
      case None    => saveFileAs(gui, ui))

  /** "Save As...", or "Save" when no file is set yet. True if saved. */
  private def saveFileAs(gui: Gui, ui: Ui): IO[Boolean] =
    gui.modal(Editor.nfcGetFile(FileDialogType.BrowseSaveFile)).flatMap {
      case Some(c) => saveTo(gui, ui, c)
      case None    => IO.pure(false)
    }

  private def print(ui: Ui): Unit =
    val (buf, printable) = (ui.buf, ui.printable)
    val printer = Printer()
    try
      if printer.beginJob(0).isDefined then
        val (w, h) = printer.printableRect
        printable.setSize(w - 40, h - 40)
        // Needs cleanup
        val lineCount = printable.countLines(0, buf.length, true) / 45
        for i <- 0 to lineCount do
          printable.scroll(45 * i, 0)
          printer.beginPage()
          printer.printWidget(printable, 20, 20)
          printer.endPage()
        printer.endJob()
    finally printer.close()

  def handle(gui: Gui, ui: Ui)(msg: Message): IO[Unit] =
    import Message.*
    import ui.{buf, state, menu, mainWin}
    val quit = ui.done.complete(()).void
    msg match
      case Changed =>
        state.get.flatMap { s =>
          (state.update(_.copy(modified = true)) >> menu.exec { m =>
            m.findItem("&File/&Save\t").get.activate()
            m.findItem("&File/&Quit\t").get.labelColor = Color.Red
          } >> mainWin.setLabel(s"* ${s.displayName} - RustyEd")).whenA(!s.modified)
        }
      case New =>
        gui.exec(buf.text).flatMap { t =>
          // choice2, not choice: Esc or closing the dialog gives None. With
          // choice it gives 0, here "&Yes", which would clear the buffer.
          gui.modal(fltk.Dialog.choice2("File unsaved, Do you wish to continue?", "&Yes", "&No!"))
            .flatMap(c => gui.exec(buf.text = "").whenA(c.contains(0))).whenA(t != "")
        }
      case Open =>
        gui.modal(Editor.nfcGetFile(FileDialogType.BrowseFile)).flatMap(_.traverse_ { c =>
          if Files.exists(c) then
            gui.exec(buf.loadFile(c.toString)).attempt.flatMap {
              case Right(_)                       => state.update(_.copy(filename = Some(c)))
              case Left(e: java.io.IOException)   => gui.alert(s"An issue occured while loading the file: $e")
              case Left(e)                        => IO.raiseError(e)
            }
          else gui.alert("File does not exist!")
        })
      case Save   => saveFile(gui, ui).void
      case SaveAs => saveFileAs(gui, ui).void
      case Print  => gui.modal(print(ui))
      case Quit =>
        state.get.flatMap { s =>
          if s.modified then
            // choice2: Esc or closing the dialog (None) cancels the quit
            gui.modal(fltk.Dialog.choice2("Would you like to save your work?", "&Yes", "&No")).flatMap {
              case Some(0) => saveFile(gui, ui).flatMap(quit.whenA(_))
              case Some(1) => quit
              case _       => IO.unit
            }
          else quit
        }
      case Cut   => ui.editor.exec(_.cut())
      case Copy  => ui.editor.exec(_.copy())
      case Paste => ui.editor.exec(_.paste())
      case About => gui.message("This is an example application written in Rust and using the FLTK Gui library.")

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.done.get, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def item[A](path: String)(f: fltk.MenuItem => A): IO[A] = menu.exec(m => f(m.findItem(path).get))
    for
      a <- item("&File/&Save\t")(_.active)
      _ <- Check(!a, "Save starts inactive")
      l <- mainWin.label
      _ <- Check(l == "RustyEd", l)
      n <- handled.get
      // type: the editor's callback sends Changed
      l <- editor.exec { e => buf.text = "hello world"; e.doCallback(); mainWin.core.label }
      _ <- Check(l == "RustyEd", "messages are handled later, by the stream")
      // (Cut, Copy and Paste aren't run: they use the system clipboard, which a
      // test must not change.)
      _ <- menu.exec(m => for p <- List("Cu&t", "&Copy", "&Paste") do assert(m.findItem(s"&Edit/$p\t").isDefined, p))
      // (the core version checks the rest in finalCheck)
      _ <- IO.race(handled.waitUntil(_ >= n + 1), failed)
      s <- state.get
      _ <- Check(s.modified, "not modified")
      l <- mainWin.label
      _ <- Check(l == "* (Untitled) - RustyEd", s"title '$l'")
      a <- item("&File/&Save\t")(_.active)
      _ <- Check(a, "Save active once modified")
      c <- item("&File/&Quit\t")(_.labelColor)
      _ <- Check(c == Color.Red, s"quit color $c")
      t <- gui.exec(buf.text)
      _ <- Check(t == "hello world", s"buffer '$t'")
    yield ()
