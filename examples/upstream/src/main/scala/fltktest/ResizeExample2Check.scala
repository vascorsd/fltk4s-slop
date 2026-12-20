package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample2]] from outside: at the size the program sets,
  * only each group's middle box and the rows and columns crossing it grow,
  * the arrows span the resized box, and every widget is where FLTK's resize
  * rule puts it at that size, a bigger one and the original.
  */
object ResizeExample2Check extends harness.Example:
  def source = harness.Source.fltk("test/resize-example2.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample2.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{child, group}
    val P        = _root_.fltktest.ResizeExample2
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tr       = group("Horizontally Resized")
    val br       = group("Horizontally and Vertically Resized")
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    val ba       = Find.labelled[Frame]("Resized\nheight")
    // each example group's resizable is its middle box
    val examples = Seq("Horizontally Resized", "Vertically Resized", "Horizontally and Vertically Resized").map(group)
    val inner    = examples.map(g => (g: Widget) -> Some(child(g, "resizable"))).toMap
    val layout   = ResizeChecks.layoutAt(win, (ww, wh), (ww + 140, wh + 35), ResizeChecks.fourExamples(win, inner))
    // The outer groups resize as in resize-example1 (the bottom-right one is
    // the resizable)...
    assert(rectOf(tr) == Rect(245, 35, 315, 175), s"TR ${rectOf(tr)}")
    assert(rectOf(br) == Rect(245, 245, 315, 210), s"BR ${rectOf(br)}")
    // ...but inside, only the resizable box (x 280..350) takes the 140 extra
    // pixels: A left of it keeps its place and size, B and C cross it and
    // stretch, D and N right of it keep their size and move.
    val Seq(a, bb, c, d, n, m) = Seq("A", "B", "C", "D", "N", "resizable").map(child(tr, _)): @unchecked
    assert(rectOf(a) == Rect(245, 35, 35, 35), s"A ${rectOf(a)}")
    assert(rectOf(m) == Rect(280, 70, 210, 70), s"resizable ${rectOf(m)}")
    assert(rectOf(bb) == Rect(280, 35, 105, 35) && rectOf(c) == Rect(385, 35, 105, 35), s"B ${rectOf(bb)} C ${rectOf(c)}")
    assert(rectOf(d) == Rect(490, 35, 35, 35) && rectOf(n) == Rect(525, 35, 35, 175), s"D ${rectOf(d)} N ${rectOf(n)}")
    // the "Resized width" arrow spans the resized box
    val brBox = child(br, "resizable")
    assert(ra.x == brBox.x && ra.w == brBox.w, s"arrow ${rectOf(ra)}, box ${rectOf(brBox)}")
    assert(ba.y == brBox.y && ba.h == brBox.h, s"arrow ${rectOf(ba)}, box ${rectOf(brBox)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(brBox) == Rect(245 + P.bx, 245 + P.ey, P.rw, P.rh), "not back to the original layout")
