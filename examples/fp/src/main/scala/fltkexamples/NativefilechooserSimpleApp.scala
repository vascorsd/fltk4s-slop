// Ported from FLTK `examples/nativefilechooser-simple-app.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/nativefilechooser-simple-app.cxx
//   Copyright 2010 Greg Ercolano. Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/NativefilechooserSimpleApp.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{Deferred, IO, Ref, Resource}
import java.io.{File, FileWriter, IOException}

import fltk.effect.*
import fltk.{FileDialogType, NativeFileChooser, Shortcut}
import harness.{Check, Loop}

/** FLTK examples/nativefilechooser-simple-app.cxx: the usual File menu
  * (Open, Save, Save As, Quit) over Fl_Native_File_Chooser. "Save" asks for
  * a name the first time; saving really creates the file (with "Hello
  * world.") if it doesn't exist yet.
  *
  * Menu picks are messages handled by a [[Loop]]; opening and saving are
  * `IO`s (java.io, as the core version, where the C++ uses fl_fopen), and
  * what they print goes to a log for the test. The chooser is a resource of
  * the UI. FL_COMMAND is Meta on macOS and Ctrl elsewhere. The test never
  * shows the native dialog (not an FLTK window: it would block the test); it
  * checks the menu and the file handling, as the core version does.
  */
object NativefilechooserSimpleApp extends harness.FpExample:
  def name    = "fltkexamples/nativefilechooser_simple_app"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/NativefilechooserSimpleApp.scala")

  private val FlCommand = if scala.util.Properties.isMac then Shortcut.Meta else Shortcut.Ctrl

  enum Msg:
    case Open, Save, SaveAs, Quit

  // Return an 'untitled' default pathname
  def untitledDefault(): String =
    val home = scala.sys.env.get("HOME") // unix
      .orElse(scala.sys.env.get("HOME_PATH"))  // windows
      .getOrElse(".")                          // other
    s"$home/untitled.txt"

  /** The file operations, printing to `log` too. */
  final class Files(gui: Gui, log: Ref[IO, Vector[String]]):
    private def out(s: String): IO[Unit] = IO.println(s) >> log.update(_ :+ s)
    // Does file exist?
    def exist(filename: String): IO[Boolean] = IO.blocking(File(filename).isFile)
    // 'Open' the file
    def open(filename: String): IO[Unit] = out(s"Open '$filename'")
    // 'Save' the file: create the file if it doesn't exist and save something in it.
    def save(filename: String): IO[Unit] =
      out(s"Saving '$filename'") >> exist(filename).flatMap {
        case false =>
          IO.blocking {
            val fp = FileWriter(filename) // create file if it doesn't exist
            // A real app would do something useful here.
            try fp.write("Hello world.\n") finally fp.close()
          }.handleErrorWith {
            case e: IOException => gui.message(s"Error: $filename: ${e.getMessage}")
            case e              => IO.raiseError(e)
          }
        case true => IO.unit // A real app would do something useful here.
      }

  final case class Ui(win: Window, menu: Widget[fltk.MenuBar], box: Frame, files: Files, log: Ref[IO, Vector[String]],
                      quit: Deferred[IO, Unit], loop: Loop[Unit])

  def ui(gui: Gui): Resource[IO, Ui] =
    def step(fc: NativeFileChooser, files: Files, quit: Deferred[IO, Unit])(u: Unit, msg: Msg): IO[Unit] =
      // Shows the chooser; the picked file, if any (None on cancel or error)
      def pick(title: String, kind: FileDialogType): IO[Option[String]] =
        gui.exec { fc.title = title; fc.kind = kind } >>
          gui.modal(fc.show()).attempt.flatMap {
            case Right(NativeFileChooser.Result.Picked) =>
              gui.exec { val f = fc.filename.getOrElse(""); fc.presetFile = f; Some(f) }
            case Right(_)                       => IO.none // Cancel
            case Left(_: IllegalStateException) => IO.none // Error
            case Left(e)                        => IO.raiseError(e)
          }
      def saveAs = pick("Save As", FileDialogType.BrowseSaveFile).flatMap(_.fold(IO.unit)(files.save)) // need this if file doesn't exist yet
      msg match
        case Msg.Open   => pick("Open", FileDialogType.BrowseFile).flatMap(_.fold(IO.unit)(files.open)) // only picks files that exist
        case Msg.SaveAs => saveAs
        case Msg.Save   => gui.exec(fc.filename.filter(_.nonEmpty)).flatMap(_.fold(saveAs)(files.save))
        case Msg.Quit   => quit.complete(()).void
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gtk))
      // Initialize the file chooser
      fc    <- gui.owned {
                 val fc = NativeFileChooser()
                 fc.filter = "Text\t*.txt\n"
                 fc.presetFile = untitledDefault()
                 fc
               }
      log   <- Resource.eval(Ref[IO].of(Vector.empty[String]))
      files  = Files(gui, log)
      quit  <- Resource.eval(Deferred[IO, Unit])
      msgs  <- Emitter[Msg]
      win   <- gui.window(400, 200, "Native File Chooser Example")
      menu  <- win.child {
                 val menu = fltk.MenuBar(0, 0, 400, 25)
                 menu.add("&File/&Open", FlCommand | 'o')(_ => msgs.emit(Msg.Open))
                 menu.add("&File/&Save", FlCommand | 's')(_ => msgs.emit(Msg.Save))
                 menu.add("&File/&Save As")(_ => msgs.emit(Msg.SaveAs))
                 menu.add("&File/&Quit", FlCommand | 'q')(_ => msgs.emit(Msg.Quit))
                 menu
               }
      // Describe the demo..
      box   <- win.child {
                 val box = fltk.Frame(20, 25 + 20, 400 - 40, 200 - 40 - 25)
                 box.color = Color(45)
                 box.box = BoxType.FlatBox
                 box.align = Align.Center | Align.Inside | Align.Wrap
                 box.label = "This demo shows an example of implementing " +
                             "common 'File' menu operations like:\n" +
                             "    File/Open, File/Save, File/Save As\n" +
                             "..using the Fl_Native_File_Chooser widget.\n\n" +
                             "Note 'Save' and 'Save As' really *does* create files! " +
                             "This is to show how behavior differs when " +
                             "files exist vs. do not."
                 box.labelSize = 12
                 box
               }
      _     <- Resource.eval(win.show)
      loop  <- Loop((), msgs.stream)(step(fc, files, quit))
    yield Ui(win, menu, box, files, log, quit, loop)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(IO.race(ui.win.closeRequested, ui.quit.get), ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def read(f: File) = IO.blocking(scala.io.Source.fromFile(f)).bracket(s => IO(s.mkString))(s => IO(s.close()))
    for
      _ <- gui.exec {
             val m = menu.core
             for p <- Seq("&File/&Open", "&File/&Save", "&File/&Save As", "&File/&Quit") do
               assert(m.findIndex(p) >= 0, s"no menu item $p")
             assert(untitledDefault().endsWith("/untitled.txt"))
             assert(box.core.label.startsWith("This demo shows") && box.core.align.has(Align.Wrap))
           }
      // save: creates a missing file with "Hello world.", leaves an existing one alone
      _ <- Resource.make(IO.blocking(File.createTempFile("nfc-simple-app", ".txt")))(f => IO.blocking(f.delete()).void).use { f =>
             for
               _    <- IO.blocking(f.delete())
               _    <- files.save(f.getPath)
               e    <- files.exist(f.getPath)
               _    <- Check(e, "save didn't create the file")
               text <- read(f)
               _    <- Check(text == "Hello world.\n", s"file holds '$text'")
               _    <- IO.blocking { val w = FileWriter(f); w.write("mine"); w.close() }
               _    <- files.save(f.getPath)
               text <- read(f)
               _    <- Check(text == "mine", "save overwrote an existing file")
               _    <- files.open(f.getPath)
               l    <- log.get
               _    <- Check(l == Vector(s"Saving '${f.getPath}'", s"Saving '${f.getPath}'", s"Open '${f.getPath}'"), l.mkString("|"))
             yield ()
           }
    yield ()
