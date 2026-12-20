// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A menu that opens on a right click over a widget: an invisible MenuButton
  * of type Popup3 laid over it. Left clicks go through to the widget below.
  */
object RightClickMenu:
  def main(args: Array[String]): Unit =
    val window = Window(360, 240, "Right-click menu")
    val card   = Frame(30, 30, 300, 180, "Right-click me")
    card.box = BoxType.BorderBox
    val plain  = card.color

    // Created after the card, so it is on top and sees the clicks first.
    val menu = MenuButton(30, 30, 300, 180)
    menu.typeCode = MenuButtonType.Popup3.code // opens on the right button only, draws nothing
    window.end()

    def paint(color: Color, name: String): Unit =
      card.color = color
      card.label = s"$name (right-click to change)"
      card.redraw() // setting a colour doesn't redraw
    menu.add("Red")(_ => paint(Color.fromHex(0xf4c7c3), "Red"))
    menu.add("Green")(_ => paint(Color.fromHex(0xb7e1cd), "Green"))
    menu.add("Blue", Shortcut.None, MenuFlag.MenuDivider)(_ => paint(Color.fromHex(0xc6dafc), "Blue"))
    menu.add("Reset")(_ => paint(plain, "Plain"))

    window.show()
    App.run()
