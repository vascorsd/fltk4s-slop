// Ported from fltk-rs `fltk/examples/composite_widgets.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/composite_widgets.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/composite_widgets.rs: a "button" made of a Group (with a
  * close button inside) that runs its callback when pushed.
  *
  * Deviations: a push on the close button no longer also runs the group's
  * callback (the group's `handle` hook runs after FLTK's, which gave the push
  * to the button), and closing a group lays the column out again, so the
  * others fill the space instead of leaving a gap.
  */
object CompositeWidgets:
  final class MyButton(w: Int, h: Int) extends WidgetWrapper[Group]:
    val widget: Group = Group(0, 0, w, h)
    widget.box = BoxType.RFlatBox
    widget.color = Color.fromHex(0x01579b)
    widget.align = Align.Center
    val btn = Button(widget.x + 420, widget.y + 35, 30, 25, "@1+")
    btn.box = BoxType.OFlatBox
    btn.color = Color.fromHex(0xf49da9)
    btn.setCallback { _ =>
      widget.hide()
      // a Flex lays out again only when told to (or resized)
      widget.parent.foreach { case f: Flex => f.layout(); case _ => () }
    }
    widget.end()
    widget.handle { (g, ev) =>
      ev match
        case Event.Push if !App.eventInsideWidget(btn) => g.doCallback(); true
        case _                                         => false
    }
    export widget.{label, label_=, visible}

  def main(args: Array[String]): Unit =
    App.visibleFocus = false
    val win = Window().withSize(500, 400)
    win.makeResizable(true)
    win.color = Color.Black
    val col = Flex.defaultFill().column()
    col.margin = 20
    col.pad = 10

    for i <- 0 until 3 do
      val label = s"Button ${i + 1}"
      val but   = MyButton(500, 100)
      but.label = label
      but.widget.setCallback(_ => println(label))

    col.end()
    win.end()
    win.show()
    App.run()
