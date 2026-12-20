package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** Checks [[Img]] from outside: the box shows the PNG, scaled
  * proportionally without expanding into 400x300, gray with alpha.
  */
object ImgCheck extends harness.Example:
  def source = harness.Source.cfltk("examples/img.c")
  def run(): Unit = _root_.cfltk.Img.main(Array.empty)

  override def selfTest(): Unit =
    val List(_, b) = RawFind.widgets: @unchecked // the window, the box
    val img = frame.Fl_Box_image(b.asInstanceOf[Ptr[Fl_Box]]).asInstanceOf[Ptr[Fl_Image]]
    assert(img != null, "box has no image")
    // 466x466 scaled proportionally, without expanding, into 400x300
    val (w, h) = (image.Fl_Image_width(img), image.Fl_Image_height(img))
    assert(w == 300 && h == 300, s"box image is ${w}x$h, expected 300x300")
    assert(image.Fl_Image_d(img) == 2, s"depth ${image.Fl_Image_d(img)}, expected 2 (gray+alpha)")
