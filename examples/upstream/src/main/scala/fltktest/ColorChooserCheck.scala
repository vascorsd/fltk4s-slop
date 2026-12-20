package fltktest

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[ColorChooser]] from outside: the start color, the RGB image, the
  * gray ramp, and a color picked in `fl_color_chooser()` becoming the
  * background (with a hint color that contrasts with it).
  */
object ColorChooserCheck extends harness.Example:
  def source = harness.Source.fltk("test/color_chooser.cxx")
  def run(): Unit = _root_.fltktest.ColorChooser.main(Array.empty)

  /** Pixel (x, y) of widget `w` drawn offscreen. */
  private def pixel(w: Widget, x: Int, y: Int): (Int, Int, Int) =
    Using.resource(ImageSurface(w.w, w.h)) { surf =>
      surf.draw(w)
      Using.resource(surf.image()) { img =>
        val px = img.toRgbData
        val i  = (y * img.w + x) * 3
        (px(i) & 0xff, px(i + 1) & 0xff, px(i + 2) & 0xff)
      }
    }

  override def selfTest(): Unit =
    val fullcolorCell = Color(16) // FL_FREE_COLOR
    val box      = Find.all[Frame].head
    val hint     = Find.labelled[Frame]("Pick background color with buttons:")
    val imageBox = Find.all[Frame].find(_.image.isDefined).getOrElse(throw AssertionError("no image box"))
    val p        = Find.labelled[Frame]("lines")
    assert(fullcolorCell.toRgb == (145, 159, 170) && box.color == fullcolorCell, s"start color ${box.color.toRgb}")
    assert(imageBox.image.exists(i => i.w == 100 && i.h == 100 && i.depth == 3))
    // the gray ramp: darkest on the left, lightest on the right
    val (l, _, _) = pixel(p, 0, 60)
    val (r, _, _) = pixel(p, 23, 60)
    assert(l < 30 && r > 220, s"gray ramp from $l to $r")
    // fl_color_chooser(): a timer sets the dialog's color and presses OK
    // (fl_show_colormap() isn't tested: only a click or a key ends it)
    var title = ""
    App.addTimeout(0.0) { _ =>
      App.modal.foreach { w =>
        title = w.label
        w.child(0).collect { case cc: fltk.ColorChooser => cc.setRgb(10, 20, 30) }
        w.child(2).foreach(_.doCallback()) // OK
      }
    }
    Find.labelled[fltk.Button]("fl_color_chooser()").doCallback() // runs the dialog's loop until OK
    assert(title == "New color:", s"dialog title '$title'")
    assert(box.color == fullcolorCell && fullcolorCell.toRgb == (10, 20, 30), s"color is ${fullcolorCell.toRgb}")
    assert(hint.labelColor == Color.Black.contrast(fullcolorCell))
    assert(hint.labelColor != Color.Black, "dark background: the hint should switch to a light color")
