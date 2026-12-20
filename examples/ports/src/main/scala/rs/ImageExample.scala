// Ported from fltk-rs `fltk/examples/image.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/image.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/image.rs: a SharedImage as a label image, scaled after
  * it was set. (Named ImageExample: an `rs.Image` would clash with `fltk.Image`.)
  */
object ImageExample:
  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gleam)
    val wind  = Window().withSize(400, 300)
    val frame = Frame().sizeOfParent()

    val image = SharedImage.load("assets/calc.jpg")
    // Setting an image gives the frame a copy, but a SharedImage's copy is the
    // same pooled image with its reference count raised: closing `image` drops
    // only this handle's reference.
    frame.image = Some(image)
    image.close()
    frame.image.get.scale(200, 200, proportional = true, canExpand = true)

    // To remove an image:
    // frame.image = None

    wind.end()
    wind.makeResizable(true)
    wind.show()
    App.run()
