// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A menu bar with keyboard shortcuts, an item that is greyed out until it
  * makes sense (Save), a check item that shows or hides the status bar, and
  * three radio items that pick the text size.
  */
object MenuBarOptions:
  def main(args: Array[String]): Unit =
    val window = Window(440, 260, "Menus")
    val column = Flex(0, 0, 440, 260).column()
    column.setPad(0)
    val menu = MenuBar()
    column.fixed(menu, 30)
    val text = Frame()
    text.label = "Hello, menus"
    text.labelSize = 16
    val status = Frame()
    status.label = "Ready"
    status.box = BoxType.ThinDownBox
    status.align = Align.Left | Align.Inside
    column.fixed(status, 24)
    column.end()
    window.end()
    window.resizable(column)

    // MenuItem handles go stale when items are added: look items up when needed.
    def save = menu.findItem("&File/&Save").get
    def changed(what: String): Unit = { status.label = what; save.activate() }
    def setSize(px: Int): Unit =
      text.labelSize = px
      text.redrawLabel()
      changed(s"Text size $px")

    menu.add("&File/&New", Shortcut.Command | 'n') { _ => text.label = "New document"; changed("New") }
    menu.add("&File/&Save", Shortcut.Command | 's', MenuFlag.Inactive | MenuFlag.MenuDivider) { _ =>
      status.label = "Saved"
      save.deactivate()
    }
    menu.add("&File/&Close", Shortcut.Command | 'w')(_ => window.hide())
    menu.add("&View/Status &bar", Shortcut.Command | '/', MenuFlag.Toggle | MenuFlag.Value | MenuFlag.MenuDivider) { m =>
      if m.mvalue.exists(_.value) then status.show() else status.hide()
      column.layout() // a Flex doesn't notice a child being shown or hidden
    }
    menu.add("&View/&Small", Shortcut.Command | '1', MenuFlag.Radio)(_ => setSize(12))
    menu.add("&View/&Medium", Shortcut.Command | '2', MenuFlag.Radio | MenuFlag.Value)(_ => setSize(16))
    menu.add("&View/&Large", Shortcut.Command | '3', MenuFlag.Radio)(_ => setSize(24))

    window.show()
    App.run()
