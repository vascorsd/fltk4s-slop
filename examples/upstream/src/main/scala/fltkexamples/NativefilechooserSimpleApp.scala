// Ported from FLTK `examples/nativefilechooser-simple-app.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/nativefilechooser-simple-app.cxx
//   Copyright 2010 Greg Ercolano. Copyright 1998-2017 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import java.io.{File, FileWriter, IOException}

import fltk.*

/** FLTK examples/nativefilechooser-simple-app.cxx: the usual File menu
  * (Open, Save, Save As, Quit) over Fl_Native_File_Chooser. "Save" asks for
  * a name the first time; saving really creates the file (with "Hello
  * world.") if it doesn't exist yet.
  *
  * The C++ Application subclasses Fl_Window; here it wraps one. File
  * access uses java.io where the C++ uses fl_fopen. FL_COMMAND is Meta on
  * macOS and Ctrl elsewhere. Core's `show()` throws on an error where the
  * C++ gets -1 and ignores it. selfTest never shows the native dialog (not
  * an FLTK window: it would block the test); it checks the menu and the
  * file handling.
  *
  * Deviation: "Quit" ends the event loop (`App.quit()`) instead of calling
  * exit(0), so the program ends normally and cleans up.
  */
object NativefilechooserSimpleApp extends harness.Example:
  def source = harness.Source.fltk("examples/nativefilechooser-simple-app.cxx")

  private val FlCommand = if scala.util.Properties.isMac then Shortcut.Meta else Shortcut.Ctrl

  final class Application extends WidgetWrapper[Window]:
    val widget = Window(400, 200, "Native File Chooser Example")
    private var fc: NativeFileChooser = null
    var log = Vector.empty[String] // what was printed, for selfTest

    private def out(s: String): Unit = { println(s); log :+= s }

    // Does file exist?
    def exist(filename: String): Boolean = File(filename).isFile
    // 'Open' the file
    def open(filename: String): Unit = out(s"Open '$filename'")
    // 'Save' the file
    //    Create the file if it doesn't exist
    //    and save something in it.
    def save(filename: String): Unit =
      out(s"Saving '$filename'")
      if !exist(filename) then
        try
          val fp = FileWriter(filename) // create file if it doesn't exist
          // A real app would do something useful here.
          try fp.write("Hello world.\n") finally fp.close()
        catch case e: IOException => Dialog.message(s"Error: $filename: ${e.getMessage}")
      else
        () // A real app would do something useful here.

    // Shows the chooser; the picked file, if any (None on cancel or error)
    private def pick(): Option[String] =
      try
        fc.show() match
          case NativeFileChooser.Result.Cancelled => None // Cancel
          case NativeFileChooser.Result.Picked =>         // Choice
            val f = fc.filename.getOrElse("")
            fc.presetFile = f
            Some(f)
      catch case _: IllegalStateException => None         // Error

    // Handle an 'Open' request from the menu
    private def openCb(): Unit =
      fc.title = "Open"
      fc.kind = FileDialogType.BrowseFile                 // only picks files that exist
      pick().foreach(open)
    // Handle a 'Save as' request from the menu
    private def saveasCb(): Unit =
      fc.title = "Save As"
      fc.kind = FileDialogType.BrowseSaveFile             // need this if file doesn't exist yet
      pick().foreach(save)
    // Handle a 'Save' request from the menu
    private def saveCb(): Unit =
      fc.filename.filter(_.nonEmpty) match
        case None    => saveasCb()
        case Some(f) => save(f)
    private def quitCb(): Unit = App.quit()

    // Return an 'untitled' default pathname
    def untitledDefault(): String =
      val home = scala.sys.env.get("HOME")                      // unix
        .orElse(scala.sys.env.get("HOME_PATH"))                 // windows
        .getOrElse(".")                                   // other
      s"$home/untitled.txt"

    // CTOR
    val menu = MenuBar(0, 0, 400, 25)
    menu.add("&File/&Open", FlCommand | 'o')(_ => openCb())
    menu.add("&File/&Save", FlCommand | 's')(_ => saveCb())
    menu.add("&File/&Save As")(_ => saveasCb())
    menu.add("&File/&Quit", FlCommand | 'q')(_ => quitCb())
    // Describe the demo..
    val box = Frame(20, 25 + 20, widget.w - 40, widget.h - 40 - 25)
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
    // Initialize the file chooser
    fc = NativeFileChooser()
    fc.filter = "Text\t*.txt\n"
    fc.presetFile = untitledDefault()
    widget.end()

  private var app: Application = null

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    app = Application()
    app.widget.show()
    App.run()

  override def selfTest(): Unit =
    val m = app.menu
    for p <- Seq("&File/&Open", "&File/&Save", "&File/&Save As", "&File/&Quit") do
      assert(m.findIndex(p) >= 0, s"no menu item $p")
    assert(app.untitledDefault().endsWith("/untitled.txt"))
    assert(app.box.label.startsWith("This demo shows") && app.box.align.has(Align.Wrap))
    // save: creates a missing file with "Hello world.", leaves an existing one alone
    val f = File.createTempFile("nfc-simple-app", ".txt")
    try
      f.delete()
      app.save(f.getPath)
      assert(app.exist(f.getPath), "save didn't create the file")
      val text = scala.io.Source.fromFile(f).mkString
      assert(text == "Hello world.\n", s"file holds '$text'")
      val w = FileWriter(f); w.write("mine"); w.close()
      app.save(f.getPath)
      assert(scala.io.Source.fromFile(f).mkString == "mine", "save overwrote an existing file")
      app.open(f.getPath)
      assert(app.log == Vector(s"Saving '${f.getPath}'", s"Saving '${f.getPath}'", s"Open '${f.getPath}'"), app.log.mkString("|"))
    finally f.delete()
