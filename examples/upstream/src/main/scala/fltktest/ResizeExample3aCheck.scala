package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample3a]] from outside: at the size the program sets,
  * the icon takes the extra size while the message and button move, the
  * arrows span the icon, and every widget is where FLTK's resize rule puts
  * it at that size, a bigger one and the original.
  */
object ResizeExample3aCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize-example3a.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample3a.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{child, group}
    val P        = _root_.fltktest.ResizeExample3a
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tr       = group("Horizontally Resized")
    val br       = group("Horizontally and Vertically Resized")
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    val ba       = Find.labelled[Frame]("Resized\nheight")
    // each dialog's resizable is its icon
    val dialogs = Seq("Horizontally Resized", "Vertically Resized", "Horizontally and Vertically Resized").map(group)
    val inner   = dialogs.map(g => (g: Widget) -> Some(child(g, "!"))).toMap
    val layout  = ResizeChecks.layoutAt(win, (ww, wh), (ww + 50, wh + 35), ResizeChecks.fourExamples(win, inner))
    assert(rectOf(tr) == Rect(270, 35, 250, 90), s"TR ${rectOf(tr)}")
    assert(rectOf(br) == Rect(270, 160, 250, 125), s"BR ${rectOf(br)}")
    // the icon takes the extra 50 pixels; message and button just move
    val (icon, message, button) = (child(tr, "!"), child(tr, "Out of Memory"), child(tr, "Darn!"))
    assert(rectOf(icon) == Rect(280, 45, 80, 30), s"icon ${rectOf(icon)}")
    assert(rectOf(message) == Rect(370, 45, 140, 30), s"message ${rectOf(message)}")
    assert(rectOf(button) == Rect(460, 85, 50, 30), s"button ${rectOf(button)}")
    val brIcon = child(br, "!")
    assert(rectOf(brIcon) == Rect(280, 170, 80, 65) && child(br, "Darn!").h == 30, s"icon ${rectOf(brIcon)}")
    assert(ra.w == brIcon.w && ba.h == brIcon.h, s"arrows ${rectOf(ra)} ${rectOf(ba)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(brIcon) == Rect(280, 170, 30, 30), "not back to the original layout")
