package fltktest

import fltk.*
import harness.Find

/** Checks [[GridDialog]] from outside: the grid keeps the icon at the top
  * left, the buttons at their widths on the bottom right, and gives the
  * message the rest, at three window sizes; the buttons print their number
  * and label, and Quit hides the window. Copy is never pressed: it would
  * overwrite the clipboard.
  */
object GridDialogCheck extends harness.Example:
  def source = harness.Source.fltk("test/grid_dialog.cxx")
  def run(): Unit = Find.keepingOutput(_root_.fltktest.GridDialog.main(Array.empty))

  override def selfTest(): Unit =
    val win = Find.window
    val icon = Find.labelled[Frame]("ICON")
    val message = _root_.fltktest.GridDialog.messageBox
    val buttons = List("Quit", "Copy", "Cancel", "OK").map(Find.labelled[fltk.Button](_))
    // the minimum size: the icon, the buttons, the margins and gaps
    assert(win.w == 60 + 2 * 10 + 5 * 8 + 210 && win.h == 70 + 10 + 2 * 10 + 8 + 25, s"window ${win.w}x${win.h}")

    def check(w: Int, h: Int): Unit =
      win.resize(win.x, win.y, w, h)
      assert(icon.x == 10 && icon.y == 10 && icon.w == 60 && icon.h == 70, s"icon ${icon.x},${icon.y} ${icon.w}x${icon.h}")
      // the buttons keep their widths, right-aligned, 8 px apart, at the bottom
      assert(buttons.map(_.w) == List(50, 50, 70, 40) && buttons.forall(_.h == 25), buttons.map(b => (b.w, b.h)).toString)
      assert(buttons.last.x + 40 == w - 10 && buttons.forall(_.y == h - 10 - 25), buttons.map(b => (b.x, b.y)).toString)
      assert(buttons.sliding(2).forall { case List(a, b) => b.x == a.x + a.w + 8 })
      // the message: from the icon's column to the right margin, above the buttons
      assert(message.x == 10 + 60 + 8 && message.x + message.w == w - 10 && message.y == 10 &&
        message.y + message.h + 8 == buttons.head.y, s"message ${message.x},${message.y} ${message.w}x${message.h}")
    check(win.w, win.h)
    check(700, 183)
    check(330, 133)

    // the buttons print their number and label; not Copy (the clipboard)
    buttons(2).doCallback()
    buttons(3).doCallback()
    assert(Find.printed.takeRight(2) == List("Button 2: 'Cancel'", "Button 3: 'OK'"), Find.printed.toString)
    buttons(0).doCallback()
    assert(!win.shown && Find.printed.last == "Button 0: 'Quit'", "Quit left the window shown")
    win.show() // for the screenshot
