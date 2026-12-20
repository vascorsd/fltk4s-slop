// Ported from fltk-rs `fltk/examples/screens_info.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/screens_info.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/screens_info.rs: prints what FLTK knows about the screens.
  * (Deviation: the report is also shown in a window, since the example runner
  * needs an event loop.)
  */
object ScreensInfo:
  def main(args: Array[String]): Unit =
    App.init()
    val sb = StringBuilder()
    def say(s: String) = { println(s); sb ++= s; sb += '\n' }
    val screens = Screen.all
    say(s"Number of detected screens = ${screens.length}\n")
    assert(screens.length == Screen.count)

    say("Is scaling supported:")
    say(s"- at all = ${Screen.scalingSupported}")
    // raw: Screen.scalingSupported only says "not 0", and FLTK's 2 means per screen
    say(s"- separately = ${fltk.sys.fl.Fl_screen_scaling_supported() == 2}")

    val (cx, cy) = (100, 100)
    val rect = (100, 100, 100, 100)
    say("\nScreen found:")
    say(s"- at ($cx, $cy) = ${screens(Screen.num(cx, cy))}")
    say(s"- inside $rect = ${screens(Screen.numInside(100, 100, 100, 100))}")

    say("\nWork area:")
    say(s"- at ($cx, $cy) = ${Screen.workAreaAt(cx, cy)}")
    say(s"- under the mouse = ${Screen.workAreaMouse}")

    say("\nXYWH:")
    say(s"- at ($cx, $cy) = ${Screen.xywhAt(cx, cy)}")
    say(s"- inside $rect = ${Screen.xywhInside(100, 100, 100, 100)}")
    say(s"- under the mouse = ${Screen.xywhMouse}")

    say("\nFor each screen:")
    for s <- screens do
      say(s"+ $s")
      say(s"  - work area = ${s.workArea}:")
      say(s"  - dpi = ${s.dpi}")
      say(s"  - scale = ${s.scale}")

    val win = Window().withSize(500, 400).withLabel("screens_info")
    val out = MultilineOutput(10, 10, 480, 380)
    out.value = sb.toString
    win.end()
    win.show()
    App.run()
