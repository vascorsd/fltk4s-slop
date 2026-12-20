package fltkexamples

import java.io.{ByteArrayOutputStream, File, FileWriter}

import fltk.*
import harness.Find

/** Checks [[NativefilechooserSimpleApp]] from outside: the File menu and the
  * description. Its items open the native dialog (not an FLTK window: it
  * would block the check) or end the program, so none is picked; the file
  * handling is checked on a second `Application`, never shown: saving
  * creates a missing file with "Hello world." and leaves an existing one
  * alone, and what it prints.
  */
object NativefilechooserSimpleAppCheck extends harness.Example:
  def source = harness.Source.fltk("examples/nativefilechooser-simple-app.cxx")
  def run(): Unit = _root_.fltkexamples.NativefilechooserSimpleApp.main(Array.empty)

  /** The lines `f` prints to the console. */
  private def printed(f: => Unit): Vector[String] =
    val out = ByteArrayOutputStream()
    Console.withOut(out)(f)
    out.toString("UTF-8").split("\n", -1).toVector.dropRight(1)

  private def read(f: File): String =
    String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")

  override def selfTest(): Unit =
    val menu = Find.all[MenuBar].head
    for p <- Seq("&File/&Open", "&File/&Save", "&File/&Save As", "&File/&Quit") do
      assert(menu.findIndex(p) >= 0, s"no menu item $p")
    val box = Find.all[Frame].find(_.label.startsWith("This demo shows"))
      .getOrElse(throw AssertionError(s"no description in ${Find.widgets.map(_.label)}"))
    assert(box.align.has(Align.Wrap), s"align ${box.align.code}")

    val app = _root_.fltkexamples.NativefilechooserSimpleApp.Application()
    try
      assert(app.untitledDefault().endsWith("/untitled.txt"), app.untitledDefault())
      // save: creates a missing file with "Hello world.", leaves an existing one alone
      val f = File.createTempFile("nfc-simple-app", ".txt")
      try
        f.delete()
        val out = printed {
          app.save(f.getPath)
          assert(app.exist(f.getPath), "save didn't create the file")
          val text = read(f)
          assert(text == "Hello world.\n", s"file holds '$text'")
          val w = FileWriter(f); w.write("mine"); w.close()
          app.save(f.getPath)
          assert(read(f) == "mine", "save overwrote an existing file")
          app.open(f.getPath)
        }
        assert(out == Vector(s"Saving '${f.getPath}'", s"Saving '${f.getPath}'", s"Open '${f.getPath}'"), out.mkString("|"))
      finally { val _ = f.delete() }
    finally app.widget.delete()
