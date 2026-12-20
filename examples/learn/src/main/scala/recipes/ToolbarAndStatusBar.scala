// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A toolbar at the top, a status bar at the bottom and the main area taking
  * all the space between: a Flex column where the toolbar and the status bar
  * have fixed heights. When the window is resized, only the main area grows.
  */
object ToolbarAndStatusBar:
  def main(args: Array[String]): Unit =
    val window = Window(480, 320, "Toolbar and status bar")
    val column = Flex(0, 0, 480, 320).column()
    column.setPad(0)

    val toolbar = Flex.row()
    toolbar.box = BoxType.ThinUpBox
    toolbar.setMargin(4)
    def tool(label: String, tip: String): Button =
      val b = Button()
      b.label = label
      b.tooltip = tip
      toolbar.fixed(b, 32)
      b
    val clear   = tool("@filenew", "Clear the text")
    val smaller = tool("A-", "Smaller text")
    val bigger  = tool("A+", "Bigger text")
    Frame() // a spacer: takes the rest of the row, so the buttons stay on the left
    toolbar.end()
    column.fixed(toolbar, 40)

    val editor = MultilineInput()
    editor.value = "Type here."
    editor.textSize = 14

    val status = Frame()
    status.box = BoxType.ThinDownBox
    status.align = Align.Left | Align.Inside
    column.fixed(status, 24)
    column.end()
    window.end()
    window.resizable(column)

    def update(): Unit =
      val words = editor.value.split("\\s+").count(_.nonEmpty)
      status.label = s"$words words, ${editor.value.length} characters, text size ${editor.textSize}"
    def resizeText(by: Int): Unit =
      editor.textSize = (editor.textSize + by).max(8).min(40)
      editor.redraw()
      update()

    editor.when = CallbackTrigger.Changed // on every keystroke
    editor.setCallback(_ => update())
    clear.setCallback { _ => editor.value = ""; update() }
    smaller.setCallback(_ => resizeText(-2))
    bigger.setCallback(_ => resizeText(2))

    update()
    window.show()
    App.run()
