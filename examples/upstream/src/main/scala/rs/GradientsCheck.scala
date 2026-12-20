package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Gradients]] from outside: the window drawn offscreen goes from
  * red to blue, and the SVG frame gets bluer towards the bottom.
  */
object GradientsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/gradients.rs")
  def run(): Unit = _root_.rs.Gradients.main(Array.empty)

  override def selfTest(): Unit =
    // render the whole window offscreen and check the gradients' ends
    Using.resource(ImageSurface(300, 300)) { surf =>
      surf.draw(Find.window)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        def at(x: Int, y: Int) = { val i = (y * 300 + x) * 3; (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff) }
        // the window background: red on the left, blue on the right
        val (lr, _, lb) = at(1, 200)
        val (rr, _, rb) = at(298, 200)
        assert(lr > 200 && lb < 60 && rr < 60 && rb > 150, s"window gradient: left ${at(1, 200)}, right ${at(298, 200)}")
        // the SVG frame: red at the top, cyan at the bottom (both inactive): more blue at the bottom
        val (_, _, tb) = at(250, 2)
        val (_, _, bb) = at(250, 97)
        assert(bb > tb, s"svg gradient: top ${at(250, 2)}, bottom ${at(250, 97)}")
      }
    }
