// Ported from fltk-rs `fltk/examples/prefs.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/prefs.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/prefs.rs: write and read back a preferences group.
  *
  * `fromPath(dir, ...)` keeps the file at `dir/<app>.prefs` (no vendor folder).
  * Deviations: the original uses `Root::USER_L` (the user's real preferences
  * folder); this port writes under a fresh temp directory instead, so running
  * it never touches the user's preferences (the directory and its file stay
  * after the run). It also shows the printed lines in a window, since the
  * example runner needs an event loop.
  *
  * FLTK writes the file when the root is closed (cfltk binds no `flush()`),
  * as Rust's drop does at the end of `main`: here after `App.run()`.
  */
object Prefs extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/prefs.rs")

  private var prefs: Preferences = null
  private var lines: List[String] = Nil

  def run(): Unit =
    val dir = java.nio.file.Files.createTempDirectory("fltk-prefs").toString
    prefs = Preferences.fromPath(dir, "myfltk.org", "tempapp")
    val opts = prefs.newGroup("Options")
    opts.setInt("winsize", 400)
    val size = opts.getInt("winsize", 300)
    opts.setString("wintitle", "Hello")
    val title = opts.getString("wintitle", "My Window")
    lines = List(size.toString, title, opts.name.toString, prefs.filename.toString)
    lines.foreach(println)

    val win = Window().withSize(400, 200).withLabel("prefs")
    val out = MultilineOutput(10, 10, 380, 180)
    out.value = lines.mkString("\n")
    win.end()
    win.show()
    App.run()
    prefs.close() // writes the file

  override def selfTest(): Unit =
    assert(lines.take(3) == List("400", "Hello", "Some(Options)"), lines.toString)
    val file = prefs.filename.getOrElse(throw AssertionError("no filename"))
    assert(file.endsWith("tempapp.prefs"), file)
    // Closing the root writes the file (cfltk has no flush).
    prefs.close()
    val text = String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file)), "UTF-8")
    assert(text.contains("[./Options]") && text.contains("winsize:400") && text.contains("wintitle:Hello"), text)
    val again = Preferences.fromPath(java.io.File(file).getParent, "myfltk.org", "tempapp")
    try assert(again.group("Options").getInt("winsize") == Some(400), "not read back")
    finally again.close()
