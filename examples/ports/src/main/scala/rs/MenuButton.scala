// Ported from fltk-rs `fltk/examples/menubutton.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/menubutton.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/menubutton.rs: a right-click popup menu over a frame. */
object MenuButton:
  def main(args: Array[String]): Unit =
    val win = Window().withSize(400, 300)
    val frame = Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
    frame.box = BoxType.BorderFrame
    frame.color = Color.Red
    val menu = fltk.MenuButton()
      .sizeOf(frame)
      .centerOf(frame)
      .withType(MenuButtonType.Popup3.code)
    menu.addChoice("1st menu item\t|2nd menu item\t|3rd menu item\t")
    // upstream prints the Option with `{:?}`; this prints the label itself
    menu.setCallback(m => m.choice.foreach(println))
    win.end()
    win.show()
    App.run()
