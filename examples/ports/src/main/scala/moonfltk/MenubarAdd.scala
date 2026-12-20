// Ported from MoonFLTK `examples/fltk/menubar-add.lua`
//   https://github.com/stetre/moonfltk/blob/8c63723dbbc85e41be97e3a4685ab66e4ea72e7b/examples/fltk/menubar-add.lua
//   Copyright (c) 2016 Stefano Trettel. MIT: examples/ports/licenses/moonfltk-MIT.txt
// which was itself ported from FLTK `examples/menubar-add.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/menubar-add.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package moonfltk

import fltk.*

/** moonfltk examples/fltk/menubar-add.lua (from FLTK's menubar-add.cxx): a
  * menu bar with shortcuts, dividers, radio and toggle items; one callback
  * prints what was picked.
  */
object MenubarAdd:
  // This callback is invoked whenever the user clicks an item in the menu bar
  private def myMenuCallback(bar: MenuBar): Unit =
    val ipath = bar.itemPathname().getOrElse("") // the pathname of the menu item that was picked
    val item  = bar.mvalue.get
    val label = item.label.getOrElse("") // its label
    val flags = bar.mode(bar.findIndex(ipath))
    println(s"You picked '$label'")
    println(s"- item pathname is: $ipath")
    println(s"- item flags are: ${flags.code} ${flags.name}")
    val value = Option.when(flags.has(MenuFlag.Radio) || flags.has(MenuFlag.Toggle))(item.value) // Toggle or radio item?
    value.foreach(v => println(s"- item value is: $v"))
    if label == "Google" then println("(would open http://google.com/)")
    else if label == "&Quit" then App.quit()

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(400, 200, "menubar-simple") // Create window
    val menu = MenuBar(0, 0, 400, 25) // Create menubar, items..
    def ctrl(c: Char) = Shortcut.Ctrl + Key.fromChar(c)
    //       pathname,        shortcut,   flags              callback
    menu.add("&File/&Open", ctrl('o'))(myMenuCallback)
    menu.add("&File/&Save", ctrl('s'), MenuFlag.MenuDivider)(myMenuCallback)
    menu.add("&File/&Quit", ctrl('q'))(myMenuCallback)
    menu.add("&Edit/&Copy", ctrl('c'))(myMenuCallback)
    menu.add("&Edit/&Paste", ctrl('v'), MenuFlag.MenuDivider)(myMenuCallback)
    menu.add("&Edit/Radio 1", Shortcut.None, MenuFlag.Radio)(myMenuCallback)
    menu.add("&Edit/Radio 2", Shortcut.None, MenuFlag.Radio | MenuFlag.MenuDivider)(myMenuCallback)
    menu.add("&Edit/Toggle 1", Shortcut.None, MenuFlag.Toggle)(myMenuCallback) // Default: off
    menu.add("&Edit/Toggle 2", Shortcut.None, MenuFlag.Toggle)(myMenuCallback) // Default: off
    menu.add("&Edit/Toggle 3", Shortcut.None, MenuFlag.Toggle | MenuFlag.Value)(myMenuCallback) // Default: on
    menu.add("&Help/Google")(myMenuCallback)

    // Example: show how we can dynamically change the state of item Toggle #2 (turn it 'on')
    menu.findItem("&Edit/Toggle 2").foreach(_.set()) // Turn it on

    win.end()
    win.show()
    App.run()
