// Ported from fltk-rs `fltk/examples/counter3.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter3.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/counter3.rs: a Flutter-like counter, with a draw hook
  * adding a shadow under the app bar. Flex calls go through [[RawLayout]].
  */
object Counter3 extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter3.rs")

  val Blue    = Color.fromHex(0x42a5f5)
  val SelBlue = Color.fromHex(0x3f51b5)
  val Gray    = Color.fromHex(0x757575)
  val Width   = 600
  val Height  = 400

  private var count: Frame = null
  private var but: Button  = null
  private var barDraws     = 0

  def run(): Unit =
    val win = Window().withSize(Width, Height).withLabel("Flutter-like!")
    val col = RawLayout.column(RawLayout.flexFill())
    val bar = Frame().withLabel("  FLTK App!").withAlign(Align.Left | Align.Inside)
    RawLayout.fixed(col, bar, 60)
    val text = Frame().withLabel("You have pushed the button this many times:").withAlign(Align.Bottom | Align.Inside)
    count = Frame().withLabel("0").withAlign(Align.Top | Align.Inside)
    val row = RawLayout.flex()
    RawLayout.fixed(col, row, 60)
    Frame()
    but = Button().withLabel("@+6plus")
    RawLayout.fixed(row, but, 60)
    val spacing = Frame()
    RawLayout.fixed(row, spacing, 20)
    row.end()
    val spacing2 = Frame()
    RawLayout.fixed(col, spacing2, 20)
    col.end()
    win.end()
    win.makeResizable(true)
    win.show()

    // Theming
    App.setBackground(255, 255, 255)
    App.visibleFocus = false

    bar.box = BoxType.FlatBox
    bar.labelSize = 22
    bar.labelColor = Color.White
    bar.color = Blue
    bar.draw { b =>
      barDraws += 1
      Draw.setDrawRgbColor(211, 211, 211)
      Draw.rectf(0, b.h, b.w, 3)
    }

    text.labelSize = 18
    text.labelFont = Font.Times

    count.labelSize = 36
    count.labelColor = Gray

    but.color = Blue
    but.selectionColor = SelBlue
    but.labelColor = Color.White
    but.box = BoxType.OFlatBox
    // End theming

    but.setCallback(_ => count.label = (count.label.toInt + 1).toString)
    App.run()

  override def selfTest(): Unit =
    but.doCallback(); but.doCallback()
    assert(count.label == "2", s"count is '${count.label}'")
    assert(but.w == 60 && but.h == 60, s"button is ${but.w}x${but.h}")

  override def finalCheck(): Unit = assert(barDraws > 0, "bar draw hook never ran")
