// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** An "Open Recent" submenu: the last five names opened, newest first,
  * rebuilt after each open. Opening from the submenu itself happens after
  * the menu's callback returns: FLTK still uses the menu's items during it,
  * so they can't be changed there (fltk-core refuses).
  */
object OpenRecent:
  val Recent = "&File/Open &Recent"

  /** A name as a menu label: a backslash escapes the next character in a
    * menu path (so "/" isn't a submenu), and "&" underlines unless doubled.
    */
  def menuText(name: String): String =
    Labels.escape(name).replace("\\", "\\\\").replace("/", "\\/")

  def main(args: Array[String]): Unit =
    val window = Window(400, 160, "Open Recent")
    val menu   = MenuBar(0, 0, 400, 25)
    val name   = Input(70, 45, 220, 28, "Name")
    val open   = ReturnButton(300, 45, 90, 28, "Open")
    val shown  = Frame(10, 90, 380, 28, "Nothing open")
    shown.align = Align.Left | Align.Inside
    window.end()

    var recent = List.empty[String]

    def rebuild(): Unit =
      menu.clearSubmenu(menu.findIndex(Recent))
      for (n, k) <- recent.zipWithIndex do
        // App.execute: open after this item's callback has returned.
        menu.add(s"$Recent/${k + 1}  ${menuText(n)}")(_ => App.execute(() => openFile(n)))
      menu.findItem(Recent).foreach(r => if recent.isEmpty then r.deactivate() else r.activate())
    def openFile(n: String): Unit =
      recent = (n :: recent.filterNot(_ == n)).take(5)
      shown.label = Labels.escape(s"Open: $n")
      rebuild()

    menu.add("&File/&Open...", Shortcut.Command | 'o')(_ => name.takeFocus())
    menu.add(Recent, Shortcut.None, MenuFlag.Submenu)(_ => ())
    menu.add("&File/&Quit", Shortcut.Command | 'q')(_ => window.hide())
    open.setCallback { _ =>
      val n = name.value.trim
      if n.nonEmpty then openFile(n)
    }

    rebuild()
    window.show()
    App.run()
