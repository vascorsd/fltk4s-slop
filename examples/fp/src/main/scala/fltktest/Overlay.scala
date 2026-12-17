// Ported from FLTK `test/overlay.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/overlay.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Overlay.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import scala.scalanative.unsafe.*
import scala.util.control.NonFatal

import fltk.effect.*
import fltk.{App, Draw}
import fltk.sys.{custom_draw_callback, Fl_Overlay_Window, Fl_Widget}
import harness.{Check, Mvu}

/** FLTK test/overlay.cxx: an Fl_Overlay_Window drawing a red rectangle in
  * its overlay plane, and four buttons (shortcuts a to d) that make it
  * wider, narrower, taller or shorter. (The original's command-line option
  * to pick the overlay colour is left out.) Model: the rectangle's size;
  * the view asks for the overlay to be redrawn, and draw_overlay() draws the
  * last size the view gave it.
  */
object Overlay extends harness.FpExample:
  def name    = "fltktest/overlay"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Overlay.scala")

  /** (width, height) */
  type Model = (Int, Int)

  enum Msg:
    case Wider, Narrower, Taller, Shorter

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Wider    => (m._1 + 20, m._2)
    case Msg.Narrower => (m._1 - 20, m._2)
    case Msg.Taller   => (m._1, m._2 + 20)
    case Msg.Shorter  => (m._1, m._2 - 20)

  // State of the C draw_overlay() callback (a static function): GUI thread only.
  private var ovl: fltk.OverlayWindow = null
  private var size: Model             = (10, 10)
  /** What the last draw_overlay() drew, and how many times it ran. */
  private var drawn: (Int, Int, Int, Int) = null
  private var draws = 0

  def drawOverlay(): Unit =
    Draw.setDrawColor(Color.Red)
    drawn = ((ovl.w - size._1) / 2, (ovl.h - size._2) / 2, size._1, size._2)
    Draw.rect(drawn._1, drawn._2, drawn._3, drawn._4)
    draws += 1

  // fltk-core has no overlay hook: install cfltk's draw_overlay callback
  // directly. Exceptions must not cross into C.
  private val drawOverlayCb: custom_draw_callback = CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_Widget], _: Ptr[Byte]) =>
    try Overlay.drawOverlay()
    catch case NonFatal(e) => { App.errorCount += 1; App.onError(e) }
  }
  private def raw = ovl.raw.asInstanceOf[Ptr[Fl_Overlay_Window]]
  private def redrawOverlay(): Unit = fltk.sys.window.Fl_Overlay_Window_redraw_overlay(raw)

  final case class Ui(ovl: Widget[fltk.OverlayWindow], buttons: Seq[Button], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    val specs = List((50, 50, "wider\n(a)", 'a', Msg.Wider), (250, 50, "narrower\n(b)", 'b', Msg.Narrower),
                     (50, 250, "taller\n(c)", 'c', Msg.Taller), (250, 250, "shorter\n(d)", 'd', Msg.Shorter))
    for
      w <- gui.window(fltk.OverlayWindow(400, 400, ""))
      _ <- Resource.make(gui.exec {
             ovl = w.core; size = (10, 10); drawn = null; draws = 0
             fltk.sys.window.Fl_Overlay_Window_draw_overlay(raw, drawOverlayCb, null)
           })(_ => gui.exec { ovl = null })
      buttons <- specs.traverse { (x, y, label, key, _) =>
                   w.child { val b = fltk.Button(x, y, 100, 100, label); b.shortcut = fltk.Shortcut(key.toInt); b }
                 }
      _    <- Resource.eval(w.exec(_.makeResizable(true)) >> w.show)
      msgs <- buttons.zip(specs).traverse((b, s) => b.subscribeCallbacks(_ => s._5)).map(_.reduce(_ merge _))
      mvu  <- Mvu[Model, Msg]((10, 10), msgs)(update)((_, m) => gui.exec { size = m; redrawOverlay() })
    yield Ui(w, buttons, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.ovl.closeRequested, ui.mvu.failed).void

  /** Lets FLTK draw, until the overlay shows `want`. */
  private def overlayShows(gui: Gui, want: (Int, Int, Int, Int)): IO[Unit] =
    Check.eventually(gui.exec { App.flush(); (drawn, draws) }.flatMap((d, n) => Check(d == want, s"overlay shows $d after $n draws")))

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val Seq(wider, narrower, taller, shorter) = buttons: @unchecked
    def press(b: Button) = mvu.after(b.click)
    for
      _ <- overlayShows(gui, (195, 195, 10, 10))
      _ <- press(wider) >> press(wider)
      _ <- overlayShows(gui, (175, 195, 50, 10))
      _ <- press(taller) >> press(taller) >> press(shorter)
      _ <- press(narrower)
      _ <- overlayShows(gui, (185, 185, 30, 30))
      // the shortcuts are the keys in the labels
      s <- gui.exec(buttons.map(_.core.shortcut))
      _ <- Check(s == Seq('a', 'b', 'c', 'd').map(c => fltk.Shortcut(c.toInt)), "shortcuts")
    yield ()
