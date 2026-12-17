// Ported from fltk-rs `fltk/examples/frames.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/frames.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/frames.rs: one frame per box type, labelled with its
  * name. Flex calls go through [[RawLayout]].
  */
object Frames extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/frames.rs")

  final class MyFrame(idx: Int) extends WidgetWrapper[Frame]:
    val widget: Frame = Frame()
    // normally a constant, e.g. `widget.box = BoxType.DownBox`
    widget.box = BoxType(idx)
    widget.color = Color.fromHex(0x7fffd4)
    widget.label = widget.box.name
    widget.labelSize = 12

  private var frames: Seq[MyFrame] = Nil

  def run(): Unit =
    val win = Window().withSize(1000, 800).withLabel("Frames")
    win.centerScreen()

    val col = RawLayout.column(RawLayout.flexFill())
    RawLayout.margin(col, 20)

    val ranges = Seq(0 until 8, 8 until 17, 17 until 26, 26 until 35, 35 until 44, 44 until 53)
    for r <- ranges do
      val row = RawLayout.flex()
      RawLayout.fixed(col, row, 75)
      frames ++= r.map(MyFrame(_))
      row.end()
      RawLayout.pad(row, 10)

    col.end()
    RawLayout.pad(col, 30)

    win.end()
    win.show()
    win.color = Color.White
    App.run()

  override def selfTest(): Unit =
    assert(frames.length == 53, s"${frames.length} frames")
    assert(frames(3).widget.label == "DownBox", s"frame 3 is '${frames(3).widget.label}'")
    assert(frames.forall(f => f.widget.w > 0 && f.widget.h == 75), "a frame wasn't laid out")
