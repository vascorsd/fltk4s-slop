package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample3b]] from outside: at the size the program sets,
  * the message takes the extra size and the button below it stretches with
  * it, the arrows span the message, and every widget is where FLTK's resize
  * rule puts it at that size, a bigger one and the original.
  */
object ResizeExample3bCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize-example3b.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample3b.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{child, group}
    val P        = _root_.fltktest.ResizeExample3b
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tr       = group("Horizontally Resized")
    val br       = group("Horizontally and Vertically Resized")
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    val ba       = Find.labelled[Frame]("Resized\nheight")
    // each dialog's resizable is its message
    val dialogs = Seq("Horizontally Resized", "Vertically Resized", "Horizontally and Vertically Resized").map(group)
    val inner   = dialogs.map(g => (g: Widget) -> Some(child(g, "Out of Memory"))).toMap
    val layout  = ResizeChecks.layoutAt(win, (ww, wh), (ww + 50, wh + 35), ResizeChecks.fourExamples(win, inner))
    assert(rectOf(tr) == Rect(270, 35, 250, 90), s"TR ${rectOf(tr)}")
    assert(rectOf(br) == Rect(270, 160, 250, 125), s"BR ${rectOf(br)}")
    // the message takes the extra 50 pixels; the icon left of it stays. The
    // button's left edge (410) lies inside the message's span (320..460), so
    // it moves in proportion (410 + 50 * 90 / 140 = 442) while its right edge
    // moves the full 50: the button gets wider.
    val (icon, message, button) = (child(tr, "!"), child(tr, "Out of Memory"), child(tr, "Darn!"))
    assert(rectOf(icon) == Rect(280, 45, 30, 30), s"icon ${rectOf(icon)}")
    assert(rectOf(message) == Rect(320, 45, 190, 30), s"message ${rectOf(message)}")
    assert(rectOf(button) == Rect(442, 85, 68, 30), s"button ${rectOf(button)}")
    val (brMessage, brButton) = (child(br, "Out of Memory"), child(br, "Darn!"))
    assert(ra.w == brMessage.w && ba.h == brMessage.h, s"arrows ${rectOf(ra)} ${rectOf(ba)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(brMessage) == Rect(320, 170, 140, 30) && rectOf(brButton) == Rect(410, 210, 50, 30), "not back to the original layout")
