// Ported from FLTK `test/fast_slow.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fast_slow.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/fast_slow.fl: a slider whose callback runs on drag and on
  * release. It sets a "fast" slider on every call and a "slow" one only once
  * the mouse button is up (`Fl::pushed()` is null).
  */
object FastSlow:
  /** FLTK's `set_output()`: the widget takes no events. cfltk has no
    * function for it (FINDINGS §9), so a handle hook, run before the
    * slider's own handling, takes the mouse and keyboard events and does
    * nothing with them; and Tab skips it.
    */
  def outputOnly(s: Slider): Unit =
    s.visibleFocus = false
    s.superHandleFirst(false)
    s.handle { (_, e) =>
      e == Event.Push || e == Event.Drag || e == Event.Released || e == Event.MouseWheel ||
      e == Event.KeyDown || e == Event.KeyUp || e == Event.Shortcut
    }

  def main(args: Array[String]): Unit =
    val window = DoubleWindow(318, 443, "")
    val control = Slider(90, 200, 30, 200, "move\nthis")
    control.when = CallbackTrigger.Changed | CallbackTrigger.Release | CallbackTrigger.NotChanged
    val fast = Slider(140, 200, 30, 200, "fast\nredraw")
    outputOnly(fast)
    val slow = Slider(190, 200, 30, 200, "slow\nredraw")
    outputOnly(slow)
    control.setCallback { o =>
      fast.value = o.value
      if App.pushed.isEmpty then slow.value = o.value
    }
    val text = Frame(10, 10, 300, 180,
      "The left slider has changed( FL_WHEN_CHANGED | FL_WHEN_RELEASE | FL_WHEN_NOT_CHANGED) so it produces a callback on both drag and release mouse events.\n" +
      "The middle slider (representing a widget with low overhead) is changed on every mouse movement.\n" +
      "The right slider (representing a widget with high overhead) is only updated when the mouse is released, by checking if Fl::pushed() is zero.")
    text.box = BoxType.DownBox
    text.color = Color(53)
    text.selectionColor = Color(47)
    text.labelFont = Font.Courier // labelfont 4
    text.labelSize = 12
    text.align = Align.Wrap | Align.Inside | Align.Left // align 148
    window.resizable(window)
    window.end()
    window.show()
    App.run()
