// Ported from fltk-rs `fltk/examples/composite_widgets.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/composite_widgets.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/composite_widgets.rs: a "button" made of a Group (with a
  * close button inside) that runs its callback when pushed. Flex calls go
  * through [[RawLayout]].
  */
object CompositeWidgets extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/composite_widgets.rs")

  final class MyButton(w: Int, h: Int) extends WidgetWrapper[Group]:
    val widget: Group = Group(0, 0, w, h)
    widget.box = BoxType.RFlatBox
    widget.color = Color.fromHex(0x01579b)
    widget.align = Align.Center
    val btn = Button(widget.x + 420, widget.y + 35, 30, 25, "@1+")
    btn.box = BoxType.OFlatBox
    btn.color = Color.fromHex(0xf49da9)
    btn.setCallback(b => b.parent.foreach(_.hide()))
    widget.end()
    widget.handle { (g, ev) =>
      ev match
        case Event.Push => g.doCallback(); true
        case _          => false
    }
    export widget.{label, label_=, visible}

  private var buttons: Seq[MyButton] = Nil
  private var clicked: List[String]  = Nil

  def run(): Unit =
    App.visibleFocus = false
    val win = Window().withSize(500, 400)
    win.makeResizable(true)
    win.color = Color.Black
    val col = RawLayout.column(RawLayout.flexFill())
    RawLayout.margin(col, 20)
    RawLayout.pad(col, 10)

    buttons = for i <- 0 until 3 yield
      val label = s"Button ${i + 1}"
      val but   = MyButton(500, 100)
      but.label = label
      but.widget.setCallback { _ => println(label); clicked ::= label }
      but

    col.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    // the flex column laid them out: 20 margin, 10 pad, equal heights
    val ys = buttons.map(_.widget.y)
    assert(ys.head == 20 && buttons.forall(_.widget.w == 460), s"layout: y ${ys}, w ${buttons.map(_.widget.w)}")
    // pushing the group runs its callback
    assert(buttons(1).widget.handleEvent(Event.Push), "push not taken")
    assert(clicked == List("Button 2"), s"clicked $clicked")
    // the inner close button hides its group
    buttons(2).btn.doCallback()
    assert(!buttons(2).visible, "close button didn't hide its group")
