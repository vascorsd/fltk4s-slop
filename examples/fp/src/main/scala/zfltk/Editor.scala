// Ported from zfltk `examples/editor.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/editor.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/upstream/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/zfltk/Editor.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package zfltk

import cats.effect.{Deferred, IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.{FileDialogOptions, FileDialogType, Key, MenuFlag, NativeFileChooser, Shortcut}
import harness.{Check, Loop}

/** zfltk examples/editor.zig: an editor with a menu bar, native file
  * dialogs and a red Quit item.
  *
  * Menu picks are messages, handled one at a time by a [[Loop]] whose steps
  * edit the buffer, show the dialogs or end the program. The window's close
  * requests are filtered: only the close button closes it, not Escape (as
  * zfltk's `winCb` does).
  */
object Editor extends harness.FpExample:
  def name    = "zfltk/editor"
  def mirrors = Some("examples/upstream/src/main/scala/zfltk/Editor.scala")

  enum Msg:
    case New, Open, Save, Quit, Cut, Copy, Paste, Help

  final case class Ui(win: Window, mymenu: Widget[fltk.MenuBar], editor: Widget[fltk.TextEditor], buffer: fltk.TextBuffer,
                      loop: Loop[Unit], quit: Deferred[IO, Unit])

  def ui(gui: Gui): Resource[IO, Ui] =
    def fileDialog(kind: FileDialogType, opts: FileDialogOptions): IO[Option[String]] =
      gui.owned(NativeFileChooser(kind)).use { dlg =>
        gui.exec { dlg.setOption(opts); dlg.filter = "*.{txt,zig}" } >>
          gui.modal(dlg.show()) >> gui.exec(dlg.filename.filter(_.nonEmpty))
      }

    /** A file that can't be read or written is reported and the editor goes
      * on, as in the core version (where App.onError prints the exception);
      * zfltk's `catch unreachable` would end the program.
      */
    def reported(io: IO[Unit]): IO[Unit] =
      io.recoverWith { case e: java.io.IOException => IO(System.err.println(e)) }

    def step(editor: Widget[fltk.TextEditor], buffer: fltk.TextBuffer, win: Window, quit: Deferred[IO, Unit])(u: Unit, msg: Msg): IO[Unit] =
      msg match
        case Msg.New   => gui.exec(buffer.text = "")
        case Msg.Open  => fileDialog(FileDialogType.BrowseFile, FileDialogOptions.NoOptions).flatMap(_.traverse_(f => reported(gui.exec(buffer.loadFile(f)))))
        case Msg.Save  => fileDialog(FileDialogType.BrowseSaveFile, FileDialogOptions.SaveAsConfirm).flatMap(_.traverse_(f => reported(gui.exec(buffer.saveFile(f)))))
        case Msg.Quit  => win.hide >> quit.complete(()).void
        case Msg.Cut   => editor.exec(_.cut())
        case Msg.Copy  => editor.exec(_.copy())
        case Msg.Paste => editor.exec(_.paste())
        case Msg.Help  => gui.message("This editor was built using fltk and zig!")

    for
      _      <- Resource.eval(gui.exec { fltk.App.setScheme(Scheme.Gtk); fltk.App.setBackground(211, 211, 211) })
      buffer <- gui.owned(fltk.TextBuffer()) // zfltk's TextEditor.init makes one
      msgs   <- Emitter[Msg]
      quit   <- Resource.eval(Deferred[IO, Unit])
      win    <- gui.window(800, 600, "Editor")
      _      <- Resource.eval(win.exec(_.freePosition()))
      mymenu <- win.child(fltk.MenuBar(0, 0, 800, 35))
      editor <- win.child {
                  val e = fltk.TextEditor(2, 37, 800 - 2, 600 - 37)
                  e.setBuffer(buffer)
                  e.linenumberWidth = 24
                  e.showCursor(true)
                  e
                }
      _      <- Resource.eval(win.exec(_.resizable(editor.core)) >> win.show)
      _      <- Resource.eval(mymenu.exec { m =>
                  def ctrl(c: Char) = Shortcut.Ctrl + Key.fromChar(c)
                  def add(path: String, sc: Shortcut, msg: Msg, flag: MenuFlag = MenuFlag.Normal) = m.add(path, sc, flag)(_ => msgs.emit(msg))
                  add("&File/New...\t", ctrl('n'), Msg.New)
                  add("&File/Open...\t", ctrl('o'), Msg.Open)
                  add("&File/Save...\t", ctrl('s'), Msg.Save, MenuFlag.MenuDivider)
                  add("&File/Quit...\t", ctrl('q'), Msg.Quit)
                  add("&Edit/Cut...\t", ctrl('x'), Msg.Cut)
                  add("&Edit/Copy...\t", ctrl('c'), Msg.Copy)
                  add("&Edit/Paste...\t", ctrl('v'), Msg.Paste)
                  // Ctrl-Q again, as in editor.zig: the menu bar takes the first item
                  // with that shortcut, Quit, so About has none that works
                  add("&Help/About...\t", ctrl('q'), Msg.Help)
                  m.findItem("&File/Quit...\t").get.labelColor = Color.Red
                })
      loop   <- Loop((), msgs.stream)(step(editor, buffer, win, quit))
    yield Ui(win, mymenu, editor, buffer, loop, quit)

  // To avoid exiting when hitting escape: only a real close (the close
  // button) closes the window.
  def awaitDone(ui: Ui): IO[Unit] =
    val closed = ui.win.callbacks(_ => fltk.App.event == Event.Close).filter(identity).head.compile.drain >> ui.win.hide
    IO.race(IO.race(closed, ui.quit.get), ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def pick(path: String) = loop.after(mymenu.exec(m => m.findItem(path).get.doCallback(m)))
    for
      _ <- mymenu.exec(m => assert(m.findItem("&File/Quit...\t").get.labelColor == Color.Red))
      // Copy, Cut and Paste use the system clipboard: not run by the test,
      // which must not change the user's clipboard.
      _ <- mymenu.exec(m => for p <- List("Cut", "Copy", "Paste") do assert(m.findItem(s"&Edit/$p...\t").isDefined, p))
      _ <- gui.exec(buffer.text = "some text")
      _ <- pick("&File/New...\t")
      t <- gui.exec(buffer.text)
      _ <- Check(t == "")
      _ <- pick("&File/Quit...\t")
      s <- win.exec(_.shown)
      _ <- Check(!s, "Quit hides the window")
    yield ()
