// Ported from go-fltk `examples/texteditor/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/texteditor/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/TextEditor.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}
import java.nio.file.{Files, Paths}

import fltk.effect.*
import fltk.{FileChooser, FileChooserType, Key, MenuFlag, Shortcut}
import harness.{Check, Loop}

/** go-fltk examples/texteditor/main.go: a text editor in a Flex column with a
  * menu bar, using FLTK's own file chooser (Fl_File_Chooser).
  *
  * Menu picks and edits are messages; the editor's state (file name, changed
  * flag) is the state of a [[Loop]] whose steps do the file I/O and show the
  * dialogs (`gui.modal`, so they can be cancelled).
  *
  * The original's `menuBar.SetType(FLAT_BOX)` is meant as the box.
  */
object TextEditor extends harness.FpExample:
  def name    = "go/text_editor"
  def mirrors = Some("examples/upstream/src/main/scala/go/TextEditor.scala")

  private val WidgetHeight  = 400
  private val WidgetPadding = 0
  private val WidgetWidth   = 800

  final case class State(fileName: String, isChanged: Boolean)

  enum Msg:
    case Edited, Open, Save, SaveAs, About
    /** Edit this file from now on (what Open and Save As end with). */
    case UseFile(name: String)

  final case class Ui(win: Window, menuBar: Widget[fltk.MenuBar], editor: Widget[fltk.TextEditor], buffer: fltk.TextBuffer,
                      msgs: Emitter[Msg], loop: Loop[State])

  def ui(gui: Gui): Resource[IO, Ui] =
    def choose(kind: FileChooserType, title: String): IO[Seq[String]] =
      Resource.make(gui.exec(FileChooser("./", "*.*", kind, title)))(c => gui.exec(c.close()))
        .use(c => gui.modal(c.showAndWait()))

    def step(buffer: fltk.TextBuffer)(s: State, msg: Msg): IO[State] = msg match
      case Msg.Edited        => IO.pure(s.copy(isChanged = true))
      case Msg.UseFile(name) => IO.pure(s.copy(fileName = name))
      case Msg.Open =>
        choose(FileChooserType.Single, "Open text file").flatMap {
          case Seq(f) =>
            IO.println(s"select file name $f") >>
              IO.blocking(Files.readString(Paths.get(f))).attempt.flatMap {
                case Right(text)                     => gui.exec(buffer.text = text).as(s.copy(fileName = f))
                case Left(e: java.io.IOException)    => IO.println(e.getMessage).as(s)
                case Left(e)                         => IO.raiseError(e)
              }
          case _ => IO.pure(s)
        }
      case Msg.Save =>
        if s.isChanged then
          gui.exec(buffer.text).flatMap(t => IO.blocking(Files.writeString(Paths.get(s.fileName), t))).as(s.copy(isChanged = false))
        else IO.pure(s)
      case Msg.SaveAs =>
        choose(FileChooserType.Create, "Enter/Select file name").flatMap {
          case Seq(f) => gui.exec(buffer.text).flatMap(t => IO.blocking(Files.writeString(Paths.get(f), t))).as(State(f, false))
          case _      => IO.pure(s)
        }
      case Msg.About => gui.message("Sample Text Editor").as(s)

    for
      _      <- Resource.eval(gui.setScheme(Scheme.Gtk))
      buffer <- gui.owned(fltk.TextBuffer())
      msgs   <- Emitter[Msg]
      win    <- gui.window(WidgetWidth, WidgetHeight, "")
      _      <- Resource.eval(win.exec { w => w.label = "TextEditor"; w.resizable(w) })
      col    <- win.child {
                  val c = fltk.Flex(WidgetPadding, WidgetPadding, WidgetWidth, WidgetHeight).withType(fltk.FlexType.Column.code)
                  c.pad = WidgetPadding
                  c
                }
      bar    <- col.child(fltk.MenuBar(0, 0, 0, 0))
      _      <- Resource.eval(col.exec(_.fixed(bar.core, 20)))
      _      <- Resource.eval(bar.exec { m =>
                  m.box = BoxType.FlatBox
                  m.activate()
                  m.addItem("File", Shortcut.Alt + Key.fromChar('f'), MenuFlag.Submenu)
                  m.add("File/&Open", Shortcut.Ctrl + Key.fromChar('o'), MenuFlag.Value)(_ => msgs.emit(Msg.Open))
                  m.add("File/&Save", Shortcut.Ctrl + Key.fromChar('s'), MenuFlag.Value)(_ => msgs.emit(Msg.Save))
                  m.add("File/Save &As")(_ => msgs.emit(Msg.SaveAs))
                  m.addItem("Help", Shortcut.None, MenuFlag.Submenu)
                  m.add("Help/&About")(_ => msgs.emit(Msg.About))
                })
      editor <- col.child {
                  val e = fltk.TextEditor(0, 0, 0, 0)
                  e.setBuffer(buffer)
                  e.when = CallbackTrigger.Changed
                  e
                }
      _      <- Resource.eval(col.exec(_.resizable(editor.core)))
      edits  <- editor.subscribeCallbacks(_ => Msg.Edited)
      _      <- Resource.eval(win.show)
      loop   <- Loop(State("", false), edits.merge(msgs.stream))(step(buffer))
    yield Ui(win, bar, editor, buffer, msgs, loop)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def pick(path: String) = loop.after(menuBar.exec(m => m.findItem(path).get.doCallback(m)))
    for
      _ <- menuBar.exec { m =>
             assert(m.findItem("File/&Open").isDefined && m.findItem("Help/&About").isDefined)
             assert(m.mode(m.findIndex("File")).has(MenuFlag.Submenu))
           }
      s <- loop.state
      _ <- Check(!s.isChanged)
      s <- loop.after(editor.exec { e => buffer.text = "hello"; e.doCallback() })
      _ <- Check(s.isChanged)
      // Save with a file name: writes it (no dialog)
      _ <- Resource.make(IO.blocking(Files.createTempFile("go-texteditor", ".txt")))(f => IO.blocking(Files.deleteIfExists(f)).void).use { f =>
             for
               _    <- loop.after(IO(msgs.emit(Msg.UseFile(f.toString))))
               s    <- pick("File/&Save")
               text <- IO.blocking(Files.readString(f))
               _    <- Check(!s.isChanged && text == "hello", s"$s, '$text'")
             yield ()
           }
    yield ()
