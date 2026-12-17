// Ported from FLTK `test/doublebuffer.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/doublebuffer.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Doublebuffer.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import fs2.concurrent.SignallingRef

import fltk.effect.*
import fltk.Draw
import harness.{Check, Logic}

/** FLTK test/doublebuffer.cxx: the same slow drawing (a star of n points,
  * every point joined to every other) in a single-buffered and a
  * double-buffered window, each with a slider for n; the single-buffered one
  * flickers while redrawing. Each window draws the current value of its
  * `SignallingRef`, which its slider's stream sets.
  */
object Doublebuffer extends harness.FpExample:
  def name    = "fltktest/doublebuffer"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Doublebuffer.scala")

  // this purposely draws each line 10 times to be slow:
  def star(w: Int, h: Int, n: Int): Unit =
    Draw.pushMatrix()
    Draw.translate(w / 2, h / 2)
    Draw.scale(w / 2, h / 2)
    for i <- 0 until n; j <- i + 1 until n do /* for (int k=0; k<10; k++) */
      Draw.beginLine()
      Draw.vertex(math.cos(2 * math.Pi * i / n + .1), math.sin(2 * math.Pi * i / n + .1))
      Draw.vertex(math.cos(2 * math.Pi * j / n + .1), math.sin(2 * math.Pi * j / n + .1))
      Draw.endLine()
    Draw.popMatrix()

  def badDraw(w: Int, h: Int, sides: Int): Unit =
    Draw.setDrawColor(Color.Black); Draw.rectf(0, 0, w, h)
    Draw.setDrawColor(Color.White); star(w, h, sides)

  /** The number of sides each window draws. Read by the draw hooks (on the
    * GUI thread, where waiting isn't allowed), so it is a plain read of the
    * ref's last value, `now`.
    */
  final class Sides(val ref: SignallingRef[IO, Int]):
    @volatile var now = 20
    def set(n: Int): IO[Unit] = IO { now = n } >> ref.set(n)

  final case class Ui(
      w01: Window, w02: Window,
      w1: Widget[fltk.SingleWindow], w2: Widget[fltk.DoubleWindow],
      slider0: Widget[fltk.HorSlider], slider1: Widget[fltk.HorSlider],
      sides: Seq[Sides],
      logic: IO[Nothing]
  )

  /** single_blink_window / double_blink_window: draw() is bad_draw() plus the slider. */
  private def blink[W <: fltk.WindowExt & fltk.GroupExt](w: W, sides: Sides): W =
    w.draw(w => { badDraw(w.w, w.h, sides.now); w.child(0).foreach(w.drawChild) }, superDraw = false)
    w.resizable(w)
    w.box = BoxType.FlatBox; w.color = Color.Black
    w

  private def slider(): fltk.HorSlider =
    val s = fltk.HorSlider(20, 370, 360, 25)
    s.setRange(2, 30)
    s.setStep(1)
    s.value = 20
    s

  private def outer(title: String) = { val w = fltk.Window(420, 420, title); w.box = BoxType.FlatBox; w }

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      s0      <- Resource.eval(SignallingRef[IO].of(20)).map(Sides(_))
      s1      <- Resource.eval(SignallingRef[IO].of(20)).map(Sides(_))
      w01     <- gui.window(outer("Fl_Single_Window"))
      w1      <- w01.child(blink(fltk.SingleWindow(10, 10, 400, 400, "Fl_Single_Window"), s0)) // w1.position(100,200)
      slider0 <- w1.child(slider())
      w02     <- gui.window(outer("Fl_Double_Window"))
      w2      <- w02.child(blink(fltk.DoubleWindow(10, 10, 400, 400, "Fl_Double_Window"), s1)) // w2.position(600,200)
      slider1 <- w2.child(slider())
      _       <- Resource.eval(w01.show >> w1.show >> w02.show >> w2.show)
      v0      <- slider0.subscribeCallbacks(_.value.toInt)
      v1      <- slider1.subscribeCallbacks(_.value.toInt)
      logic   <- Logic(
                   v0.foreach(n => s0.set(n) >> w1.redraw)
                     .merge(v1.foreach(n => s1.set(n) >> w2.redraw))
                     .compile.drain
                 )
    yield Ui(w01, w02, w1, w2, slider0, slider1, Seq(s0, s1), logic)

  def awaitDone(ui: Ui): IO[Unit] =
    IO.race(IO.race(ui.w01.closeRequested, ui.w02.closeRequested), ui.logic).void

  /** Light pixels (lines) above the slider, the window drawn offscreen. */
  private def whitePixels(w: Widget[fltk.Widget]): IO[Int] = w.exec { w =>
    val (px, iw, _) = Support.rgb(w)
    (0 until iw * 360).count(i => (0 until 3).forall(c => (px(3 * i + c) & 0xff) > 128))
  }

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val Seq(s0, s1) = sides: @unchecked
    for
      many <- whitePixels(w2)
      _    <- Check(many > 1000, s"only $many light pixels in the 20-point star")
      _    <- slider1.exec { s => s.value = 3; s.doCallback() }
      _    <- s1.ref.waitUntil(_ == 3)
      n0   <- s0.ref.get
      _    <- Check(n0 == 20)
      few  <- whitePixels(w2)
      _    <- Check(few > 0 && few < many / 3, s"3-point star: $few light pixels, 20-point: $many")
      // the single-buffered window draws the same picture
      _    <- slider0.exec { s => s.value = 3; s.doCallback() }
      _    <- s0.ref.waitUntil(_ == 3)
      one  <- whitePixels(w1)
      _    <- Check(math.abs(one - few) <= few / 10, s"single $one vs double $few")
    yield ()
