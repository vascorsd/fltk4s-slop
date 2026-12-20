// Ported from fltk-rs `fltk/examples/editor.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/editor.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Editor.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{Deferred, IO, Resource}
import cats.effect.std.Queue
import cats.syntax.all.*
import fs2.concurrent.SignallingRef
import java.nio.file.{Files, Path, Paths}

import fltk.{App, Dialog, FileDialogOptions, FileDialogType, FlexType, Key, MenuFlag, NativeFileChooser, Shortcut}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/editor.rs ("Ted"): a minimal text editor with a system
  * menu bar, file dialogs and drag-and-drop of files.
  *
  * The menu items, the editor's edits and the window's close requests are
  * one stream of messages, handled one at a time (like the original's
  * callbacks, which run one at a time); dialogs are `gui.modal` calls and
  * file I/O is IO. The state (saved? which file?) is a `SignallingRef`.
  * Quitting completes `done` instead of calling `App.quit()`.
  *
  * Drag-and-drop stays a core `handle` hook: FLTK needs its answer (accept
  * the drop?) synchronously.
  *
  * Deviation: upstream's "Save" never marks the text saved, and its "Save as"
  * marks it saved even when the write failed (the error is dropped). Here both
  * mark it saved only after a successful write, and show an alert on failure.
  */
object Editor extends harness.FpExample:
  def name    = "rs/editor"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Editor.scala")

  private val Width  = 800
  private val Height = 600

  enum Msg:
    case New, Open, Save, SaveAs, Quit, Cut, Copy, Paste, About, Edited

  /** The core version's `State` (its buffer is the editor's).
    * @param currentFile None until a file is opened or saved; the core
    *                    version starts with `Paths.get("")`, the current
    *                    directory, which "Save" then tries (and fails) to write
    */
  final case class State(saved: Boolean, currentFile: Option[Path])

  // Ctrl as in upstream; on macOS `Shortcut.Command` (Cmd) is the usual choice.
  val Menu: List[MenuEntry[Msg]] = List(
    MenuEntry("&File/&New...\t", Msg.New, Shortcut.Ctrl + Key.fromChar('n')),
    MenuEntry("&File/&Open...\t", Msg.Open, Shortcut.Ctrl + Key.fromChar('o')),
    MenuEntry("&File/&Save\t", Msg.Save, Shortcut.Ctrl + Key.fromChar('s')),
    MenuEntry("&File/Save &as...\t", Msg.SaveAs, Shortcut.Ctrl + Key.fromChar('w'), MenuFlag.MenuDivider),
    MenuEntry("&File/&Quit\t", Msg.Quit, Shortcut.Ctrl + Key.fromChar('q')),
    MenuEntry("&Edit/Cu&t\t", Msg.Cut, Shortcut.Ctrl + Key.fromChar('x')),
    MenuEntry("&Edit/&Copy\t", Msg.Copy, Shortcut.Ctrl + Key.fromChar('c')),
    MenuEntry("&Edit/&Paste\t", Msg.Paste, Shortcut.Ctrl + Key.fromChar('v')),
    MenuEntry("&Help/&About\t", Msg.About)
  )

  /** A native file dialog (GUI thread, blocking: run it with `gui.modal`). */
  private[rs] def nfcGetFile(mode: FileDialogType): Option[Path] =
    val nfc = NativeFileChooser(mode)
    try
      if mode == FileDialogType.BrowseSaveFile then nfc.setOption(FileDialogOptions.SaveAsConfirm)
      else if mode == FileDialogType.BrowseFile then
        nfc.setOption(FileDialogOptions.NoOptions)
        nfc.filter = "*.{txt,rs,toml}"
      try
        nfc.show() match
          case NativeFileChooser.Result.Picked =>
            nfc.filename.filter(_.nonEmpty) match
              case None       => Dialog.alert("Please specify a file!"); None
              case Some(name) => Some(Paths.get(name))
          case NativeFileChooser.Result.Cancelled => None
      catch case e: IllegalStateException => Console.err.println(e.getMessage); None
    finally nfc.close()

  /** Rust's `handle_drag_drop`: loads a file dropped on the editor. */
  private[rs] def handleDragDrop(editor: fltk.TextEditor): Unit =
    var dnd      = false
    var released = false
    val buf      = editor.buffer.get
    editor.handle { (_, ev) =>
      ev match
        case Event.DndEnter => dnd = true; true
        case Event.DndDrag  => true
        case Event.DndRelease => released = true; true
        case Event.Paste if dnd && released =>
          val path = Paths.get(App.eventText.trim.replace("file://", ""))
          // nonEmpty: Paths.get("") is the current directory, which exists
          if path.toString.nonEmpty && Files.exists(path) then
            // a timeout, to avoid pasting the path into the buffer
            App.addTimeout(0.0) { _ =>
              try buf.loadFile(path.toString)
              catch case e: java.io.IOException => Dialog.alert(s"An issue occured while loading the file: $e")
            }
          dnd = false
          released = false
          true
        case Event.Paste    => false
        case Event.DndLeave => dnd = false; released = false; true
        case _              => false
    }

  final case class Ui(
      win: Window,
      menu: Widget[fltk.SysMenuBar],
      ed: Widget[fltk.TextEditor],
      buf: fltk.TextBuffer,
      state: SignallingRef[IO, State],
      handled: SignallingRef[IO, Int],
      done: Deferred[IO, Unit],
      failed: IO[Nothing]
  )

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.exec { App.setScheme(Scheme.Oxy); App.getSystemColors() })
      buf   <- Resource.make(gui.exec { val b = fltk.TextBuffer(); b.tabDistance = 4; b })(b => gui.exec(b.close()))
      win   <- gui.window { val w = fltk.Window().withSize(Width, Height).withLabel("Ted"); w.xclass = "ted"; w }
      col   <- win.child { val c = fltk.Flex(0, 0, Width, Height).withType(FlexType.Column.code); c.pad = 0; c }
      menu  <- col.child(fltk.SysMenuBar())
      items <- menu.subscribeItems(Menu)
      _     <- Resource.eval(menu.exec(_.findItem("&File/&Quit\t").foreach(_.labelColor = Color.Red)))
      ed    <- col.child {
                 val e = fltk.TextEditor()
                 e.setBuffer(buf)
                 e.linenumberWidth = 40
                 e.textFont = Font.Courier
                 e.when = CallbackTrigger.Changed
                 handleDragDrop(e)
                 e
               }
      _     <- Resource.eval(win.exec(_.resizable(col.core)) >> col.exec(_.fixed(menu.core, 30)))
      _     <- Resource.eval(win.show)
      edits <- ed.subscribeCallbacks(_ => Msg.Edited)
      // only the window manager's close (not Esc) asks to quit
      quits <- win.subscribeCallbacks(_ => App.event == Event.Close).map(_.filter(identity).as(Msg.Quit))
      state   <- Resource.eval(SignallingRef[IO].of(State(saved = true, currentFile = None)))
      handled <- Resource.eval(SignallingRef[IO].of(0))
      done    <- Resource.eval(Deferred[IO, Unit])
      ui0      = Ui(win, menu, ed, buf, state, handled, done, IO.never)
      failed  <- harness.Logic(
                   items.merge(edits).merge(quits).foreach(m => handle(gui, ui0)(m) >> handled.update(_ + 1)).compile.drain)
    yield ui0.copy(failed = failed)

  private def handle(gui: Gui, ui: Ui)(msg: Msg): IO[Unit] =
    import ui.{buf, state}
    def quit: IO[Unit] =
      state.get.flatMap { s =>
        if s.saved then done.complete(()).void
        else gui.modal(Dialog.choice2("Are you sure you want to exit without saving?", "&Yes", "&No"))
          .flatMap(c => done.complete(()).whenA(c.contains(0)))
      }
    def done = ui.done
    /** Writes the buffer to `path`; on failure shows an alert. True if written. */
    def write(path: Path): IO[Boolean] =
      gui.exec(buf.text).flatMap(t => IO.blocking(Files.writeString(path, t)).attempt).flatMap {
        case Right(_)                     => IO.pure(true)
        case Left(e: java.io.IOException) => gui.alert(s"An issue occured while saving the file: $e").as(false)
        case Left(e)                      => IO.raiseError(e)
      }
    msg match
      case Msg.Edited => state.update(_.copy(saved = false))
      case Msg.New =>
        gui.exec(buf.text).flatMap { t =>
          (gui.modal(Dialog.choice2("Are you sure you want to clear the buffer?", "&Yes", "&No")).flatMap { c =>
            (gui.exec(buf.text = "") >> state.update(_.copy(saved = false))).whenA(c.contains(0))
          }).whenA(t.nonEmpty)
        }
      case Msg.Open =>
        gui.modal(nfcGetFile(FileDialogType.BrowseFile)).flatMap(_.traverse_ { c =>
          IO.blocking(Files.readString(c)).attempt.flatMap {
            case Right(t) => gui.exec(buf.text = t) >> state.set(State(saved = false, currentFile = Some(c)))
            case Left(_)  => IO.unit
          }
        })
      case Msg.Save =>
        state.get.flatMap { s =>
          s.currentFile.filter(f => !s.saved && Files.exists(f)).traverse_ { f =>
            write(f).flatMap(ok => state.update(_.copy(saved = true)).whenA(ok))
          }
        }
      case Msg.SaveAs =>
        gui.modal(nfcGetFile(FileDialogType.BrowseSaveFile)).flatMap(_.traverse_ { c =>
          write(c).flatMap(ok => state.set(State(saved = true, currentFile = Some(c))).whenA(ok))
        })
      case Msg.Quit  => quit
      case Msg.Cut   => ui.ed.exec(_.cut())
      case Msg.Copy  => ui.ed.exec(_.copy())
      case Msg.Paste => ui.ed.exec(_.paste())
      case Msg.About => gui.message("A minimal text editor written using fltk-rs!")

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.done.get, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    /** Runs `action` (one message) and waits until it's handled. */
    def after(action: IO[Unit]): IO[Unit] =
      handled.get.flatMap(n => action >> IO.race(handled.waitUntil(_ > n), failed).void)
    def pick(path: String): IO[Unit] = after(menu.exec { m =>
      val item = m.findItem(path).get
      assert(m.setItem(item))
      assert(m.itemPathname().contains(path), s"path ${m.itemPathname()}")
      item.doCallback(m)
    })
    for
      // the menu: paths and the red Quit item (cfltk has no shortcut getter)
      q <- menu.exec(m => (m.findItem("&File/&Quit\t").map(_.labelColor), m.findItem("&Edit/&Paste\t").isDefined))
      _ <- Check(q._1.isDefined, "no Quit item")
      _ <- Check(q._1.contains(Color.Red), s"quit color ${q._1.map(_.name)}")
      _ <- Check(q._2, "no Paste item")
      // typing marks the state unsaved (the editor's callback, trigger Changed)
      _ <- after(ed.exec { e => buf.text = "hello"; e.insertPosition = 5; e.doCallback() })
      s <- state.get
      _ <- Check(!s.saved, "still saved after an edit")
      // (Cut isn't run: it uses the system clipboard, which a test must not change.)
      // "Save" with no current file does nothing (no dialog)
      _ <- pick("&File/&Save\t")
      s <- state.get
      _ <- Check(s == State(saved = false, currentFile = None), s"after Save: $s")
    yield ()
