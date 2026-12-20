package fltkhs

import fltk.*
import harness.Find

/** Checks [[Pack]] from outside: the pack stacks its buttons vertically and
  * grows to fit them; the slider sets the spacing, HORIZONTAL lays them out
  * side by side.
  */
object PackCheck extends harness.Example:
  def source = harness.Source.fltkhsDemos("src/Examples/pack.hs", harness.Source.fltk("test/pack.cxx"))
  def run(): Unit = _root_.fltkhs.Pack.main(Array.empty)

  override def selfTest(): Unit =
    val scrolled = Find.all[Scroll].head
    val pack     = Find.all[fltk.Pack].head
    val vs       = Find.all[HorValueSlider].head
    val lb1      = Find.labelled[LightButton]("HORIZONTAL")
    // Vertical: full width, stacked 25px apart; the Pack grows to fit (24 * 25).
    val cs = pack.children
    assert(cs.forall(_.w == cs(0).w) && cs(0).w > 300 && cs(1).y - cs(0).y == 25, s"${cs(0).w} ${cs(1).y - cs(0).y}")
    assert(pack.h >= 600, s"pack h=${pack.h}")
    assert(scrolled.contents == Seq(pack), "Scroll.contents should hide the scrollbars")
    vs.value = 5; vs.doCallback()
    assert(pack.spacing == 5)
    lb1.value = true; lb1.doCallback()
    // Packs lay out at draw time; force one now.
    pack.window.foreach(_.redraw())
    App.flush()
    assert(pack.packType == PackType.Horizontal && cs(1).x - cs(0).x == 30 && cs(0).h == cs(1).h && cs(0).h > 200,
      s"type ${pack.packType.code}, dx ${cs(1).x - cs(0).x}, h ${cs(0).h}")
