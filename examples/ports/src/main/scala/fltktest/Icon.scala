// Ported from FLTK `test/icon.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/icon.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/icon.cxx: a menu that sets the window's icon (title bar, Dock,
  * task switcher) to a plain red, green or blue 32x32 RGB image, or none.
  */
object Icon:
  private var win: DoubleWindow = null

  def choiceCb(c: Color): Unit =
    if c != Color.ForeGround then // 0: "None"
      // choice was "Red", "Green"..
      val buffer = new Array[Byte](32 * 32 * 3)
      Using.resource(RgbImage(buffer, 32, 32, ColorDepth.Rgb8)) { rgbicon =>
        rgbicon.colorAverage(c, 0.0f)
        win.setIcon(Some(rgbicon)) // once assigned, 'rgbicon' can go out of scope
      }
    else
      // choice was "None"..
      win.setIcon(None) // reset window icon

  val choices: Seq[(String, Color)] =
    Seq("None" -> Color.ForeGround, "Red" -> Color.Red, "Green" -> Color.Green, "Blue" -> Color.Blue)

  def main(args: Array[String]): Unit =
    win = DoubleWindow(400, 300, "FLTK Window Icon Test")
    val choice = Choice(120, 100, 200, 25, "Window icon:")
    for (label, c) <- choices do choice.add(label)(_ => choiceCb(c))
    choice.setCallback(_ => choiceCb(Color.ForeGround)) // its own user data is 0
    choice.when = CallbackTrigger.Release | CallbackTrigger.NotChanged
    choice.tooltip = "Sets the application icon for window manager. " +
      "Affects e.g. titlebar, toolbar, Dock, Alt-Tab.."
    win.end()
    win.show()
    choice.doCallback() // make default take effect
    App.run()
