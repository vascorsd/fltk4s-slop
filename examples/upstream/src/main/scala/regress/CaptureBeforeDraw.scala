package regress

import fltk.*

/** On X11, FLTK reads a double window back from its back buffer, which it
  * makes when it first draws the window: reading a window shown but not yet
  * drawn dereferenced NULL (SIGSEGV in `fltktest/fonts`' check on Linux,
  * FINDINGS 15.3). `Draw.captureWindowPart` now waits until the window is
  * exposed and drawn. This shows a double window and reads it back at once.
  */
object CaptureBeforeDraw extends harness.Example:
  def source = harness.Source.regression(
    "Draw.captureWindow of a double window shown but not yet drawn doesn't crash, and reads its pixels",
    harness.Ref("FLTK read_win_rectangle (X11)", harness.Project.Fltk.url("src/drivers/X11/Fl_X11_Screen_Driver.cxx#L673-L677")),
  )

  def run(): Unit =
    val w = Window(200, 80, "capture before draw")
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    val win = DoubleWindow(120, 80, "not drawn yet")
    win.box = BoxType.FlatBox
    win.color = Color.Red
    win.end()
    win.show()
    try
      val img = Draw.captureWindow(win).getOrElse(throw AssertionError("can't read the window back"))
      try
        val px = img.toRgbData
        val k = ((img.h / 2) * img.w + img.w / 2) * 3
        val (r, g, b) = (px(k) & 0xff, px(k + 1) & 0xff, px(k + 2) & 0xff)
        assert(r > 180 && g < 80 && b < 80, s"the window's red: ($r, $g, $b)")
      finally img.close()
    finally win.hide()
