// Ported from FLTK `examples/nativefilechooser-simple.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/nativefilechooser-simple.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/nativefilechooser-simple.cxx: a window with a right-click
  * popup menu whose "Open File Chooser.." item shows the platform's file
  * dialog (Fl_Native_File_Chooser) and reports the picked file.
  *
  * The chooser is created and configured on first use, as in the C++; that
  * part is a method of its own so selfTest can check it without showing the
  * native dialog (it isn't an FLTK window, so it would block the test).
  * Core's `show()` throws on an error where the C++ gets -1 and ignores it.
  *
  * Deviation: "Quit" ends the event loop (`App.quit()`) instead of calling
  * exit(0), so the program ends normally and cleans up.
  */
object NativefilechooserSimple extends harness.Example:
  def source = harness.Source.fltk("examples/nativefilechooser-simple.cxx")

  private var gWin: Window                      = null
  private var gMenu: MenuButton                 = null
  private var gChooser: NativeFileChooser | Null = null

  // Create an instance of file chooser we can reuse..
  private def chooser(): NativeFileChooser =
    if gChooser == null then
      val c = NativeFileChooser()
      c.directory = "."                                  // directory to start browsing with
      c.presetFile = "nativefilechooser-simple.cxx"      // file to start with
      c.filter = "C++\t*.{cxx,cpp,h,H}\n"
      c.kind = FileDialogType.BrowseFile                 // only picks files that exist
      c.title = "Pick a file please.."                   // custom title for chooser window
      gChooser = c
    gChooser.nn

  private def menuCb(choice: String): Unit =
    // Handle the popup menu item the user picked..
    if choice == "quit" then                             // Handle "quit"
      App.quit()
    else if choice == "open" then                        // Handle "open"
      val c = chooser()
      // Show the chooser
      //    This blocks while chooser is open.
      val result = try Some(c.show()) catch case _: IllegalStateException => None // None: error
      result match
        case Some(NativeFileChooser.Result.Picked) =>    // Choice
          val f = c.filename.getOrElse("")
          c.presetFile = f
          Dialog.message(s"You chose: $f")
        case _ => ()                                     // Cancel, or error

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    gWin = Window(640, 480, "Test Native File Chooser")
    gWin.tooltip = "Use right-click for popup menu.."
    // Setup right-click menu for window..
    gMenu = MenuButton(0, 20, 640, 480, "Popup Menu")
    gMenu.typeCode = MenuButtonType.Popup3.code
    gMenu.add("Open File Chooser..")(_ => menuCb("open"))
    gMenu.add("Quit")(_ => menuCb("quit"))
    gWin.end()
    gWin.show()
    App.run()

  override def selfTest(): Unit =
    assert(gWin.tooltip == "Use right-click for popup menu..")
    assert(gMenu.typeCode == MenuButtonType.Popup3.code, s"menu type ${gMenu.typeCode}")
    assert(gMenu.text(0).contains("Open File Chooser..") && gMenu.text(1).contains("Quit"), s"items ${gMenu.items.map(_.label)}")
    // the chooser's setup (showing it would open the native dialog)
    assert(gChooser == null, "chooser created before first use")
    val c = chooser()
    assert(c.filter.contains("C++\t*.{cxx,cpp,h,H}\n") && c.directory.contains("."), s"filter ${c.filter}, dir ${c.directory}")
    assert(chooser() eq c, "the chooser isn't reused")
