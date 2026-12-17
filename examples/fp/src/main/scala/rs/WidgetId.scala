// Ported from fltk-rs `fltk/examples/widget_id.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/widget_id.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/WidgetId.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.App
import fltk.{defaultFill, withId}
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/widget_id.rs: find widgets by id (`withId` /
  * `App.widgetFromId`). The count, a `GlobalState` in the core version, is
  * the model here; the view finds the frame by its id.
  */
object WidgetId extends harness.FpExample:
  def name    = "rs/widget_id"
  def mirrors = Some("examples/upstream/src/main/scala/rs/WidgetId.scala")

  final case class Ui(win: Window, plus: Button, minus: Button, mvu: Mvu[Int])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gtk))
      built <- PortKit.built(gui) {
                 val wind = fltk.Window().withSize(160, 200).withLabel("Counter")
                 val col = fltk.Flex.defaultFill().column()
                 val plus = fltk.Button().withLabel("+")
                 fltk.Frame().withLabel("0").withId("my_frame")
                 val minus = fltk.Button().withLabel("-")
                 col.end()
                 wind.makeResizable(true)
                 wind.end()
                 (wind, (gui.wrap(plus), gui.wrap(minus)))
               }
      (win, (plus, minus)) = built
      _     <- Resource.eval(win.show)
      ups   <- plus.subscribeCallbacks(_ => 1)
      downs <- minus.subscribeCallbacks(_ => -1)
      mvu   <- Mvu(0, ups.merge(downs))(_ + _) { (prev, count) =>
                 if prev.isEmpty then IO.unit
                 else gui.exec(App.widgetFromId[fltk.Frame]("my_frame").get.label = count.toString)
               }
    yield Ui(win, plus, minus, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- mvu.after(plus.click) >> mvu.after(plus.click) >> mvu.after(plus.click)
      n <- mvu.after(minus.click)
      _ <- Check(n == 2, s"count $n")
      r <- gui.exec((
             App.widgetFromId[fltk.Frame]("my_frame").map(_.label),
             App.widgetFromId[fltk.Button]("my_frame").isEmpty,
             App.widgetFromId[fltk.Frame]("nope").isEmpty
           ))
      _ <- Check(r._1 == Some("2"), s"frame label ${r._1}")
      _ <- Check(r._2, "wrong type must give None")
      _ <- Check(r._3)
    yield ()
