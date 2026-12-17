// Ported from go-fltk `examples/7GUIs/temperature/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/temperature/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package sevenguis

import fltk.*

/** 7GUIs task 2, Temperature Converter (go-fltk examples/7GUIs/temperature,
  * MIT). Invalid input leaves the other field alone; setting a value from
  * code doesn't fire the other callback, so there's no update loop.
  */
object Temperature extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/temperature/main.go")

  val Height = 25; val Padding = 5; val Width = 70

  private var cInput: FloatInput = null
  private var fInput: FloatInput = null
  private var conversions        = 0

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(Width * 4 + Padding * 2, Height + Padding * 2, "TempConv")
    val row = Flex(Padding, Padding, Width * 4, Height).row()
    row.setPad(Padding)

    cInput = FloatInput(0, 0, 0, 0)
    cInput.when = CallbackTrigger.Changed
    cInput.setCallback { _ =>
      cInput.value.toDoubleOption.foreach { c =>
        val f = c * (9.0 / 5.0) + 32.0
        conversions += 1
        println(f"conv $c%fC to $f%fF")
        fInput.value = f"$f%.2f"
      }
    }
    Frame(0, 0, 0, 0, "Celsius = ")

    fInput = FloatInput(0, 0, 0, 0)
    fInput.when = CallbackTrigger.Changed
    fInput.setCallback { _ =>
      fInput.value.toDoubleOption.foreach { f =>
        val c = (f - 32.0) * (5.0 / 9.0)
        conversions += 1
        println(f"conv $f%fF to $c%fC")
        cInput.value = f"$c%.2f"
      }
    }
    Frame(0, 0, 0, 0, "Fahrenheit")
    row.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    cInput.value = "100"; cInput.doCallback()
    assert(fInput.value == "212.00", fInput.value)
    fInput.value = "50"; fInput.doCallback()
    assert(cInput.value == "10.00", cInput.value)
    cInput.value = "abc"; cInput.doCallback()
    assert(fInput.value == "50", s"invalid input changed F: ${fInput.value}")
    assert(conversions == 2, s"$conversions conversions (a loop?)")
