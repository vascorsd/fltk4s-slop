package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample4b]] from outside: at the size the program sets,
  * the two halves of the row scale in proportion and each gives its share
  * to its input, and every widget is where FLTK's resize rule puts it at
  * that size, a bigger one and the original.
  */
object ResizeExample4bCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize-example4b.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample4b.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{group, groups}
    val P        = _root_.fltktest.ResizeExample4b
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tl       = group("Original")
    val tr       = group("Horizonally Resized") // sic
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    // each half of an example (btn, input) has its input as resizable; the
    // example itself keeps FLTK's default, itself
    val inner = Seq(tl, tr).flatMap(c => groups(c).map(half => (half: Widget) -> Some(half.children(1)))).toMap
    val layout = ResizeChecks.layoutAt(win, (ww, wh), (ww + 90, wh), ResizeChecks.twoExamples(win, tr.label, inner))
    assert(rectOf(tr) == Rect(320, 35, 350, 65), s"TR ${rectOf(tr)}")
    // the outer group is its own resizable (FLTK's default): its two halves scale in proportion
    // (330..450 -> 333..495, 450..570 -> 495..656), and each half gives its
    // share to its input
    val Seq(left, right) = groups(tr): @unchecked
    val Seq(button1, input1) = left.children: @unchecked
    val Seq(button2, input2) = right.children: @unchecked
    assert(rectOf(left) == Rect(333, 45, 162, 45) && rectOf(right) == Rect(495, 45, 161, 45),
      s"halves ${rectOf(left)} ${rectOf(right)}")
    assert(rectOf(button1) == Rect(343, 55, 40, 25) && rectOf(input1) == Rect(393, 55, 92, 25),
      s"first pair ${rectOf(button1)} ${rectOf(input1)}")
    assert(rectOf(button2) == Rect(505, 55, 40, 25) && rectOf(input2) == Rect(555, 55, 91, 25),
      s"second pair ${rectOf(button2)} ${rectOf(input2)}")
    // the arrow is in the right half of its own two-part group: it ends up
    // over the second input, near but not exactly its size
    assert(rectOf(ra) == Rect(555, 100, 95, 35), s"arrow ${rectOf(ra)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(input2) == Rect(510, 55, 50, 25), "not back to the original layout")
