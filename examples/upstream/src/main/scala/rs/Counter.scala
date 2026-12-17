// Ported from fltk-rs `fltk/examples/counter.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/counter.rs: a themed +/- counter in a column Flex. */
object Counter extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter.rs")

  private var butInc: Button = null
  private var butDec: Button = null
  private var frame: Frame   = null

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    App.background(0x62, 0x00, 0xee)
    App.setVisibleFocus(false)
    var count = 0

    val wind = Window().withSize(160, 200).withLabel("Counter")
    val flex = Flex.defaultFill().column()
    flex.setMargins(30, 40, 30, 40)
    flex.setPad(10)
    butInc = Button().withLabel("+")
    frame = Frame().withLabel(count.toString)
    butDec = Button().withLabel("-")
    flex.end()
    wind.end()
    wind.show()

    butInc.setCallback { _ => count += 1; frame.label = count.toString }
    butDec.setCallback { _ => count -= 1; frame.label = count.toString }

    // Theming
    wind.color = Color.White
    butInc.color = Color.fromHex(0x304ffe)
    butInc.selectionColor = Color.Green
    butInc.labelSize = 20
    butInc.box = BoxType.FlatBox
    butInc.labelColor = Color.White
    butDec.color = Color.fromHex(0x2962ff)
    butDec.selectionColor = Color.Red
    butDec.box = BoxType.FlatBox
    butDec.labelSize = 20
    butDec.labelColor = Color.White

    App.run()

  override def selfTest(): Unit =
    butInc.doCallback(); butInc.doCallback(); butDec.doCallback()
    assert(frame.label == "1", s"label '${frame.label}'")
    // The Flex laid the three children out in a column inside the margins.
    assert(butInc.x == 30 && butInc.w == 100, s"inc at x=${butInc.x} w=${butInc.w}")
    assert(frame.y >= butInc.y + butInc.h && butDec.y >= frame.y + frame.h, "not a column")
    assert(butDec.y + butDec.h == 160, s"dec bottom ${butDec.y + butDec.h}")
