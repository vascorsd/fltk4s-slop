package fltktest

import fltk.*
import harness.Find

/** Checks [[Bitmap]] from outside: the button shows the 75x75 bitmap, the
  * toggles set its label alignment, and "inactive" deactivates it.
  */
object BitmapCheck extends harness.Example:
  def source = harness.Source.fltk("test/bitmap.cxx")
  def run(): Unit = _root_.fltktest.Bitmap.main(Array.empty)

  override def selfTest(): Unit =
    val b = Find.labelled[fltk.Button]("Bitmap")
    def click(label: String): Unit =
      val t = Find.labelled[ToggleButton](label)
      t.value = !t.value
      t.doCallback()
    assert(b.image.exists(i => i.w == 75 && i.h == 75), s"bitmap is ${b.image.map(i => s"${i.w}x${i.h}")}")
    click("left"); click("top")
    assert(b.align == (Align.Left | Align.Top), s"align ${b.align.name}")
    click("inside"); click("text over")
    assert(b.align == (Align.Left | Align.Top | Align.Inside | Align.TextOverImage), s"align ${b.align.code}")
    click("left"); click("top"); click("inside"); click("text over")
    assert(b.align == Align.Center)
    click("inactive")
    assert(!b.active, "inactive toggle didn't deactivate the button")
    click("inactive")
    assert(b.active)
