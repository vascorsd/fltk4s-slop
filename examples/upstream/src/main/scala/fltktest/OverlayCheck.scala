package fltktest

import fltk.*
import harness.Find

/** Checks [[Overlay]] from outside, on the window's pixels: the overlay
  * shows a red rectangle centred in the window, the buttons resize it, the
  * old one is erased, and the shortcuts are the keys in the labels. On X11
  * what FLTK reads back of the window never has the overlay (FINDINGS 15.5):
  * there the check sees that it isn't there.
  */
object OverlayCheck extends harness.Example:
  def source = harness.Source.fltk("test/overlay.cxx")
  def run(): Unit = _root_.fltktest.Overlay.main(Array.empty)

  /** The bounds (x, y, w, h) of the red pixels in the window, read back from
    * the screen, which shows the overlay on top of the window's drawing.
    */
  private def redBounds(win: WindowExt): Option[(Int, Int, Int, Int)] =
    val img = Draw.captureWindow(win).getOrElse(throw AssertionError("can't read the window back"))
    val px  = try img.toRgbData finally img.close()
    val red = for
      y <- 0 until win.h; x <- 0 until win.w
      i = (y * win.w + x) * 3
      if (px(i) & 0xff) > 180 && (px(i + 1) & 0xff) < 100 && (px(i + 2) & 0xff) < 100
    yield (x, y)
    Option.when(red.nonEmpty) {
      val (xs, ys) = (red.map(_._1), red.map(_._2))
      (xs.min, ys.min, xs.max - xs.min + 1, ys.max - ys.min + 1)
    }

  /** Lets FLTK draw, until the overlay shows `want` (give or take a pixel
    * at each edge, for the scaling of a HiDPI screen).
    */
  private def overlayShows(win: WindowExt, want: (Int, Int, Int, Int)): (Boolean, Option[(Int, Int, Int, Int)]) =
    def close(b: Option[(Int, Int, Int, Int)]) = b.exists { (x, y, w, h) =>
      math.abs(x - want._1) <= 1 && math.abs(y - want._2) <= 1 &&
      math.abs(x + w - want._1 - want._3) <= 1 && math.abs(y + h - want._2 - want._4) <= 1
    }
    var b = redBounds(win)
    var n = 0
    while !close(b) && n < 50 do
      App.flush(); App.waitFor(0.02); n += 1
      b = redBounds(win)
    (close(b), b)

  override def selfTest(): Unit =
    val win = Find.window
    def check(want: (Int, Int, Int, Int), what: String): Unit =
      if scala.scalanative.meta.LinktimeInfo.isMac then
        val (ok, shown) = overlayShows(win, want)
        assert(ok, s"$what: overlay shows ${shown.getOrElse("nothing red")}, wanted $want")
      else
        App.flush()
        assert(redBounds(win).isEmpty, s"$what: X11 read the overlay back: ${redBounds(win)}")
    val wider    = Find.labelled[Button]("wider\n(a)")
    val narrower = Find.labelled[Button]("narrower\n(b)")
    val taller   = Find.labelled[Button]("taller\n(c)")
    val shorter  = Find.labelled[Button]("shorter\n(d)")
    check((195, 195, 10, 10), "start")
    wider.doCallback(); wider.doCallback()
    check((175, 195, 50, 10), "wider")
    taller.doCallback(); taller.doCallback(); shorter.doCallback()
    narrower.doCallback()
    check((185, 185, 30, 30), "taller, shorter, narrower")
    // the shortcuts are the keys in the labels
    assert(Seq(wider, narrower, taller, shorter).map(_.shortcut) == Seq('a', 'b', 'c', 'd').map(c => Shortcut(c.toInt)), "shortcuts")
