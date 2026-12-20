// Ported from fltk-rs `fltk/examples/hello_flex.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/hello_flex.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/hello_flex.rs. */
object HelloFlex:
  def main(args: Array[String]): Unit =
    val wind = Window().withSize(400, 300)
    val col = Flex.defaultFill().column()
    col.setMargins(120, 80, 120, 80)
    val frame = Frame()
    val but = Button().withLabel("Click me!")
    col.fixed(but, 40)
    col.end()
    wind.end()
    wind.show()
    but.setCallback(_ => frame.label = "Hello world")
    App.run()
