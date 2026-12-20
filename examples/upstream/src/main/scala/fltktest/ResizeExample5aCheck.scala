package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample5a]] from outside: at the size the program sets,
  * A, B and C all scale in proportion, and every widget is where FLTK's
  * resize rule puts it at that size, a bigger one and the original.
  */
object ResizeExample5aCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize-example5a.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample5a.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{child, group, groups}
    val P        = _root_.fltktest.ResizeExample5a
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tl       = group("Original")
    val tr       = group("Horizontally Resized")
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    // each example's resizable is the group of A, B and C, which keeps
    // FLTK's default, itself
    val inner  = Seq(tl, tr).map(s => (s: Widget) -> Some(groups(s).head)).toMap
    val layout = ResizeChecks.layoutAt(win, (ww, wh), (ww + 90, wh), ResizeChecks.twoExamples(win, tr.label, inner))
    val abc    = groups(tr).head
    val Seq(a, b, c) = Seq("A", "B", "C").map(child(abc, _)): @unchecked
    assert(rectOf(tr) == Rect(320, 35, 350, 65), s"TR ${rectOf(tr)}")
    assert(rectOf(abc) == Rect(330, 45, 330, 45), s"group ${rectOf(abc)}")
    // 240 -> 330 wide: every box scales by 1.375 (rounded down at each edge)
    assert(rectOf(a) == Rect(343, 55, 110, 25), s"A ${rectOf(a)}")
    assert(rectOf(b) == Rect(467, 55, 55, 25), s"B ${rectOf(b)}")
    assert(rectOf(c) == Rect(536, 55, 110, 25), s"C ${rectOf(c)}")
    assert(rectOf(ra) == Rect(330, 100, 330, 35), s"arrow ${rectOf(ra)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(b) == Rect(430, 55, 40, 25), "not back to the original layout")
