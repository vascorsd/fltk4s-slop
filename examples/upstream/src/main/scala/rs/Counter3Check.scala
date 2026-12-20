package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Counter3]] from outside: the button counts, keeps its fixed
  * 60x60 size, and the bar's draw hook paints the gray shadow under it.
  */
object Counter3Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter3.rs")
  def run(): Unit = _root_.rs.Counter3.main(Array.empty)

  override def selfTest(): Unit =
    val count = Find.all[Frame].find(_.label == "0").getOrElse(throw AssertionError("no count"))
    val but   = Find.labelled[Button]("@+6plus")
    but.doCallback(); but.doCallback()
    assert(count.label == "2", s"count is '${count.label}'")
    assert(but.w == 60 && but.h == 60, s"button is ${but.w}x${but.h}")
    // the hook draws a 3 px (211,211,211) strip under the 60 px bar, where
    // the white window would show otherwise
    val win = Find.window
    Using.resource(ImageSurface(win.w, win.h)) { surf =>
      surf.draw(win)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val i  = (61 * img.dataW + win.w / 2) * img.depth
        val rgb = (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
        assert(Seq(rgb._1, rgb._2, rgb._3).forall(c => (c - 211).abs < 10), s"no shadow under the bar: $rgb")
      }
    }
