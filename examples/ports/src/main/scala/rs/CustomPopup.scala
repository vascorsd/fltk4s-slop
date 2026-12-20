// Ported from fltk-rs `fltk/examples/custom_popup.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/custom_popup.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/custom_popup.rs: a popup menu made of a borderless
  * modal window of buttons, run with a nested event loop.
  *
  * Deviation: `popup` forgets the previous pick when it opens, so closing the
  * popup without picking (Esc) returns "" instead of the last pick again.
  */
object CustomPopup:
  final class PopupButton(label: String) extends WidgetWrapper[Button]:
    val widget: Button = Button().withLabel(label)
    widget.box = BoxType.FlatBox
    widget.handle { (b, ev) =>
      ev match
        case Event.Enter =>
          b.color = Color.Blue
          b.topWindow.foreach(_.redraw())
          true
        case Event.Leave =>
          b.color = Color.Background
          b.topWindow.foreach(_.redraw())
          true
        case _ => false
    }

  final class MyPopup(choices: Seq[String]):
    private var value = ""
    val win: Window   = Window().withSize(120, choices.length * 25)
    private val pack  = Pack().sizeOfParent()
    pack.box = BoxType.ThinUpFrame
    pack.color = Color.Black
    win.border = false
    win.makeModal(true)
    win.end()
    for choice <- choices do
      val but = PopupButton(choice).widget
      but.visibleFocus = false
      but.setCallback { b =>
        value = b.label
        win.hide()
      }
      pack.add(but)
    pack.autoLayout()

    def popup(x: Int, y: Int): String =
      value = "" // upstream keeps the last pick, which Esc then returned
      win.show()
      win.setPos(x, y)
      win.redraw()
      while win.shown do App.waitFor(1e6) // a nested event loop, like Rust's app::wait()
      value

  def main(args: Array[String]): Unit =
    val win = Window().withSize(400, 300)
    val frame = Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
    frame.box = BoxType.BorderFrame
    frame.color = Color.Red
    win.end()
    win.show()
    val menu = MyPopup(Seq("1st item", "2nd item", frame.box.name))
    frame.handle { (_, ev) =>
      ev match
        case Event.Push if App.eventButton == 3 => // the right button
          println(menu.popup(App.eventXRoot, App.eventYRoot))
          true
        case _ => false
    }
    App.run()
