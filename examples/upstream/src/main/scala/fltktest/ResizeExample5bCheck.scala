package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeExample5b]] from outside: at the size the program sets,
  * the AB and C groups share the extra width and give it to A and C while B
  * keeps its size, and every widget is where FLTK's resize rule puts it at
  * that size, a bigger one and the original.
  */
object ResizeExample5bCheck extends harness.Example:
  def source = harness.Source.fltk("test/resize-example5b.cxx")
  def run(): Unit = _root_.fltktest.ResizeExample5b.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    import ResizeChecks.{child, group, groups}
    val P        = _root_.fltktest.ResizeExample5b
    val (ww, wh) = (P.ww, P.wh)
    val win      = Find.window
    val tl       = group("Original")
    val tr       = group("Horizontally Resized")
    val ra       = Find.labelled[Frame]("Resized\nwidth")
    /** An example's group of the AB group, the C group and the box I under their border. */
    def outerOf(s: Group): Group = groups(s).head
    def boxI(s: Group): Widget   = outerOf(s).children.collect { case f: Frame => f }.head
    // each example's resizable is that group, its resizable the box I, the
    // AB group's A and the C group's C
    val inner = Seq(tl, tr).flatMap { s =>
      val Seq(ab, c) = groups(outerOf(s)): @unchecked
      Seq[(Widget, Option[Widget])](s -> Some(outerOf(s)), outerOf(s) -> Some(boxI(s)), ab -> Some(child(ab, "A")), c -> Some(child(c, "C")))
    }.toMap
    val layout = ResizeChecks.layoutAt(win, (ww, wh), (ww + 90, wh), ResizeChecks.twoExamples(win, tr.label, inner))
    val Seq(groupL, groupR) = groups(outerOf(tr)): @unchecked
    val (a, b, c, i) = (child(groupL, "A"), child(groupL, "B"), child(groupR, "C"), boxI(tr))
    assert(rectOf(tr) == Rect(320, 35, 350, 90), s"TR ${rectOf(tr)}")
    // the group's resizable is the small box I straddling the AB/C border
    // (455..495): the border moves by half the extra width (475 -> 520), so
    // each side gets 45 pixels, and each side gives them to its resizable
    // (A and C). B keeps its size.
    assert(rectOf(groupL) == Rect(330, 50, 190, 35) && rectOf(groupR) == Rect(520, 50, 140, 35),
      s"groups ${rectOf(groupL)} ${rectOf(groupR)}")
    assert(rectOf(a) == Rect(340, 55, 125, 25), s"A ${rectOf(a)}")
    assert(rectOf(b) == Rect(475, 55, 40, 25), s"B ${rectOf(b)}")
    assert(rectOf(c) == Rect(525, 55, 125, 25), s"C ${rectOf(c)}")
    assert(i.x == 455 && i.w == 130 && rectOf(ra) == Rect(455, 125, 130, 35), s"I ${rectOf(i)}, arrow ${rectOf(ra)}")
    ResizeRule.checkSizes(layout, (ww + 300, wh + 120), (ww, wh))
    assert(rectOf(b) == Rect(430, 55, 40, 25) && rectOf(i).w == 40, "not back to the original layout")
