// Ported from fltk-rs `fltk-sys/examples/sys_simple.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk-sys/examples/sys_simple.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/SysSimple.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import scala.scalanative.unsafe.*

import fltk.sys.*
import fltk.effect.{Gui, Widget}
import harness.{Check, Logic}

/** fltk-sys examples/sys_simple.rs: the raw layer, like Rust's fltk-sys. The
  * widgets are made with raw cfltk calls on the GUI thread; the button's
  * clicks, a stream, set the frame's label with a raw call.
  *
  * Deviation: no `Fl_init_all`/`Fl_register_images`/`Fl_lock` (the Gui has
  * initialised FLTK already).
  */
object SysSimple extends harness.FpExample:
  def name    = "rs/sys_simple"
  def mirrors = Some("examples/upstream/src/main/scala/rs/SysSimple.scala")

  final case class Ui(win: Widget[fltk.Widget], frm: Ptr[Fl_Box], but: Ptr[Fl_Button], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      raw    <- Resource.make(gui.exec {
                  // No Fl_init_all, Fl_register_images or Fl_lock as in upstream: the
                  // Gui's App.init did all three, and a second Fl_lock on the GUI thread
                  // would stay held while Fl::wait sleeps, locking out every worker.
                  fltk.Group.unparented {
                    val win = window.Fl_Window_new(100, 100, 400, 300, c"Window")
                    val frm = frame.Fl_Box_new(0, 0, 400, 200, null)
                    val but = button.Fl_Button_new(160, 220, 80, 40, c"Click")
                    window.Fl_Window_end(win)
                    window.Fl_Window_show(win)
                    (win, frm, but)
                  }
                }) { (win, _, _) => gui.exec(fl.Fl_delete_widget(win.asInstanceOf[Ptr[Fl_Widget]])) }
      (win, frm, but) = raw
      // effect handles for the raw widgets, to get their callbacks as streams
      handles <- Resource.eval(gui.exec {
                   def wrap(p: Ptr[?]) = gui.wrap(fltk.Widget.fromRaw(p.asInstanceOf[Ptr[Fl_Widget]]).get)
                   (wrap(win), wrap(but))
                 })
      (w, b) = handles
      clicks <- b.subscribeCallbacks(_ => ())
      failed <- Logic(clicks.foreach(_ => gui.exec(frame.Fl_Box_set_label(frm, c"Hello World"))).compile.drain)
    yield Ui(w, frm, but, failed)

  def awaitDone(ui: Ui): IO[Unit] =
    IO.race(ui.win.callbacks(_ => ()).head.compile.drain, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    gui.exec(button.Fl_Button_do_callback(ui.but)) >>
      Check.eventually(gui.exec(fromCString(frame.Fl_Box_label(ui.frm))).flatMap(l => Check(l == "Hello World", s"label is '$l'")))
