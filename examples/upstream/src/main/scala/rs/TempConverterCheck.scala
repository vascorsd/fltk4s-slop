package rs

import fltk.*
import harness.Find

/** Checks [[TempConverter]] from outside: each field converts into the other
  * on a change, and an empty field counts as 0.
  */
object TempConverterCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/temp_converter.rs")
  def run(): Unit = _root_.rs.TempConverter.main(Array.empty)

  override def selfTest(): Unit =
    val List(inp1, inp2) = Find.all[FloatInput]: @unchecked
    inp1.value = "100"
    inp1.doCallback()
    assert(inp2.value == "212.0000", s"F = '${inp2.value}'")
    inp2.value = "-40"
    inp2.doCallback()
    assert(inp1.value == "-40.0000", s"C = '${inp1.value}'")
    inp1.value = ""
    inp1.doCallback()
    assert(inp2.value == "32.0000", s"F = '${inp2.value}'")
