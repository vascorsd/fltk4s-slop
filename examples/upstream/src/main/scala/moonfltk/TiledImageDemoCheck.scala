package moonfltk

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[TiledImageDemo]] from outside: the group's image is tiled every
  * 64 px (the porsche tile), and Close hides the window.
  */
object TiledImageDemoCheck extends harness.Example:
  def source = harness.Source.moonFltk("examples/fltk/tiled_image.lua", harness.Source.fltk("test/tiled_image.cxx"))
  def run(): Unit = _root_.moonfltk.TiledImageDemo.main(Array.empty)

  override def selfTest(): Unit =
    val window = Find.window
    val group  = Find.all[Group].head
    assert(group.image.exists(_.isInstanceOf[TiledImage]), s"group image is ${group.image}")
    // the porsche tile (64x64) repeats: pixel (5, 5) equals pixel (69, 69)
    Using.resource(ImageSurface(400, 400)) { surf =>
      surf.draw(group)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        def at(x: Int, y: Int) = { val i = (y * 400 + x) * 3; (px(i), px(i + 1), px(i + 2)) }
        val pts = Seq((5, 5), (30, 20), (50, 40))
        assert(pts.forall((x, y) => at(x, y) == at(x + 64, y + 64)), "not tiled every 64 px")
        assert(pts.map(at.tupled).distinct.size > 1, "flat colour: no image drawn")
      }
    }
    Find.labelled[Button]("Close").doCallback()
    assert(!window.shown, "Close didn't hide the window")
