package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample1]] from outside: at the size the program sets,
  * the bottom-right group takes the extra size and every box in a resized
  * group scales in proportion, and every widget is where FLTK's resize rule
  * puts it at that size, a bigger one and the original.
  */
object ResizeExample1Check extends harness.Example:
  def source = harness.Source.fltk("test/resize-example1.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample1.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{child, group}
    val P        = _root_.fltktest.ResizeExample1
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tl       = group("Original Size")
    val tr       = group("Horizontally Resized")
    val bl       = group("Vertically Resized")
    val br       = group("Horizontally and Vertically Resized")
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    // each example group is its own resizable (FLTK's default), except the original-size one
    val layout = ResizeChecks.layoutAt(win, (ww, wh), (ww + 140, wh + 35), ResizeChecks.fourExamples(win, Map.empty))
    // The program made the window 140 wider and 35 taller. The resizable is
    // the bottom-right group, so the right column takes all the extra width
    // and the bottom row all the extra height.
    assert(rectOf(tl) == Rect(35, 35, 175, 175), s"TL ${rectOf(tl)}")
    assert(rectOf(tr) == Rect(245, 35, 315, 175), s"TR ${rectOf(tr)}")
    assert(rectOf(bl) == Rect(35, 245, 175, 210), s"BL ${rectOf(bl)}")
    assert(rectOf(br) == Rect(245, 245, 315, 210), s"BR ${rectOf(br)}")
    // each group is its own resizable: 175 -> 315 wide scales every column 1.8x
    val (a, n) = (child(tr, "A"), child(tr, "N"))
    assert(a.w == 63 && n.x == 245 + 252, s"A ${rectOf(a)}, N ${rectOf(n)}")
    assert(child(tl, "A").w == 35, "the original-size group was resized")
    assert(rectOf(ra) == Rect(245, 455, 315, 35), s"resized-width arrow ${rectOf(ra)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(child(br, "N")) == Rect(245 + P.nx, 245 + P.ay, P.aw, P.nh), "not back to the original layout")
