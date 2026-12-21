package fltktest

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[FileChooserTest]] from outside: the chooser's setup; MULTI,
  * CREATE and DIRECTORY toggling its type bits; the extra groups made (not
  * shown: no `add_extra` in cfltk); and the browse button, which shows the
  * chooser with the filter and waits for it: closed with nothing picked it
  * changes nothing, with a file picked it lists the file relative to the
  * current directory and reports it in the terminal, the chooser's own
  * callback too. A timer answers the chooser, pressing Cancel or OK.
  */
object FileChooserTestCheck extends harness.Example:
  def source = harness.Source.fltk("test/file_chooser.cxx")
  def run(): Unit = _root_.fltktest.FileChooserTest.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.FileChooserTest as P
    val fc    = P.fc
    val files = P.files
    val tty   = P.tty
    def text  = tty.text()
    val browse = Find.labelled[Button]("..")

    // the setup
    assert(fc.kind == FileChooserType.Single && fc.label.contains("Fl_File_Chooser Test") && fc.filter.contains("*"),
      s"${fc.kind.name} ${fc.label} ${fc.filter}")
    assert(P.filter.value.startsWith("PDF Files (*.pdf)\tPostScript Files (*.ps)\t") && tty.ansi && tty.displayColumns >= 100)
    assert(files.size == 0 && files.align == Align.Left && browse.tooltip == "Click to open file browser..")

    // the type buttons flip their bits
    def press(l: String) = Find.labelled[LightButton](l).doCallback()
    press("MULTI"); assert(fc.kind == FileChooserType.Multi, fc.kind.name)
    press("CREATE"); assert(fc.kind.code == (FileChooserType.Multi.code | FileChooserType.Create.code), fc.kind.name)
    press("DIRECTORY"); assert(fc.kind.code == 7, fc.kind.name)
    press("MULTI"); press("CREATE"); press("DIRECTORY")
    assert(fc.kind == FileChooserType.Single, fc.kind.name)

    // the extra groups: made on demand, once
    P.chExtra.value = 1; P.chExtra.doCallback()
    val enc = P.encodings
    assert(enc != null && P.chEnc.size == 5 && P.chEnc.label == "Choose Encoding:", s"${P.chEnc.size}")
    P.chExtra.value = 2; P.chExtra.doCallback()
    assert(P.version != null && P.version.nn.label == "Save binary 1.0 version")
    P.chExtra.value = 1; P.chExtra.doCallback()
    assert(P.encodings eq enc)
    P.chExtra.value = 0; P.chExtra.doCallback()

    // the browse button: the chooser, with the filter, until it is closed
    val picked = harness.Assets("rgb.txt")
    var answer: Option[String] = None
    var seen = 0
    val closer = App.repeat(0.05) { _ =>
      if fc.visible then
        seen += 1
        // as a user would: Cancel clears the name and hides; OK hides and runs the callback
        // (src/Fl_File_Chooser.cxx:106-121)
        answer match
          case None    => Find.labelled[Widget]("Cancel").doCallback()
          case Some(f) => fc.value = f; Find.labelled[Widget]("OK").doCallback()
    }
    try
      answer = None
      browse.doCallback()
      // the filter list becomes the chooser's choice of patterns, the first one picked
      // (Fl_File_Chooser::filter, src/Fl_File_Chooser2.cxx:960-999)
      assert(seen == 1 && !fc.visible && fc.filter.contains("*.pdf") && fc.filterValue == 0, s"seen $seen, filter ${fc.filter}")
      assert(files.size == 0 && !text.contains("Picked"), "nothing picked")

      answer = Some(picked)
      browse.doCallback()
      assert(seen == 2 && fc.count == 1 && fc.value().contains(picked), s"value ${fc.value()}")
      // run from examples/ports (smoke.sh): assets/ is below the current directory
      assert(files.size == 1 && files.text(1).contains("assets/rgb.txt"), s"files ${files.text(1)}")
      assert(text.contains("fc_callback(fc = 0x") && text.contains(s"    filename = \"$picked\""), "the chooser's callback")
      assert(text.contains(s"1/1) Picked: '$picked'") && text.contains("Relative: 'assets/rgb.txt'"),
        text.linesIterator.toList.takeRight(3).toString)

      // cancelled again: the list stays as it was
      answer = None
      browse.doCallback()
      assert(seen == 3 && fc.count == 0 && files.size == 1 && files.text(1).contains("assets/rgb.txt"), s"after Cancel: ${files.size}")
    finally closer.cancel()

    // back to the start, for the screenshot (no absolute path in it)
    files.clear()
    tty.clearScreenHome(false); tty.clearHistory()
