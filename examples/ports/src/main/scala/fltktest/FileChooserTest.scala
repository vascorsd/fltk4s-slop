// Ported from FLTK `test/file_chooser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/file_chooser.cxx
//   Copyright 1999-2010 by Michael Sweet. Copyright 2011-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** The file chooser test: FLTK's own `Fl_File_Chooser`, with its filter,
  * its single, multiple, create and directory modes, and the files picked
  * listed below with their paths relative to the current directory.
  *
  * Left out or different:
  *  - the PDF and PostScript previews: they run Ghostscript (`fl_system`)
  *    and write files in the home directory (CLAUDE.md, "Safety");
  *  - the "Extra Group" choice builds its group and check button, but cfltk
  *    has no `Fl_File_Chooser::add_extra` to put them in the chooser;
  *  - the browse button shows "..", the original's fallback: cfltk has no
  *    `Fl_File_Icon` (FINDINGS §9 for both);
  *  - the filter comes from the program, not the command line; no
  *    `setlocale`; the relative paths are computed in Scala
  *    (`fl_filename_relative` isn't in cfltk); `fc_callback` prints an id,
  *    not the chooser's address.
  */
object FileChooserTest:
  val TerminalHeight = 120
  val TerminalGreen  = "\u001b[32m"
  val TerminalNormal = "\u001b[0m"

  // Globals...
  var filter: Input       = null
  var files: FileBrowser  = null
  var fc: FileChooser     = null
  var tty: Terminal       = null

  // for choosing extra groups
  var chExtra: Choice = null
  // first extra group
  var encodings: Group | Null = null
  var chEnc: Choice           = null
  // second extra widget
  var version: CheckButton | Null = null

  def main(args: Array[String]): Unit =
    // Make the file chooser...
    App.setSystemScheme() // Fl::scheme(NULL)
    Image.loadSystemIcons()

    fc = FileChooser(".", "*", FileChooserType.Single, "Fl_File_Chooser Test")
    fc.setCallback(fcCallback)

    // Make the main window...
    val window = DoubleWindow(400, 215 + TerminalHeight, "File Chooser Test")

    tty = Terminal(0, 215, window.w, TerminalHeight, "")
    tty.ansi = true
    tty.displayColumns = 100 // at least 100 cols wide, even tho actual window smaller

    // Group: limit resizing to filter input (not browse button)
    var grp = Group(0, 10, 400, 25, "")
    grp.begin()
    filter = Input(50, 10, 315, 25, "Filter:")
    filter.value = "PDF Files (*.pdf)\t" +
      "PostScript Files (*.ps)\t" +
      "Image Files (*.{bmp,gif,jpg,png})\t" +
      "C/C++ Source Files (*.{c,C,cc,cpp,cxx})"

    var button = Button(365, 10, 25, 25, "")
    button.tooltip = "Click to open file browser.."
    button.setCallback(_ => showCallback())
    // Fallback if no icon found (cfltk has no Fl_File_Icon::find)
    button.label = ".."
    grp.end()
    grp.resizable(filter)

    // Group: prevent resizing of the light buttons
    grp = Group(0, 45, 400, 55, "")
    grp.begin()
    var light = LightButton(50, 45, 80, 25, "MULTI")
    light.setCallback(_ => multiCallback())

    light = LightButton(140, 45, 90, 25, "CREATE")
    light.setCallback(_ => createCallback())

    light = LightButton(240, 45, 115, 25, "DIRECTORY")
    light.setCallback(_ => dirCallback())

    chExtra = Choice(150, 75, 150, 25, "Extra Group:")
    chExtra.addChoice("none|encodings group|check button")
    chExtra.value = 0
    chExtra.setCallback(extraCallback)
    grp.end()
    grp.makeResizable(false) // resizable(0)

    files = FileBrowser(50, 105, 340, 75, "Files:")
    files.align = Align.Left

    // Prevent resizing close button, but keep at right edge of scrn
    grp = Group(0, 185, 400, 25, "")
    grp.begin()
    val invis = Frame(100, 185, 1, 1, "")
    invis.box = BoxType.NoBox
    button = Button(310, 185, 80, 25, "Close")
    button.setCallback(_ => closeCallback())
    grp.resizable(invis)
    grp.end()

    window.resizable(files)
    window.end()
    window.show()

    App.run()

  def extraCallback(w: Choice): Unit =
    val v = w.value
    // fc->add_extra(...): not in cfltk, so the extras are made but not shown
    if v == 1 then
      if encodings == null then
        val g = Group(0, 0, 254, 30, "")
        chEnc = Choice(152, 2, 100, 25, "Choose Encoding:")
        chEnc.addChoice("ASCII|Koi8-r|win1251|Utf-8")
        g.end()
        encodings = g
    else if v == 2 then
      if version == null then version = CheckButton(5, 0, 200, 25, "Save binary 1.0 version")

  // 'close_callback()' - Close the main window...
  def closeCallback(): Unit = App.quit() // exit(0)

  // 'create_callback()' - Handle clicks on the create button.
  def createCallback(): Unit = fc.kind = FileChooserType(fc.kind.code ^ FileChooserType.Create.code)

  // 'dir_callback()' - Handle clicks on the directory button.
  def dirCallback(): Unit = fc.kind = FileChooserType(fc.kind.code ^ FileChooserType.Directory.code)

  // 'fc_callback()' - Handle choices in the file chooser...
  def fcCallback(fc: FileChooser): Unit =
    tty.append(f"fc_callback(fc = 0x${System.identityHashCode(fc)}%x, data = 0x0)\n")
    val filename = fc.value()
    tty.append(s"    filename = \"${filename.getOrElse("(null)")}\"\n")

  // 'multi_callback()' - Handle clicks on the multi button.
  def multiCallback(): Unit = fc.kind = FileChooserType(fc.kind.code ^ FileChooserType.Multi.code)

  /** `fl_filename_relative`: `path` relative to the current directory. */
  def relative(path: String): String =
    val cwd = java.nio.file.Paths.get("").toAbsolutePath
    try cwd.relativize(java.nio.file.Paths.get(path).toAbsolutePath.normalize).toString
    catch case _: IllegalArgumentException => path

  // 'show_callback()' - Show the file chooser...
  def showCallback(): Unit =
    if filter.value.nonEmpty then fc.filter = filter.value

    fc.show()

    while fc.visible && App.waitEvent() do ()

    val count = fc.count
    if count > 0 then
      files.clear()

      var i    = 1
      var more = true
      while more && i <= count do
        fc.value(i) match
          case None => more = false
          case Some(v) =>
            val rel = relative(v)
            tty.append(s"$i/$count) ${TerminalGreen}Picked: '$v'\n     Relative: '$rel'$TerminalNormal\n")
            files.add(rel) // Fl_File_Icon::find(...): no icon (FINDINGS §9)
        i += 1

      files.redraw()
