package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[CustomDial]] from outside: the dial shows 10 with no arc at
  * the top, and a second dial set to 70 draws its arc over the top.
  */
object CustomDialCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/custom_dial.rs")
  def run(): Unit = _root_.rs.CustomDial.main(Array.empty)

  private def rgb(px: Array[Byte]): Seq[Int] =
    px.grouped(3).map(p => (p(0) & 0xff) << 16 | (p(1) & 0xff) << 8 | (p(2) & 0xff)).toSeq

  /** 10x10 pixels 75 px above the dial's centre: in the light gray half-disc,
    * and in the green arc only for values above about 52. None where the
    * screen can't be read back (e.g. Wayland).
    */
  private def topOfDial(win: WindowExt): Option[Seq[Int]] =
    win.redraw(); App.flush()
    Draw.captureWindowPart(win, 195, 120, 10, 10).map(img => try rgb(img.toRgbData) finally img.close())

  override def selfTest(): Unit =
    val win = Find.window
    // the wrapped Group (Rust's Deref) and its value frame
    val g = Find.all[Group].head
    assert(g.childCount == 1 && g.labelSize == 22, s"group: ${g.childCount} children, label size ${g.labelSize}")
    val valueFrame = Find.all[Frame].head
    assert(valueFrame.label == "10", s"value '${valueFrame.label}'")
    // the draw hook ran with value 10: no arc at the top yet
    // macOS can always read the screen back: there, a failed read-back must not skip the checks
    assert(topOfDial(win).isDefined || !scala.scalanative.meta.LinktimeInfo.isMac, "can't read the window back")
    topOfDial(win).foreach(px => assert(px.forall(_ == 0xe6e6e6), s"value 10: ${px.distinct.map(_.toHexString)}"))

    // The program's dial isn't reachable from outside (only its Group is):
    // a dial of our own, outside any window, set to 70 and drawn offscreen.
    val dial = Group.unparented(_root_.rs.CustomDial.MyDial(100, 100, 200, 200, "CPU Load %"))
    try
      dial.setValue(70)
      assert(dial.value == 70, s"value ${dial.value}")
      val label = dial.widget.child(0).map(_.label)
      assert(label.contains("70"), s"value frame $label")
      // redrawn with value 70: the arc covers the top (give or take colour management)
      Using.resource(ImageSurface(200, 200)) { surf =>
        surf.draw(dial.widget)
        Using.resource(surf.image()) { img =>
          val px  = rgb(img.toRgbData)
          val top = for y <- 20 until 30; x <- 95 until 105 yield px(y * img.dataW + x)
          def near(c: Int, want: Int) = Seq(16, 8, 0).forall(s => (((c >> s) & 0xff) - ((want >> s) & 0xff)).abs < 12)
          assert(top.forall(near(_, 0xb0bf1a)), s"value 70: ${top.distinct.map(_.toHexString)}")
        }
      }
    finally dial.widget.delete()
