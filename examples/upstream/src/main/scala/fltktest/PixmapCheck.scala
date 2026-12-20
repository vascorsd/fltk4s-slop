package fltktest

import fltk.*
import harness.Find

/** Checks [[Pixmap]] from outside: the button shows the animation and a
  * separate greyed copy for its inactive state, both playing at half speed;
  * stop, step and play work; the toggles set the label's alignment and
  * deactivate the button.
  */
object PixmapCheck extends harness.Example:
  def source = harness.Source.fltk("test/pixmap.cxx")
  def run(): Unit = _root_.fltktest.Pixmap.main(Array.empty)

  override def selfTest(): Unit =
    val b = Find.labelled[Button]("Pixmap")
    val (pixmap, depixmap) = (b.image, b.deimage) match
      case (Some(i: AnimGifImage), Some(d: AnimGifImage)) => (i, d)
      case other                                          => throw AssertionError(s"images $other")
    def toggle(label: String, on: Boolean): Unit =
      val t = Find.labelled[ToggleButton](label)
      t.value = on
      t.doCallback()

    // both animations play; the deimage is a separate, greyed copy
    assert(pixmap.playing && depixmap.playing && depixmap.raw != pixmap.raw, s"playing ${pixmap.playing} ${depixmap.playing}")
    assert(pixmap.speed == 0.5 && depixmap.speed == 0.5, s"speed ${pixmap.speed} ${depixmap.speed}")
    assert(b.w == 140, "the canvas was resized (DONT_RESIZE_CANVAS)")

    Find.labelled[Button]("@||").doCallback()
    assert(!pixmap.playing && !depixmap.playing, "stop")
    // (no frame getter: this shows only that a step doesn't start playing)
    Find.labelled[Button]("@|>").doCallback()
    assert(!pixmap.playing, "step started the animation")
    Find.labelled[Button]("@>").doCallback()
    assert(pixmap.playing && depixmap.playing, "play")

    toggle("left", true); toggle("top", true)
    assert(b.align == (Align.Left | Align.Top), s"align ${b.align}")
    toggle("inside", true); toggle("text over", true)
    assert(b.align == (Align.Left | Align.Top | Align.Inside | Align.TextOverImage), s"align ${b.align}")
    toggle("left", false); toggle("top", false); toggle("inside", false); toggle("text over", false)
    assert(b.align == Align.Center, s"align ${b.align}")
    toggle("inactive", true)
    assert(!b.active, "inactive")
    App.flush() // draws the deimage
    toggle("inactive", false)
    assert(b.active, "active")
