// Ported from fltk-rs `fltk/examples/temp_converter.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/temp_converter.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/temp_converter.rs: Celsius/Fahrenheit inputs that update
  * each other on every change.
  */
object TempConverter extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/temp_converter.rs")

  def cToF(v: Double): Double = v * 9.0 / 5.0 + 32.0
  def fToC(v: Double): Double = (v - 32.0) * 5.0 / 9.0

  private var inp1: FloatInput = null
  private var inp2: FloatInput = null

  def run(): Unit =
    App.setScheme(Scheme.Gleam)
    val win = Window().withSize(150, 200)
    val col = Flex().column().withSize(130, 180).centerOf(win)
    col.setPad(5)
    Frame().withSize(0, 40).withLabel("Celcius").withAlign(Align.Inside | Align.Bottom)
    inp1 = FloatInput().withSize(0, 40)
    Frame().withSize(0, 40).withLabel("Farenheit").withAlign(Align.Inside | Align.Bottom)
    inp2 = FloatInput().withSize(0, 40)
    col.end()
    win.end()
    win.show()

    inp1.value = 0.0.toString
    inp2.value = 32.0.toString
    inp1.when = CallbackTrigger.Changed
    inp2.when = CallbackTrigger.Changed

    def parse(s: String) = if s.isEmpty then 0.0 else s.toDoubleOption.getOrElse(0.0)
    inp1.setCallback(i => inp2.value = f"${cToF(parse(i.value))}%.4f")
    inp2.setCallback(i => inp1.value = f"${fToC(parse(i.value))}%.4f")
    App.run()

  override def selfTest(): Unit =
    inp1.value = "100"
    inp1.doCallback()
    assert(inp2.value == "212.0000", s"F = '${inp2.value}'")
    inp2.value = "-40"
    inp2.doCallback()
    assert(inp1.value == "-40.0000", s"C = '${inp1.value}'")
    inp1.value = ""
    inp1.doCallback()
    assert(inp2.value == "32.0000", s"F = '${inp2.value}'")
