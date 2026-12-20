// Ported from go-fltk `examples/7GUIs/counter/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/7GUIs/counter/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/ports/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package sevenguis

import fltk.*

/** 7GUIs task 1, Counter (go-fltk examples/7GUIs/counter, MIT): a field
  * showing a number and a button that counts up.
  */
object Counter:
  val Height = 25; val Padding = 5; val Width = 70

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win = Window(Width * 2 + Padding * 2, Height + Padding * 2, "Counter")
    // go-fltk's Flex starts as FLTK's (column, gap 0); ours as Rust's, so set both.
    val row = Flex(Padding, Padding, Width * 2, Height).row()
    row.setPad(Padding)
    val text = Output(0, 0, 0, 0)
    text.value = "0"
    val btn = Button(0, 0, 0, 0)
    btn.label = "Count"
    var value = 0
    btn.setCallback { _ => value += 1; text.value = value.toString }
    row.end()
    win.end()
    win.show()
    App.run()
