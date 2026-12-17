// Ported from fltk-rs `fltk/examples/counter3.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter3.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Counter3.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import java.util.concurrent.atomic.AtomicInteger

import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/counter3.rs: a Flutter-like counter, with a draw hook
  * adding a shadow under the app bar. The count is an Mvu model; the draw
  * hook is core code (it runs inside FLTK's drawing).
  */
object Counter3 extends harness.FpExample:
  def name    = "rs/counter3"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Counter3.scala")

  val Blue    = Color.fromHex(0x42a5f5)
  val SelBlue = Color.fromHex(0x3f51b5)
  val Gray    = Color.fromHex(0x757575)
  val Width   = 600
  val Height  = 400

  final case class Ui(win: Window, count: Frame, but: Button, barDraws: AtomicInteger, mvu: Mvu[Int])

  /** Rust's `Flex::default()`: a row with a 5 px pad (core's `Flex()`). */
  private def flex(): fltk.Flex = fltk.Flex()
  private def fixed(parent: Widget[fltk.Flex], child: Widget[fltk.Widget], size: Int): Resource[IO, Unit] =
    Resource.eval(parent.exec(_.fixed(child.core, size)))

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win      <- gui.window(fltk.Window().withSize(Width, Height).withLabel("Flutter-like!"))
      col      <- win.child(flex().column().withSize(Width, Height))
      bar      <- col.child(fltk.Frame().withLabel("  FLTK App!").withAlign(Align.Left | Align.Inside))
      _        <- fixed(col, bar, 60)
      text     <- col.child(fltk.Frame().withLabel("You have pushed the button this many times:").withAlign(Align.Bottom | Align.Inside))
      count    <- col.child(fltk.Frame().withLabel("0").withAlign(Align.Top | Align.Inside))
      row      <- col.child(flex())
      _        <- fixed(col, row, 60)
      _        <- row.child(fltk.Frame())
      but      <- row.child(fltk.Button().withLabel("@+6plus"))
      _        <- fixed(row, but, 60)
      spacing  <- row.child(fltk.Frame())
      _        <- fixed(row, spacing, 20)
      spacing2 <- col.child(fltk.Frame())
      _        <- fixed(col, spacing2, 20)
      _        <- Resource.eval(win.exec(_.makeResizable(true)))
      barDraws  = AtomicInteger(0)
      // Theming. Core does it after show() but before its loop runs, i.e.
      // before the first draw; here the loop already runs, so show after it.
      _        <- Resource.eval(gui.exec {
                    fltk.App.setBackground(255, 255, 255)
                    fltk.App.visibleFocus = false
                    val b = bar.core
                    b.box = BoxType.FlatBox
                    b.labelSize = 22
                    b.labelColor = Color.White
                    b.color = Blue
                    b.draw { b =>
                      barDraws.incrementAndGet()
                      fltk.Draw.setDrawRgbColor(211, 211, 211)
                      fltk.Draw.rectf(0, b.h, b.w, 3)
                    }
                    text.core.labelSize = 18
                    text.core.labelFont = Font.Times
                    count.core.labelSize = 36
                    count.core.labelColor = Gray
                    val u = but.core
                    u.color = Blue
                    u.selectionColor = SelBlue
                    u.labelColor = Color.White
                    u.box = BoxType.OFlatBox
                  })
      _        <- Resource.eval(win.show)
      // End theming
      clicks   <- but.subscribeCallbacks(_ => ())
      mvu      <- Mvu(0, clicks)((n, _) => n + 1)((_, n) => count.setLabel(n.toString))
    yield Ui(win, count, but, barDraws, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- mvu.after(but.click) >> mvu.after(but.click)
      l <- count.label
      _ <- Check(l == "2", s"count is '$l'")
      s <- but.exec(b => (b.w, b.h))
      _ <- Check(s == (60, 60), s"button is ${s._1}x${s._2}")
      // the core version checks this in finalCheck, at the deadline
      _ <- Check.eventually(IO(barDraws.get).flatMap(n => Check(n > 0, "bar draw hook never ran")))
    yield ()
