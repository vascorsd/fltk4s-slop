// Ported from fltk-rs `fltk/examples/custom_dial.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/custom_dial.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/custom_dial.rs: a custom widget made of a Group with a
  * draw hook, wrapped in a class with its own state (`widget_extends!`).
  */
object CustomDial extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/custom_dial.rs")

  final class MyDial(x: Int, y: Int, w: Int, h: Int, label: String) extends WidgetWrapper[Group]:
    private var value0 = 0
    val widget: Group  = Group(x, y, w, h).withLabel(label).withAlign(Align.Top)
    private val valueFrame = Frame(widget.x, widget.y + 80, widget.w, 40, "0")
    valueFrame.labelSize = 26
    widget.end()
    widget.draw { w =>
      Draw.setDrawRgbColor(230, 230, 230)
      Draw.pie(w.x, w.y, w.w, w.h, 0, 180)
      Draw.setDrawHexColor(0xb0bf1a)
      Draw.pie(w.x, w.y, w.w, w.h, (100 - value0) * 1.8, 180)
      Draw.setDrawColor(Color.White)
      Draw.pie(w.x - 50 + w.w / 2, w.y - 50 + w.h / 2, 100, 100, 0, 360)
      w.drawChildren()
    }
    export widget.{labelSize, labelSize_=, labelColor, labelColor_=, redraw}

    def value: Int = value0
    def setValue(v: Int): Unit =
      value0 = v
      valueFrame.label = v.toString
      widget.redraw()
    def valueText: String = valueFrame.label

  private var dial: MyDial = null
  private var win: Window  = null

  def run(): Unit =
    App.setBackground(255, 255, 255)
    win = Window().withSize(400, 300)
    dial = MyDial(100, 100, 200, 200, "CPU Load %")
    dial.labelSize = 22
    dial.labelColor = Color.fromHex(0x797979)
    win.end()
    win.show()

    // get the cpu load value from somewhere, then call dial.setValue() in a callback or event loop
    dial.setValue(10)
    App.run()

  /** 10x10 pixels 75 px above the dial's centre: in the light gray half-disc,
    * and in the green arc only for values above about 52. None where the
    * screen can't be read back (e.g. Wayland).
    */
  private def topOfDial(): Option[Seq[Int]] =
    win.redraw(); App.flush()
    Draw.captureWindowPart(win, 195, 120, 10, 10).map { img =>
      val px = try img.toRgbData finally img.close()
      px.grouped(3).map(p => (p(0) & 0xff) << 16 | (p(1) & 0xff) << 8 | (p(2) & 0xff)).toSeq
    }

  override def selfTest(): Unit =
    // the draw hook ran with value 10: no arc at the top yet
    topOfDial().foreach(px => assert(px.forall(_ == 0xe6e6e6), s"value 10: ${px.distinct.map(_.toHexString)}"))
    dial.setValue(70)
    assert(dial.value == 70 && dial.valueText == "70", s"value ${dial.value} / '${dial.valueText}'")
    // the wrapped Group, where a widget is expected (Rust's Deref)
    val g: Group = dial.widget
    assert(g.childCount == 1 && g.labelSize == 22, s"group: ${g.childCount} children, label size ${g.labelSize}")
    // redrawn with value 70: the arc covers the top
    topOfDial().foreach(px => assert(px.forall(_ == 0xb0bf1a), s"value 70: ${px.distinct.map(_.toHexString)}"))
