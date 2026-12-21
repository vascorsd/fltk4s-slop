// Ported from FLTK `examples/howto-menu-with-images.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-menu-with-images.cxx
//   Copyright 2017 Greg Ercolano. Copyright 1998-2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/howto-menu-with-images.cxx: the same menu, with icons, in
  * a menu bar, a right-click popup and a choice. File items have an icon
  * and a text (an `Fl_Multi_Label`, cfltk's `add_image`); Images items only
  * an icon. Quit hides the window; the others show a message.
  */
object HowtoMenuWithImages:
  // Document icon
  val documentXpm = Seq(
    "13 11 3 1",
    "   c None",
    "x  c #d8d8f8",
    "@  c #202060",
    " @@@@@@@@@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @xxxxxxx@   ",
    " @@@@@@@@@   ")

  // Folder icon
  val folderXpm = Seq(
    "13 11 3 1",
    "   c None",
    "x  c #d8d833",
    "@  c #808011",
    "             ",
    "     @@@@    ",
    "    @xxxx@   ",
    "@@@@@xxxx@@  ",
    "@xxxxxxxxx@  ",
    "@xxxxxxxxx@  ",
    "@xxxxxxxxx@  ",
    "@xxxxxxxxx@  ",
    "@xxxxxxxxx@  ",
    "@xxxxxxxxx@  ",
    "@@@@@@@@@@@  ")

  // Red "X"
  val redxXpm = Seq(
    "13 11 5 1",
    "   c None",
    "+  c #222222",
    "x  c #555555",
    "-  c #882222",
    "@  c #ffffff",
    "   x+++x     ",
    "  ++---++    ",
    " ++-----++   ",
    "++-@@-@@-++  ",
    "++--@@@--++  ",
    "++---@---++  ",
    "++--@@@--++  ",
    "++-@@-@@-++  ",
    " ++-----++   ",
    "  ++---++    ",
    "   x+++x     ")

  // `static Fl_Pixmap`s: made in main (images need the GUI thread)
  var documentPixmap, folderPixmap, redxPixmap: Pixmap = null

  // Handle the different menu items..
  def menuCb(w: Widget, itemname: String): Unit = // "New", "Open", etc
    if itemname == "Quit" then // handle Quit
      w.window.foreach(_.hide())
    else // just show a message for other items
      Dialog.message(s"'$itemname' would happen here")

  // Add an image in front of item's text
  def addItemToMenu(menu: MenuExt, labeltext: String, shortcut: Shortcut, userdata: String,
                    pixmap: Option[Pixmap], flags: MenuFlag = MenuFlag.Normal): Int =
    // Add a new menu item
    val i = menu.add(labeltext, shortcut, flags)(m => menuCb(m, userdata))

    // Create a multi label, assign it an image (left) + text (right):
    // cfltk's add_image builds the same Fl_Multi_Label and assigns it
    pixmap.foreach(px => menu.at(i).get.addImage(Some(px), onLeft = true))
    i

  // Create Menu Items
  //    This same technique works for Fl_Menu_ derived widgets,
  //    e.g. Fl_Menu_Bar, Fl_Menu_Button, Fl_Choice..
  //
  def createMenuItems(menu: MenuExt): Unit =
    // Add items with LABELS AND IMAGES using Fl_Multi_Label..
    addItemToMenu(menu, "File/New", Shortcut.Command | 'n', "New", Some(documentPixmap))
    addItemToMenu(menu, "File/Open", Shortcut.Command | 'o', "Open", Some(folderPixmap), MenuFlag.MenuDivider)
    addItemToMenu(menu, "File/Quit", Shortcut.Command | 'q', "Quit", Some(redxPixmap))

    // Create menu bar items with JUST LABELS
    menu.add("Edit/Copy", Shortcut.Command | 'c')(m => menuCb(m, "Copy"))
    menu.add("Edit/Paste", Shortcut.Command | 'v')(m => menuCb(m, "Paste"))

    // Create menu bar items with JUST IMAGES (no labels)
    //    This shows why you need Fl_Multi_Label; the item's label
    //    gets clobbered by the image setting.
    var i = menu.add("Images/One")(m => menuCb(m, "One"))
    menu.at(i).get.setImage(documentPixmap)

    i = menu.add("Images/Two")(m => menuCb(m, "Two"))
    menu.at(i).get.setImage(folderPixmap)

    i = menu.add("Images/Three")(m => menuCb(m, "Three"))
    menu.at(i).get.setImage(redxPixmap)

  def main(args: Array[String]): Unit =
    documentPixmap = Pixmap(documentXpm)
    folderPixmap = Pixmap(folderXpm)
    redxPixmap = Pixmap(redxXpm)

    val win = DoubleWindow(400, 400, "Menu items with images")
    win.tooltip = "Right click on window background\nfor popup menu"

    // Help message
    val box = Frame(100, 100, 200, 200, "")
    box.label = win.tooltip
    box.align = Align.Center | Align.Inside

    // Menu bar
    val menubar = MenuBar(0, 0, win.w, 25, "")
    createMenuItems(menubar)

    // Right click context menu
    val menubutt = MenuButton(0, 25, win.w, win.h - 25, "")
    createMenuItems(menubutt)
    menubutt.popupType = MenuButtonType.Popup3

    // Chooser menu
    val choice = Choice(140, 50, 200, 25, "Choice")
    createMenuItems(choice)
    choice.value = 1

    // TODO: Show complex labels with Fl_Multi_Label. From docs:
    //
    //     "More complex labels can be constructed by setting labelb as another
    //     Fl_Multi_Label and thus chaining up a series of label elements."

    win.end()
    win.resizable(win)
    win.show()
    App.run()
