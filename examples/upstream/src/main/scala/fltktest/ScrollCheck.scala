package fltktest

import fltk.*
import harness.Find

/** Checks [[Scroll]] from outside: the scroll holds the 80 buttons and the
  * drawing and scrolls them; the choices set which scrollbars show and on
  * which side; the light button sets the scroll's box.
  */
object ScrollCheck extends harness.Example:
  def source = harness.Source.fltk("test/scroll.cxx")
  def run(): Unit = _root_.fltktest.Scroll.main(Array.empty)

  override def selfTest(): Unit =
    val s       = Find.all[fltk.Scroll].head
    val but1    = Find.labelled[LightButton]("box")
    val choice  = Find.labelled[Choice]("type():")
    val achoice = Find.labelled[Choice]("scrollbar.align():")
    val vs      = s.scrollbar
    val hs      = s.hscrollbar
    val sb      = s.scrollbarSize match { case 0 => App.scrollbarSize; case z => z }
    /** Picks item `i` of a Choice as the user would, and lets the scroll lay out. */
    def pick(c: Choice, i: Int): Unit =
      c.value = i
      c.at(i).get.doCallback(c)
      s.window.foreach(_.redraw())
      App.flush()

    assert(s.contents.size == 81 && s.scrollType == ScrollType.Both, s"${s.contents.size} children, type ${s.scrollType}")
    assert(s.contents.count(_.isInstanceOf[CustomWidget]) == 1, "no drawing in the scroll")
    assert(choice.choice.contains("BOTH") && achoice.choice.contains("right+bottom"), s"${choice.choice} ${achoice.choice}")
    // the contents are taller than the scroll, so the vertical scrollbar
    // shows (on the right); it narrows the view below the contents' width,
    // so the horizontal one shows too (at the bottom)
    App.flush()
    assert(vs.visible && hs.visible && vs.x == s.x + s.w - sb && hs.y == s.y + s.h - sb,
      s"v ${vs.visible} at x ${vs.x}, h ${hs.visible} at y ${hs.y}")

    s.scrollTo(0, 100)
    val b0 = s.contents.head
    assert(s.yposition == 100 && b0.label == "0" && b0.y == -100, s"y ${s.yposition}, button 0 at ${b0.y}")

    pick(choice, 6) // BOTH_ALWAYS
    assert(s.scrollType == ScrollType.BothAlways && vs.visible && hs.visible, s"type ${s.scrollType}, h ${hs.visible}")
    assert(hs.y == s.y + s.h - sb, s"horizontal scrollbar at y ${hs.y}")
    pick(achoice, 0) // left+top
    assert(vs.x == s.x && hs.y == s.y, s"scrollbars at x ${vs.x}, y ${hs.y}")
    pick(choice, 0) // no scrollbars
    assert(!vs.visible && !hs.visible, "scrollbars shown with type 0")
    pick(choice, 2) // VERTICAL
    pick(achoice, 3)
    assert(vs.visible && !hs.visible && vs.x == s.x + s.w - sb, s"v ${vs.visible} at ${vs.x}, h ${hs.visible}")

    but1.value = true; but1.doCallback()
    assert(s.box == BoxType.DownFrame, s"box ${s.box}")
    but1.value = false; but1.doCallback()
    assert(s.box == BoxType.NoBox, s"box ${s.box}")
