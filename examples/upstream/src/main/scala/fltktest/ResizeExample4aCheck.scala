package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample4a]] from outside: at the size the program sets,
  * only the second input grows, the arrow spans it, and every widget is
  * where FLTK's resize rule puts it at that size, a bigger one and the
  * original.
  */
object ResizeExample4aCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize-example4a.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample4a.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{group, groups}
    val P        = _root_.fltktest.ResizeExample4a
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tl       = group("Original")
    val tr       = group("Horizonally Resized") // sic
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    /** An example's row: btn, input, btn, input. */
    def row(s: Group): Group = groups(s).head
    // each example's resizable is its row, the row's its second input
    val inner = Seq(tl, tr).flatMap(s => Seq[(Widget, Option[Widget])](s -> Some(row(s)), row(s) -> Some(row(s).children(3)))).toMap
    val layout = ResizeChecks.layoutAt(win, (ww, wh), (ww + 90, wh), ResizeChecks.twoExamples(win, tr.label, inner))
    assert(rectOf(tr) == Rect(320, 35, 350, 65), s"TR ${rectOf(tr)}")
    // only the second input takes the extra 90 pixels
    val Seq(button1, input1, button2, input2) = row(tr).children: @unchecked
    assert(rectOf(button1) == Rect(340, 55, 40, 25) && rectOf(input1) == Rect(390, 55, 50, 25), s"first pair ${rectOf(button1)} ${rectOf(input1)}")
    assert(rectOf(button2) == Rect(460, 55, 40, 25), s"button2 ${rectOf(button2)}")
    assert(rectOf(input2) == Rect(510, 55, 140, 25), s"input2 ${rectOf(input2)}")
    assert(rectOf(ra) == Rect(510, 100, 140, 35), s"arrow ${rectOf(ra)}")
    val tlInput2 = row(tl).children(3)
    assert(rectOf(tlInput2) == Rect(225, 55, 50, 25), s"original ${rectOf(tlInput2)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(input2) == Rect(510, 55, 50, 25), "not back to the original layout")
