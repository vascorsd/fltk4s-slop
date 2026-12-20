// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** The arrow keys move a box around a board. Keys go to the widget with the
  * keyboard focus, so the board takes the focus, and the button next to it
  * is told not to.
  */
object ArrowKeys:
  def main(args: Array[String]): Unit =
    val window = Window(360, 310, "Arrow keys")
    val board  = CustomWidget(10, 10, 340, 240)
    val status = Frame(10, 260, 240, 40, "Use the arrow keys.")
    status.align = Align.Left | Align.Inside
    val center = Button(260, 265, 90, 30, "Center")
    center.visibleFocus = false // a click on it leaves the focus (and the keys) with the board
    window.end()

    val size = 40
    var boxX = 0 // the box's top-left corner, relative to the board
    var boxY = 0
    def moveTo(x: Int, y: Int): Unit =
      boxX = x.max(0).min(board.w - size)
      boxY = y.max(0).min(board.h - size)
      status.label = s"The box is at ($boxX, $boxY)."
      board.redraw()

    board.draw({ b =>
      Draw.setDrawColor(Color.White)
      Draw.rectf(b.x, b.y, b.w, b.h)
      Draw.setDrawColor(if b.hasFocus then Color.DarkRed else Color.Dark3) // grey: keys go elsewhere
      Draw.rectf(b.x + boxX, b.y + boxY, size, size)
    }, superDraw = false)

    board.handle { (b, ev) =>
      ev match
        case Event.Focus | Event.Unfocus => b.redraw(); true // true on Focus: "send me the keys"
        case Event.Push                  => b.takeFocus(); true
        case Event.KeyDown =>
          App.eventKey match
            case Key.Left  => moveTo(boxX - 20, boxY); true
            case Key.Right => moveTo(boxX + 20, boxY); true
            case Key.Up    => moveTo(boxX, boxY - 20); true
            case Key.Down  => moveTo(boxX, boxY + 20); true
            case _         => false // not ours: Tab, Esc and shortcuts keep working
        case _ => false
    }
    center.setCallback(_ => moveTo((board.w - size) / 2, (board.h - size) / 2))

    moveTo((board.w - size) / 2, (board.h - size) / 2)
    window.show()
    board.takeFocus() // so the keys work before the first click
    App.run()
