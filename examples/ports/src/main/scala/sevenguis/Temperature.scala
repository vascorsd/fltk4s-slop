// Ported from go-fltk `examples/7GUIs/temperature/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/temperature/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package sevenguis

import fltk.*

/** 7GUIs task 2, Temperature Converter (go-fltk examples/7GUIs/temperature,
  * MIT). Typing in either field converts into the other; invalid input
  * leaves the other field alone. Setting a value from code doesn't run the
  * other field's callback, so the two never update each other in a loop.
  */
object Temperature:
  val Height = 25; val Padding = 5; val Width = 70

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(Width * 4 + Padding * 2, Height + Padding * 2, "TempConv")
    val row = Flex(Padding, Padding, Width * 4, Height).row()
    row.setPad(Padding)

    val cInput = FloatInput(0, 0, 0, 0)
    Frame(0, 0, 0, 0, "Celsius = ")
    val fInput = FloatInput(0, 0, 0, 0)
    Frame(0, 0, 0, 0, "Fahrenheit")

    cInput.when = CallbackTrigger.Changed
    cInput.setCallback { _ =>
      cInput.value.toDoubleOption.foreach { c =>
        val f = c * (9.0 / 5.0) + 32.0
        println(f"conv $c%fC to $f%fF")
        fInput.value = f"$f%.2f"
      }
    }
    fInput.when = CallbackTrigger.Changed
    fInput.setCallback { _ =>
      fInput.value.toDoubleOption.foreach { f =>
        val c = (f - 32.0) * (5.0 / 9.0)
        println(f"conv $f%fF to $c%fC")
        cInput.value = f"$c%.2f"
      }
    }
    row.end()
    win.end()
    win.show()
    App.run()
