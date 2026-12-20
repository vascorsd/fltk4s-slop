// Ported from cfltk `examples/img.c`
//   https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/examples/img.c
//   Copyright (c) 2019 Mohammed Alyousef. MIT: examples/upstream/licenses/cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package cfltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.*

/** cfltk examples/img.c, with the raw C API (`fltk.sys`), statement by statement.
  *
  * Differences from the C original:
  *  - the PNG path comes from the assets directory instead of the cwd;
  *  - `Fl_Box_set_image` stores a *copy* (cfltk's `bind_image(image->copy())`),
  *    so the loaded image is ours to delete afterwards. The C example leaks it.
  *    As in the C, the image is scaled before it is set, so that copy is
  *    resampled to 300x300 (FLTK's `copy()` is `copy(w(), h())`): on a HiDPI
  *    screen it is drawn from fewer pixels than the 466x466 PNG has. Kept
  *    statement by statement; fltk-core's `Widget.setImageScaled` sets first.
  */
object Img extends harness.Example:
  def source = harness.Source.cfltk("examples/img.c")

  private var b: Ptr[Fl_Box] = null

  def run(): Unit =
    image.Fl_register_images()
    val w = window.Fl_Window_new(100, 100, 400, 300, null)
    b = frame.Fl_Box_new(0, 0, 400, 300, null)
    window.Fl_Window_end(w)
    window.Fl_Window_show(w)
    window.Fl_Window_set_color(w, fltk.Color.White.code.toUInt)
    val path = harness.Assets("img.png")
    val i = Zone(image.Fl_PNG_Image_new(toCString(path))) // FLTK reads the file in the constructor
    assert(i != null && image.Fl_PNG_Image_fail(i) == 0, s"cannot load $path")
    image.Fl_PNG_Image_scale(i, 400, 300, 1, 0)
    frame.Fl_Box_set_image(b, i.asInstanceOf[Ptr[Byte]])
    image.Fl_PNG_Image_delete(i) // the box holds its own copy
    fl.Fl_run()

  override def selfTest(): Unit =
    val img = frame.Fl_Box_image(b).asInstanceOf[Ptr[Fl_Image]]
    assert(img != null, "box has no image")
    // 466x466 scaled proportionally, without expanding, into 400x300
    val (w, h) = (image.Fl_Image_width(img), image.Fl_Image_height(img))
    assert(w == 300 && h == 300, s"box image is ${w}x$h, expected 300x300")
    assert(image.Fl_Image_d(img) == 2, s"depth ${image.Fl_Image_d(img)}, expected 2 (gray+alpha)")
