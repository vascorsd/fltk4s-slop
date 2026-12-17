// Ported from FLTK `test/navigation.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/navigation.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Navigation.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import scala.scalanative.libc.stdlib

import fltk.effect.*
import harness.{Check, Logic}

/** FLTK test/navigation.cxx: up to 10000 randomly placed, non-overlapping
  * inputs, inserted in reading order, to try keyboard navigation (Tab,
  * arrows); a light button toggles `Fl::OPTION_ARROW_FOCUS`. The inputs are
  * placed by core code (it inserts by index into the window), the button's
  * values are a stream that sets the option.
  */
object Navigation extends harness.FpExample:
  def name    = "fltktest/navigation"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Navigation.scala")

  val WIDTH  = 600
  val HEIGHT = 300
  val GRID   = 25

  private val OPTION_ARROW_FOCUS = 0 // Fl::OPTION_ARROW_FOCUS (no Fl::option in core)
  private def option(o: Int): Boolean = fltk.sys.fl.Fl_option(o) != 0
  private def option(o: Int, on: Boolean): Unit = fltk.sys.fl.Fl_set_option(o, if on then 1 else 0)

  final case class Ui(window: Window, arrowfocusButt: Widget[fltk.LightButton], toggled: fs2.concurrent.SignallingRef[IO, Int], logic: IO[Nothing])

  /** The random inputs, inserted in reading order. GUI thread. */
  private def addInputs(window: fltk.Window): Unit =
    for _ <- 0 until 10000 do
      // make up a random size of widget:
      var x = stdlib.rand() % (WIDTH / GRID + 1) * GRID
      var y = stdlib.rand() % (HEIGHT / GRID + 1) * GRID
      var w = stdlib.rand() % (WIDTH / GRID + 1) * GRID
      if w < x then { w = x - w; x -= w } else w = w - x
      var h = stdlib.rand() % (HEIGHT / GRID + 1) * GRID
      if h < y then { h = y - h; y -= h } else h = h - y
      if !(w < GRID || h < GRID || w < h) then
        // find where to insert it and see if it intersects something:
        var j = -1
        var n = 0
        var intersects = false
        while !intersects && n < window.childCount do
          val o = window.child(n).get
          if x < o.x + o.w && x + w > o.x && y < o.y + o.h && y + h > o.y then intersects = true
          else
            if j < 0 && (y < o.y || (y == o.y && x < o.x)) then j = n
            n += 1
        // skip if intersection:
        if !intersects then
          window.insert(fltk.Group.unparented(fltk.Input(x, y, w, h)), if j < 0 then window.childCount else j)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      // (argv[1] would seed rand(); without it, rand() starts from C's default seed)
      window <- gui.window(WIDTH, HEIGHT + 40, "navigation")
      // Include a toggle button to control arrow focus
      butt   <- window.child {
                  val b = fltk.LightButton(10, HEIGHT + 10, 130, 20, " Arrow Focus")
                  b.value = option(OPTION_ARROW_FOCUS) // use default
                  b.tooltip = "Control horizontal arrow key focus navigation behavior.\n" +
                    "e.g. Fl::OPTION_ARROW_FOCUS"
                  b
                }
      _      <- Resource.eval(window.exec(addInputs) >> window.show)
      values <- butt.subscribeCallbacks(_.value)
      toggled <- Resource.eval(fs2.concurrent.SignallingRef[IO].of(0))
      logic  <- Logic(values.foreach(on => gui.exec(option(OPTION_ARROW_FOCUS, on)) >> toggled.update(_ + 1)).compile.drain)
    yield Ui(window, butt, toggled, logic)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.logic).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def set(on: Boolean) = toggled.get.flatMap(n => arrowfocusButt.exec { b => b.value = on; b.doCallback() } >> toggled.waitUntil(_ > n))
    for
      bad <- window.exec { w =>
               val kids   = w.children
               val inputs = kids.collect { case i: fltk.Input => i }
               val overlaps = for a <- kids; b <- kids if (a ne b) && a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y yield s"overlap: $a $b"
               val order = kids.map(k => (k.y, k.x))
               List(
                 Option.when(!(inputs.size > 20 && kids.size == inputs.size + 1))(s"${inputs.size} inputs"),
                 // no two widgets overlap, and they are in reading order (top to bottom, left to right)
                 overlaps.headOption,
                 Option.when(order != order.sorted)("children aren't in reading order"),
                 Option.when(!inputs.forall(i => i.w >= GRID && i.h >= GRID && i.w >= i.h))("input sizes")
               ).flatten
             }
      _ <- Check(bad.isEmpty, bad.mkString("; "))
      // the light button toggles the option
      before <- gui.exec(option(OPTION_ARROW_FOCUS))
      _ <- set(!before)
      o <- gui.exec(option(OPTION_ARROW_FOCUS))
      _ <- Check(o == !before)
      _ <- set(before)
      o <- gui.exec(option(OPTION_ARROW_FOCUS))
      _ <- Check(o == before)
    yield ()
