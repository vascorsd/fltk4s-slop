// Ported from FLTK `examples/callbacks.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/callbacks.cxx
//   Copyright 2023 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/callbacks.cxx: callbacks with their own parameters. The
  * C++ needs `fl_callback_macros.H` (FL_FUNCTION_CALLBACK_n,
  * FL_METHOD_CALLBACK_n, FL_INLINE_CALLBACK_n) to pass more than one
  * `void*`; in Scala a callback is a closure, which captures the values it
  * needs. Each button shows a message with its parameters.
  */
object Callbacks:
  var window: Window = null

  def hello0ArgsCb(): Unit = Dialog.message("Hello with 0 arguments")
  def hello2ArgsCb(text: String, number: Int): Unit =
    Dialog.message(s"Hello with 2 arguments,\n\"$text\" and '$number'")
  def hello4ArgsCb(a1: Int, a2: Int, a3: Int, a4: Int): Unit =
    Dialog.message(s"Hello with 4 arguments:\n$a1 $a2 $a3 $a4")

  /** The C++ `MyButton : Fl_Button`, with an id and a method callback. */
  final class MyButton(x: Int, y: Int, w: Int, h: Int, label: String, id: Int):
    val button = Button(x, y, w, h, label)
    def hello(a: Int, b: Int, c: Int): Unit =
      Dialog.message(s"MyButton has the id $id\nand was called with the custom parameters\n$a, $b, and $c.")

  /** Each call captures its own parameters, as the macros duplicate them. */
  def makeButton(set: Int): Unit =
    val yLut     = Array(60, 90)
    val labelLut = Array("id 2 (5, 6, 7)", "id 3 (6, 7, 8)")
    val btn      = MyButton(200, yLut(set), 180, 25, labelLut(set), set + 2)
    btn.button.setCallback(_ => btn.hello(set + 5, set + 6, set + 7))

  def main(args: Array[String]): Unit =
    window = Window(580, 120, "")

    // Function callbacks with custom parameters.
    Frame(10, 5, 180, 25, "Function Callbacks:")
    Button(10, 30, 180, 25, "0 args").setCallback(_ => hello0ArgsCb())
    Button(10, 60, 180, 25, "2 args").setCallback(_ => hello2ArgsCb("FLTK", 2))
    Button(10, 90, 180, 25, "4 args").setCallback(_ => hello4ArgsCb(1, 2, 3, 4))

    // Method callbacks with custom parameters.
    Frame(200, 5, 180, 25, "Method Callbacks:")
    val methCbBtn0 = MyButton(200, 30, 180, 25, "id 1 (1, 2, 3)", 1)
    methCbBtn0.button.setCallback(_ => methCbBtn0.hello(1, 2, 3))
    makeButton(0)
    makeButton(1)

    // Inline callbacks.
    Frame(390, 5, 180, 25, "Inline Callbacks:")
    Button(390, 30, 180, 25, "0 args").setCallback(_ => Dialog.message("Inline callback with 0 args."))
    locally {
      val (text, number) = ("FLTK", 2)
      Button(390, 60, 180, 25, "2 args").setCallback(_ => Dialog.message(s"We received the message $text with $number!"))
    }
    locally {
      // Captured now, when the callback is made (before the window is shown).
      val (x, y, w, h) = (window.x, window.y, window.w, window.h)
      Button(390, 90, 180, 25, "4 args").setCallback { _ =>
        Dialog.message(s"The main window was at\nx:$x, y:$y, w:$w, h:$h\n" +
          s"when the callback was created\nand is now at x:${window.x}, y:${window.y}")
      }
    }

    window.end()
    window.show()
    App.run()
