package sevenguis

import fltk.*
import harness.Find

/** Checks [[Temperature]] from outside: typing converts both ways, and
  * invalid input leaves the other field alone.
  */
object TemperatureCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/temperature/main.go")
  def run(): Unit = _root_.sevenguis.Temperature.main(Array.empty)

  override def selfTest(): Unit =
    val List(cInput, fInput) = Find.all[FloatInput]: @unchecked
    cInput.value = "100"; cInput.doCallback()
    assert(fInput.value == "212.00", fInput.value)
    fInput.value = "50"; fInput.doCallback()
    // had setting cInput's value run its callback, fInput would now read 50.00
    assert(cInput.value == "10.00" && fInput.value == "50", s"${cInput.value} / ${fInput.value}")
    cInput.value = "abc"; cInput.doCallback()
    assert(fInput.value == "50", s"invalid input changed F: ${fInput.value}")
