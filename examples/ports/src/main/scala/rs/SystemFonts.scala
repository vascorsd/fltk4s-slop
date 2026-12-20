// Ported from fltk-rs `fltk/examples/system_fonts.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/system_fonts.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/system_fonts.rs: loads all system fonts and shows each
  * name in its own face, one every half second, from a `waitEvent` loop.
  */
object SystemFonts:
  def main(args: Array[String]): Unit =
    App.init()
    App.loadSystemFonts()
    val fonts = App.fonts
    val wind = Window().withSize(400, 300)
    val frame = Frame().sizeOf(wind)
    frame.labelSize = 30
    wind.color = Color.White
    wind.end()
    wind.show()
    println(s"The system has ${fonts.length} fonts!\nStarting slideshow!")
    var i = 0
    while App.waitEvent() do
      if i == fonts.length then i = 0
      frame.label = s"[${fonts(i)}]"
      frame.labelFont = Font.byIndex(i)
      App.sleep(0.5)
      i += 1
