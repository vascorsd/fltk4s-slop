// Ported from fltk-rs `fltk/examples/defaults.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/defaults.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/defaults.rs: global theming (colors, font, box types,
  * border radius) set through App before any widget is created.
  */
object Defaults extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/defaults.rs")

  private var out: Frame    = null
  private var btn1: Button  = null
  private var timesFace     = ""

  def run(): Unit =
    timesFace = App.getFont(Font.Times)
    App.background(55, 55, 55)
    App.background2(0, 0, 0)
    App.foreground(255, 255, 255)
    App.setFontSize(16)
    App.setFrameType2(BoxType.UpBox, BoxType.RFlatBox)
    App.setFrameType2(BoxType.DownBox, BoxType.RFlatBox)
    App.setFrameBorderRadiusMax(15)
    App.setFont(Font.Times)
    App.setVisibleFocus(false)

    val win = Window().withSize(400, 300)
    val flex = Flex.defaultFill().column()
    flex.setMargins(100, 60, 100, 60)
    flex.setPad(10)
    btn1 = Button().withLabel("Increment")
    btn1.color = Color.Red.darker
    btn1.selectionColor = Color.Red.darker.darker
    out = Frame().withLabel("0")
    out.color = Color.Green.darker
    val btn2 = Button().withLabel("Decrement")
    btn2.color = Color.Red.darker
    btn2.selectionColor = Color.Red.darker.darker
    flex.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(App.fontSize == 16, s"font size ${App.fontSize}")
    assert(App.frameBorderRadiusMax == 15, s"radius ${App.frameBorderRadiusMax}")
    assert(btn1.labelSize == 16, s"new widgets use the default size, got ${btn1.labelSize}")
    // set_font(Times) puts Times' face into slot 0 (the default label font).
    assert(App.getFont(Font.Helvetica) == timesFace, s"slot 0 is '${App.getFont(Font.Helvetica)}'")
