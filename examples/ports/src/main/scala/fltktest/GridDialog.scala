// Ported from FLTK `test/grid_dialog.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_dialog.cxx
//   Copyright 2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/grid_dialog.cxx: a dialog like `fl_choice()` laid out with an
  * `Fl_Grid` of 2 rows and 6 columns: an icon, a message that rewraps as the
  * window resizes, and four buttons (Quit, Copy, Cancel, OK). Each button
  * prints its number and label; Quit hides the window; Copy puts the
  * message on the clipboard (when a user clicks it: the self-test doesn't).
  */
object GridDialog:
  // This demo program builds a flexible layout of a dialog similar
  // to fl_ask(), fl_choice(), and others.
  //
  // For <N> buttons we use an Fl_Grid with 2 rows and <N+2> columns:
  // - Cell (0, 0) (III) holds an icon (top left cell)
  // - Cell (0, 1) holds the message text; spans <N+1> columns
  // - Cell (1, n) holds buttons (2 <= n <= <N+1>)
  // - Column 1    (XX) is the resizable column; not used for buttons
  // - Column 2+   is used for buttons
  //      _________________________________________________
  //     |                                                 |
  //     |  III  Some message text ... ... ... ... ... ... |
  //     |  III  more message text ... ... ... ... ... ... |
  //     |  III  more message text ... ... ... ... ... ... |
  //     |       more message text ... ... ... ... ... ... |
  //     |       more message text ... ... ... ... ... ... |
  //     |       XX                      +––––––––+ +––––+ |
  //     |       XX  [more buttons ...]  | Cancel | | OK | |
  //     |       XX                      +––––––––+ +––––+ |
  //     |_________________________________________________|

  final val Rows    = 2
  final val Buttons = 4 // default = 4, use 1 to 5 to test
  final val Cols    = Buttons + 2
  final val ButtonH = 25
  final val IconW   = 60
  final val IconH   = 70
  final val Margin  = 10
  final val Gap     = 8

  // Button labels (left to right)
  val labels = Array("Quit", "Copy", "Cancel", "OK", "More ...")

  val tooltips = Array(
    "Quit this program",
    "Copy the message text to the clipboard",
    "Cancel - does nothing",
    "OK - does nothing",
    "More buttons could be added here")

  // button widths (left to right) to avoid font calculations
  val buttonW = Array(50, 50, 70, 40, 100)

  val colWeights = Array(0, 100, 0, 0, 0, 0, 0)
  val rowWeights = Array(100, 0, 0, 0, 0, 0, 0)

  val messageText =
    "This is a long message in an Fl_Grid based dialog " +
      "that may wrap over more than one line. " +
      "Resize the window to see how it (un)wraps."

  var messageBox: Frame = null // global only to simplify the code

  // Common button callback

  def buttonCb(w: Widget, v: Int): Unit =
    println(s"Button $v: '${w.label}'")
    v match
      case 0 => // Quit
        w.window.foreach(_.hide())
      case 1 => // Copy
        App.copy(messageBox.label)
        println("Message copied to clipboard.")
      case _ => ()
    Console.flush()

  def main(args: Array[String]): Unit =
    var minW = IconW + 2 * Margin + (Buttons + 1) * Gap
    val minH = IconH + 10 + 2 * Margin + Gap + ButtonH

    for i <- 0 until Buttons do minW += buttonW(i)

    val win = DoubleWindow(minW, minH, "Fl_Grid Based Dialog")

    val grid = Grid(0, 0, win.w, win.h)
    grid.setLayout(Rows, Cols, Margin, Gap)
    grid.color = Color.White
    grid.tooltip = "Resize the window to see this dialog \"in action\""

    // Child 0: Fl_Box for the "icon" or image (fixed size)

    val icon = Frame(0, 0, IconW, IconH, "ICON")
    grid.setWidget(icon, 0, 0, GridAlign.Top)
    icon.box = BoxType.ThinUpBox
    icon.color = Color(0xddffff00)
    icon.align = Align.Center | Align.Inside | Align.Clip
    icon.tooltip = "This could also be a full Fl_Image or subclass thereof"

    // Child 1: the message box

    messageBox = Frame(0, 0, 0, 0)
    grid.setWidget(messageBox, 0 until 1, 1 until Buttons + 2, GridAlign.Fill)
    messageBox.label = messageText
    messageBox.align = Align.Top | Align.Inside | Align.Wrap
    messageBox.tooltip = "The text in this box can be copied to the clipboard"

    // Children 2++: the buttons (left to right for tab navigation order)

    for i <- 0 until Buttons do
      val b = fltk.Button(0, 0, buttonW(i), ButtonH, labels(i))
      grid.setWidget(b, 1, i + 2)
      b.setCallback(buttonCb(_, i))
      b.tooltip = tooltips(i)

    grid.end()

    // set row and column weights for resizing

    for r <- 0 until Rows do grid.setRowWeight(r, rowWeights(r))
    for c <- 0 until Cols do grid.setColWeight(c, colWeights(c))

    // Set environment variable "FLTK_GRID_DEBUG=1" or uncomment this line:
    // grid.showGrid(true) // enable to display grid helper lines

    win.end()
    win.resizable(grid)
    win.sizeRange(minW, minH, 3 * minW, minH + 50)
    win.show()

    App.run()
    win.delete() // not necessary but useful to test for memory leaks
