// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** Buttons that light up under the mouse. FLTK sends a widget Enter when
  * the mouse comes in and Leave when it goes; the handle hook changes the
  * colour there. It returns true for Enter: FLTK sends Leave only to a
  * widget that took Enter. Buttons and frames take it anyway; the true makes
  * the hook work on any widget.
  */
object HoverEffects:
  val Normal = Color.rgb(225, 230, 240)
  val Lit    = Color.rgb(180, 205, 245)

  /** Lights `b` up while the mouse is over it. */
  def hover(b: Button): Unit =
    b.color = Normal
    b.handle { (w, event) =>
      if event == Event.Enter then
        w.color = Lit
        w.redraw()
        true // "this widget wants Leave too"
      else if event == Event.Leave then
        w.color = Normal
        w.redraw()
        true
      else false
    }

  def main(args: Array[String]): Unit =
    val window = Window(300, 170, "Hover")
    val pane   = Flex(20, 20, 260, 130).column()
    pane.setPad(10)
    for name <- List("New", "Open", "Save") do
      val b = Button()
      b.label = name
      b.box = BoxType.FlatBox
      hover(b)
    pane.end()
    window.end()
    window.show()
    App.run()
