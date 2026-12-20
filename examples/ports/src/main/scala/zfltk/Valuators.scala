// Ported from zfltk `examples/valuators.zig`
//   https://github.com/MoAlyousef/zfltk/blob/e73965b6ea4bfc41b8f216d3653358569eef4a52/examples/valuators.zig
//   Copyright (c) 2021 Mohammed Alyousef. MIT: examples/ports/licenses/zfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package zfltk

import fltk.*

/** zfltk examples/valuators.zig (MIT, Mohammed Alyousef): four valuators
  * stacked in a Pack with 40px spacing.
  */
object Valuators:
  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win  = Window(400, 300, "Valuators")
    val pack = Pack(0, 0, 400, 300)
    pack.spacing = 40
    HorNiceSlider(0, 0, 0, 40, "Slider")
    Scrollbar(0, 0, 0, 40, "Scrollbar").withType(ScrollbarType.HorizontalNice.code)
    Counter(0, 0, win.w, 40, "Counter")
    Adjuster(0, 0, 0, 40, "Adjuster")
    pack.end()
    win.end()
    win.show()
    App.run()
