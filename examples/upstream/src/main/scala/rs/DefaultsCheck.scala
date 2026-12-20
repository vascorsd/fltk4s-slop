package rs

import fltk.*
import harness.Find

/** Checks [[Defaults]] from outside: the global font size and border radius
  * are set, new widgets use them, and the default font slot holds Times.
  */
object DefaultsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/defaults.rs")
  def run(): Unit = _root_.rs.Defaults.main(Array.empty)

  override def selfTest(): Unit =
    val btn1 = Find.labelled[Button]("Increment")
    assert(App.fontSize == 16, s"font size ${App.fontSize}")
    assert(App.frameBorderRadiusMax == 15, s"radius ${App.frameBorderRadiusMax}")
    assert(btn1.labelSize == 16, s"new widgets use the default size, got ${btn1.labelSize}")
    // setFont(Times) puts Times' face into slot 0 (the default label font)
    // and leaves Times' own slot alone.
    assert(App.getFont(Font.Helvetica) == App.getFont(Font.Times), s"slot 0 is '${App.getFont(Font.Helvetica)}'")
