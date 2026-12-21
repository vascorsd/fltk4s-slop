// Ported from FLTK `test/native-filechooser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/native-filechooser.cxx
//   Copyright 1998-2016 by Bill Spitzak and others. Copyright 2004 Greg Ercolano. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/native-filechooser.cxx: "Pick File" and "Pick Dir" show the
  * platform's file dialog (Fl_Native_File_Chooser), starting from the file
  * name field and, for files, using the filter field; the result goes into
  * the field and a terminal below.
  *
  * The original takes a preset file name from the command line; the port
  * starts with ".", the original's default. Each callback is split in two
  * (configure the chooser; report what it returned) so that its check can
  * test them without opening the native dialog, which isn't an FLTK window.
  */
object NativeFilechooser:
  private val TerminalHeight = 120

  var gFilename: Input            = null
  var gFilter: MultilineInput     = null
  var gTty: Terminal              = null

  /** What `native.show()` gave: picked (with the file name, if any), cancelled, or an error. */
  enum Shown:
    case Picked(filename: Option[String])
    case Cancel
    case Error(msg: String)

  private def show(native: NativeFileChooser): Shown =
    try
      native.show() match
        case NativeFileChooser.Result.Picked    => Shown.Picked(native.filename)
        case NativeFileChooser.Result.Cancelled => Shown.Cancel
    catch case _: IllegalStateException => Shown.Error(native.errmsg.getOrElse("")) // show() was -1

  def fileChooser(): NativeFileChooser =
    // Create native chooser
    val native = NativeFileChooser()
    native.title = "Pick a file"
    native.kind = FileDialogType.BrowseFile
    native.filter = gFilter.value
    native.presetFile = gFilename.value
    native

  def dirChooser(): NativeFileChooser =
    val native = NativeFileChooser()
    native.title = "Pick a Directory"
    native.directory = gFilename.value
    native.kind = FileDialogType.BrowseDir
    native

  /** `what` is "filename" or "dirname". */
  def report(what: String, shown: Shown): Unit = shown match
    case Shown.Error(msg) => gTty.append(s"ERROR: $msg\n")                 // ERROR
    case Shown.Cancel     => gTty.append("*** CANCEL\n"); Dialog.beep()    // CANCEL
    case Shown.Picked(Some(f)) =>                                          // PICKED
      gFilename.value = f
      gTty.append(s"$what='$f'\n")
    case Shown.Picked(None) =>
      gFilename.value = "NULL"
      gTty.append(s"$what='(null)'\n")

  def main(args: Array[String]): Unit =
    // The original calls fl_register_images() and
    // Fl_File_Icon::load_system_icons() under X11 and Wayland, for the GTK
    // chooser's preview and for FLTK's own chooser if there's no native one.
    if !System.getProperty("os.name", "").startsWith("Mac") then
      Image.registerImages()
      Image.loadSystemIcons()

    val win = Window(640, 400 + TerminalHeight, "Native File Chooser Test")
    win.sizeRange(win.w, win.h, 0, 0)
    win.begin()
    gTty = Terminal(0, 400, win.w, TerminalHeight)

    val x = 80
    var y = 10
    gFilename = Input(x, y, win.w - 80 - 10, 25, "Filename")
    gFilename.value = "."
    gFilename.tooltip = "Default filename"

    y += gFilename.h + 10
    gFilter = MultilineInput(x, y, gFilename.w, 100, "Filter")
    gFilter.value = "Text\t*.txt\n" +
      "C Files\t*.{cxx,h,c,cpp}\n" +
      "Tars\t*.{tar,tar.gz}\n" +
      "Apps\t*.app"
    gFilter.tooltip = "Filter to be used for browser.\nAn empty string may be used.\n"

    y += gFilter.h + 10
    val view = HelpView(x, y, gFilename.w, 200, "")
    view.box = BoxType.FlatBox
    view.color = win.color
    val Tab = "&lt;Tab&gt;"
    view.textFont = Font.Helvetica
    view.textSize = 10
    view.value = "The Filter can be one or more filter patterns, one per line.\n" +
      "Patterns can be:<ul>\n" +
      "  <li>A single wildcard (e.g. <tt>\"*.txt\"</tt>)</li>\n" +
      "  <li>Multiple wildcards (e.g. <tt>\"*.{cxx,h,H}\"</tt>)</li>\n" +
      s"  <li>A descriptive name followed by a $Tab and a wildcard (e.g. <tt>\"Text Files$Tab*.txt\"</tt>)</li>\n" +
      "</ul>\n" +
      s"In the above \"Filter\" field, you can use <b><font color=#55f face=Courier>Ctrl-I</font></b> to enter $Tab characters as needed.<br>\n" +
      "Example:<pre>\n" +
      "\n" +
      "    Text<font color=#55f>&lt;Ctrl-I&gt;</font>*.txt\n" +
      "    C Files<font color=#55f>&lt;Ctrl-I&gt;</font>*.{cxx,h,c,cpp}\n" +
      "    Tars<font color=#55f>&lt;Ctrl-I&gt;</font>*.{tar,tar.gz}\n" +
      "    Apps<font color=#55f>&lt;Ctrl-I&gt;</font>*.app\n" +
      "</pre>\n"

    val but = Button(win.w - x - 10, win.h - TerminalHeight - 25 - 10, 80, 25, "Pick File")
    but.setCallback(_ => Using.resource(fileChooser())(n => report("filename", show(n))))

    val butdir = Button(but.x - x - 10, win.h - TerminalHeight - 25 - 10, 80, 25, "Pick Dir")
    butdir.setCallback(_ => Using.resource(dirChooser())(n => report("dirname", show(n))))

    win.resizable(gFilter)
    win.end()
    win.show()
    App.run()
