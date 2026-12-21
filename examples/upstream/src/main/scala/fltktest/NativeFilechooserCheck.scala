package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[NativeFilechooser]] from outside, without opening the native
  * dialog (not an FLTK window: it would block the check): the fields start
  * as in the original; the file chooser is set up from them (its title, type,
  * filter and preset file) and the directory chooser from the file name
  * field; each result (a pick, none, cancel, an error) goes into the field
  * and the terminal as the original prints it.
  */
object NativeFilechooserCheck extends harness.Example:
  def source = harness.Source.fltk("test/native-filechooser.cxx")
  def run(): Unit = _root_.fltktest.NativeFilechooser.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.NativeFilechooser as P
    import P.Shown
    val win    = Find.window
    val filter = "Text\t*.txt\nC Files\t*.{cxx,h,c,cpp}\nTars\t*.{tar,tar.gz}\nApps\t*.app"
    assert(win.label == "Native File Chooser Test" && win.w == 640 && win.h == 520, s"${win.label} ${win.w}x${win.h}")
    assert(P.gFilename.value == "." && P.gFilter.value == filter, s"'${P.gFilename.value}'")
    assert(P.gFilename.tooltip == "Default filename")
    val view = Find.all[HelpView].head
    assert(view.value.exists(_.contains("<li>A single wildcard")) && view.textSize == 10, "help text")
    assert(Find.labelled[Button]("Pick File").x == 640 - 80 - 10 && Find.labelled[Button]("Pick Dir").y == 520 - 120 - 35)

    // the file chooser, set up from the fields
    P.gFilename.value = "notes.txt"
    Using.resource(P.fileChooser()) { n =>
      assert(n.title == "Pick a file" && n.kind == FileDialogType.BrowseFile, s"${n.title} ${n.kind}")
      assert(n.filter.contains(filter) && n.presetFile == "notes.txt", s"filter ${n.filter}, preset ${n.presetFile}")
    }
    // the directory chooser starts at the file name field
    P.gFilename.value = "."
    Using.resource(P.dirChooser()) { n =>
      assert(n.title == "Pick a Directory" && n.kind == FileDialogType.BrowseDir && n.directory.contains("."),
        s"${n.title} ${n.kind} ${n.directory}")
    }

    // the results, as the original prints them
    def said = P.gTty.text().linesIterator.map(_.trim).filter(_.nonEmpty).toList
    P.report("filename", Shown.Picked(Some("a/b.txt")))
    assert(P.gFilename.value == "a/b.txt" && said.last == "filename='a/b.txt'", said.toString)
    P.report("dirname", Shown.Picked(None))
    assert(P.gFilename.value == "NULL" && said.last == "dirname='(null)'", said.toString)
    P.report("dirname", Shown.Cancel)
    assert(P.gFilename.value == "NULL" && said.last == "*** CANCEL", said.toString)
    P.report("filename", Shown.Error("no dialog"))
    assert(said.last == "ERROR: no dialog" && said.size == 4, said.toString)

    // back as it starts, for the screenshot
    P.gTty.clearScreenHome(false); P.gTty.clearHistory()
    P.gFilename.value = "."
