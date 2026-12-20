// Ported from fltk-rs `fltk/examples/prefs.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/prefs.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/ports/src/main/scala/rs/Prefs.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.Preferences
import fltk.effect.*
import harness.Check

/** fltk-rs examples/prefs.rs: write and read back a preferences group, as
  * blocking IO (preferences are files; FLTK's Fl_Preferences is used under a
  * lock, from any thread).
  *
  * As in the core version: the file goes under a fresh temp directory (the
  * original uses the user's real preferences folder; the directory and its
  * file stay after the run), and the printed lines are also shown in a
  * window. FLTK writes the file when the root is closed (cfltk binds no
  * `flush()`), as Rust's drop does at the end of `main`: here when the
  * resource is released.
  */
object Prefs extends harness.FpExample:
  def name    = "rs/prefs"
  def mirrors = Some("examples/ports/src/main/scala/rs/Prefs.scala")

  final case class Ui(win: Window, prefs: Preferences, lines: List[String])

  /** Writes the group, reads it back: the lines the program prints. */
  private def writeAndRead: IO[(Preferences, List[String])] = IO.blocking {
    val dir   = java.nio.file.Files.createTempDirectory("fltk-prefs").toString
    val prefs = Preferences.fromPath(dir, "myfltk.org", "tempapp")
    val opts  = prefs.newGroup("Options")
    opts.setInt("winsize", 400)
    val size = opts.getInt("winsize", 300)
    opts.setString("wintitle", "Hello")
    val title = opts.getString("wintitle", "My Window")
    (prefs, List(size.toString, title, opts.name.toString, prefs.filename.toString))
  }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      r   <- Resource.make(writeAndRead)((prefs, _) => IO.blocking(prefs.close())) // closing writes the file
      (prefs, lines) = r
      _   <- Resource.eval(IO.println(lines.mkString("\n")))
      win <- gui.window(fltk.Window().withSize(400, 200).withLabel("prefs"))
      out <- win.child(fltk.MultilineOutput(10, 10, 380, 180))
      // the window gives only the file's name: its directory is a temp directory of this machine
      shown = lines.init :+ prefs.filename.map(java.io.File(_).getName).toString
      _   <- Resource.eval(out.exec(_.value = shown.mkString("\n")) >> win.show)
    yield Ui(win, prefs, lines)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _    <- Check(lines.take(3) == List("400", "Hello", "Some(Options)"), lines.toString)
      file <- IO(prefs.filename).flatMap(f => IO.fromOption(f)(AssertionError("no filename")))
      _    <- Check(file.endsWith("tempapp.prefs"), file)
      // Closing the root writes the file (cfltk has no flush).
      text <- IO.blocking {
                prefs.close()
                String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file)), "UTF-8")
              }
      _    <- Check(text.contains("[./Options]") && text.contains("winsize:400") && text.contains("wintitle:Hello"), text)
      back <- Resource.make(IO.blocking(Preferences.fromPath(java.io.File(file).getParent, "myfltk.org", "tempapp")))(p => IO.blocking(p.close()))
                .use(p => IO.blocking(p.group("Options").getInt("winsize")))
      _    <- Check(back == Some(400), "not read back")
    yield ()
