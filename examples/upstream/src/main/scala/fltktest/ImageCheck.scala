package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Image]] from outside: the button draws its RGBA image inside it,
  * outside alignments move it out, and the inactive button draws the grayed
  * copy.
  */
object ImageCheck extends harness.Example:
  def source = harness.Source.fltk("test/image.cxx")
  def run(): Unit = _root_.fltktest.Image.main(Array.empty)

  /** Pixels of `b` (drawn offscreen) that are strongly red, as the image's
    * upper-left corner is.
    */
  private def redPixels(b: Widget): Int =
    Using.resource(ImageSurface(b.w, b.h)) { surf =>
      surf.draw(b)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        (0 until img.w * img.h).count(i => (px(3 * i) & 0xff) > 180 && (px(3 * i + 1) & 0xff) < 100 && (px(3 * i + 2) & 0xff) < 100)
      }
    }

  override def selfTest(): Unit =
    val (width, height) = (100, 100)
    val b = Find.labelled[fltk.Button]("Image w/Alpha")
    def click(label: String): Unit =
      val t = Find.labelled[ToggleButton](label)
      t.value = !t.value
      t.doCallback()
    assert(b.image.exists(i => i.w == width && i.h == height && i.depth == 4), "RGBA image")
    assert(b.deimage.exists(i => i.w == width && i.h == height), "inactive image")
    // the image is drawn (with its label, inside the button: centered alignment)
    val red = redPixels(b)
    assert(red > 100, s"only $red red pixels: image not drawn")
    click("right"); click("bottom")
    assert(b.align == (Align.Right | Align.Bottom), s"align ${b.align.code}")
    // outside alignments move the whole label, image included, out of the button
    assert(redPixels(b) < red / 10, "image still inside the button with an outside alignment")
    click("right"); click("bottom")
    assert(b.align == Align.Center, s"align ${b.align.code}")
    // inactive: the grayed copy is drawn instead
    click("inactive")
    assert(!b.active)
    val grayed = redPixels(b)
    assert(grayed < red / 2, s"inactive image not grayed: $grayed red pixels, active $red")
    click("inactive")
    assert(b.active, "not re-activated")
    val again = redPixels(b) // (not always identical: about 5% more on later draws, seen on macOS)
    assert(math.abs(again - red) <= red / 10, s"$again red pixels after re-activating, $red before")
