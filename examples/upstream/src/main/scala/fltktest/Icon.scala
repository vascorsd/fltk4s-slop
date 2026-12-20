// Ported from FLTK `test/icon.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/icon.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/icon.cxx: a menu that sets the window's icon (title bar, Dock,
  * task switcher) to a plain red, green or blue 32x32 RGB image, or none.
  */
object Icon extends harness.Example:
  def source = harness.Source.fltk("test/icon.cxx")

  private var win: DoubleWindow = null
  private var choice: Choice    = null
  /** Color of the last icon image passed to `setIcon` (None: the icon was
    * removed), read back from the image itself. The window's icon isn't read
    * back: fltk-core has no icon getter, so the checks below cover the menu
    * and the images it makes, not what the window shows.
    */
  private var lastIcon: Option[(Int, Int, Int)] = None
  private var calls = 0

  def choiceCb(c: Color): Unit =
    calls += 1
    if c != Color.ForeGround then // 0: "None"
      // choice was "Red", "Green"..
      val buffer = new Array[Byte](32 * 32 * 3)
      Using.resource(RgbImage(buffer, 32, 32, ColorDepth.Rgb8)) { rgbicon =>
        rgbicon.colorAverage(c, 0.0f)
        val px = rgbicon.toRgbData
        lastIcon = Some((px(0) & 0xff, px(1) & 0xff, px(2) & 0xff))
        win.setIcon(Some(rgbicon)) // once assigned, 'rgbicon' can go out of scope
      }
    else
      // choice was "None"..
      win.setIcon(None) // reset window icon
      lastIcon = None

  val choices: Seq[(String, Color)] =
    Seq("None" -> Color.ForeGround, "Red" -> Color.Red, "Green" -> Color.Green, "Blue" -> Color.Blue)

  def run(): Unit =
    win = DoubleWindow(400, 300, "FLTK Window Icon Test")
    choice = Choice(120, 100, 200, 25, "Window icon:")
    for (label, c) <- choices do choice.add(label)(_ => choiceCb(c))
    choice.setCallback(_ => choiceCb(Color.ForeGround)) // its own user data is 0
    choice.when = CallbackTrigger.Release | CallbackTrigger.NotChanged
    choice.tooltip = "Sets the application icon for window manager. " +
      "Affects e.g. titlebar, toolbar, Dock, Alt-Tab.."
    win.end()
    win.show()
    choice.doCallback() // make default take effect
    App.run()

  private def pick(i: Int): Unit =
    choice.value = i
    choice.at(i).foreach(_.doCallback(choice))

  override def selfTest(): Unit =
    // each pick runs the callback and builds an icon of the right color
    assert(calls == 1 && lastIcon.isEmpty, "the initial do_callback() didn't clear the icon")
    pick(1)
    assert(lastIcon.contains(Color.Red.toRgb), s"red icon is $lastIcon")
    pick(3)
    assert(lastIcon.contains(Color.Blue.toRgb), s"blue icon is $lastIcon")
    pick(0)
    assert(lastIcon.isEmpty && calls == 4)
