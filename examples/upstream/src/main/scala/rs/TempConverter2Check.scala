package rs

import fltk.*
import harness.Find

/** Checks [[TempConverter2]] from outside: a change in the Fahrenheit field
  * goes through the channel and converts into Celsius, and both fields have
  * their fixed 30 px height.
  */
object TempConverter2Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/temp_converter2.rs")
  def run(): Unit = _root_.rs.TempConverter2.main(Array.empty)

  private var inputs: List[FloatInput] = Nil

  override def selfTest(): Unit =
    inputs = Find.all[FloatInput]
    val List(_, inp2) = inputs: @unchecked
    inp2.value = "212"
    inp2.doCallback()

  override def finalCheck(): Unit =
    val List(inp1, inp2) = inputs: @unchecked
    assert(inp1.value == "100.0000", s"C = '${inp1.value}'")
    assert(inp1.h == 30 && inp2.h == 30, s"fixed heights ${inp1.h}, ${inp2.h}")
