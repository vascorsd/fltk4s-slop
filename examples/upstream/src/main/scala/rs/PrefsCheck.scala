package rs

import fltk.*
import harness.Find

/** Checks [[Prefs]] from outside: the window shows what was read back, and
  * once the program has ended (closing the preferences writes them) the
  * file holds the group and reads back.
  */
object PrefsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/prefs.rs")

  private var file: String = null

  def run(): Unit =
    Find.keepingOutput(_root_.rs.Prefs.main(Array.empty))
    // after the smoke test's selfTest: the file the program wrote on its way out
    if file != null then
      val text = String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file)), "UTF-8")
      assert(text.contains("[./Options]") && text.contains("winsize:400") && text.contains("wintitle:Hello"), text)
      val again = Preferences.fromPath(java.io.File(file).getParent, "myfltk.org", "tempapp")
      try assert(again.group("Options").getInt("winsize") == Some(400), "not read back")
      finally again.close()

  override def selfTest(): Unit =
    val lines = Find.all[MultilineOutput].head.value.split('\n').toList
    assert(lines.take(3) == List("400", "Hello", "Some(Options)"), lines.toString)
    assert(lines.lift(3).contains("Some(tempapp.prefs)"), s"shown: $lines")
    // the full path is printed (the window shows only the name)
    val printed = Find.printed.lift(3).getOrElse("")
    assert(printed.startsWith("Some(/") && printed.endsWith("/tempapp.prefs)"), printed)
    file = printed.stripPrefix("Some(").stripSuffix(")")
