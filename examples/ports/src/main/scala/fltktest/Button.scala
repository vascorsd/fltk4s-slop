// Ported from FLTK `test/button.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/button.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/button.cxx: three buttons with keyboard shortcuts in their
  * labels (`&`): Beep beeps, "no op" does nothing, Exit quits.
  *
  * Deviation: Exit calls `App.quit()` where the original calls `exit(0)`, so
  * `App.run()` returns and the program ends normally.
  */
object Button:
  def beepcb(): Unit =
    Dialog.beep()
    Console.out.flush()

  def exitcb(): Unit = App.quit()

  def main(args: Array[String]): Unit =
    val window = Window(320, 65, "button")
    val b1 = fltk.Button(20, 20, 80, 25, "&Beep")
    b1.setCallback(_ => beepcb())
    val b2 = fltk.Button(120, 20, 80, 25, "&no op")
    val b3 = fltk.Button(220, 20, 80, 25, "E&xit")
    b3.setCallback(_ => exitcb())
    window.end()
    window.show()
    // (the disabled `#if 0` Fl::add_fd(0, stdin_cb) test is left out)
    App.run()
