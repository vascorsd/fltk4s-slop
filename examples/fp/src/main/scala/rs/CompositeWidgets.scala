// Ported from fltk-rs `fltk/examples/composite_widgets.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/composite_widgets.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/CompositeWidgets.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Ref, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.Check

/** fltk-rs examples/composite_widgets.rs: a "button" made of a Group (with a
  * close button inside) that runs its callback when pushed.
  *
  * The composite widget itself is core code (its `handle` turns a push into
  * a callback and must answer FLTK synchronously: it took the event). The
  * program's reactions are streams: each group's callbacks record its label,
  * each close button's clicks hide its group.
  *
  * Deviations: a push on the close button no longer also runs the group's
  * callback (the group's `handle` hook runs after FLTK's, which gave the push
  * to the button), and closing a group lays the column out again, so the
  * others fill the space instead of leaving a gap.
  */
object CompositeWidgets extends harness.FpExample:
  def name    = "rs/composite_widgets"
  def mirrors = Some("examples/upstream/src/main/scala/rs/CompositeWidgets.scala")

  /** Rust's `MyButton`: the group, and its close button. */
  final case class MyButton(widget: Widget[fltk.Group], btn: Button)

  private def myButton(w: Int, h: Int, label: String): fltk.Group =
    val g = fltk.Group(0, 0, w, h)
    g.box = BoxType.RFlatBox
    g.color = Color.fromHex(0x01579b)
    g.align = Align.Center
    val btn = fltk.Button(g.x + 420, g.y + 35, 30, 25, "@1+")
    btn.box = BoxType.OFlatBox
    btn.color = Color.fromHex(0xf49da9)
    g.end()
    g.handle { (g, ev) =>
      ev match
        case Event.Push if !fltk.App.eventInsideWidget(btn) => g.doCallback(); true
        case _                                              => false
    }
    g.label = label
    g

  final case class Ui(win: Window, buttons: Vector[MyButton], clicked: Ref[IO, List[String]], failed: IO[Nothing])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _       <- Resource.eval(gui.exec(fltk.App.visibleFocus = false))
      win     <- gui.window(fltk.Window().withSize(500, 400))
      _       <- Resource.eval(win.exec { w => w.makeResizable(true); w.color = Color.Black })
      col     <- win.child { val c = fltk.Flex(0, 0, 500, 400).column(); c.margin = 20; c.pad = 10; c }
      buttons <- (0 until 3).toVector.traverse { i =>
                   col.child(myButton(500, 100, s"Button ${i + 1}")).flatMap { g =>
                     Resource.eval(gui.exec(gui.wrap(g.core.child(0).get.asInstanceOf[fltk.Button])))
                       .map(MyButton(g, _))
                   }
                 }
      _       <- Resource.eval(win.show)
      clicked <- Resource.eval(Ref[IO].of(List.empty[String]))
      pushes  <- buttons.traverse(b => b.widget.subscribeCallbacks(_.label))
      closes  <- buttons.traverse(b => b.btn.subscribeCallbacks(_ => b.widget))
      failed  <- harness.Logic(
                   (pushes.map(_.foreach(label => IO.println(label) >> clicked.update(label :: _))) ++
                     // a Flex lays out again only when told to (or resized)
                     closes.map(_.foreach(g => gui.exec { g.core.hide(); col.core.layout() }))).reduce(_ merge _).compile.drain)
    yield Ui(win, buttons, clicked, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      // the flex column laid them out: 20 margin, 10 pad, equal heights
      g <- gui.exec(buttons.map(b => (b.widget.core.y, b.widget.core.w)))
      _ <- Check(g.head._1 == 20 && g.forall(_._2 == 460), s"layout: $g")
      // pushing the group runs its callback
      t <- buttons(1).widget.exec(_.handleEvent(Event.Push))
      _ <- Check(t, "push not taken")
      _ <- Check.eventually(clicked.get.flatMap(c => Check(c == List("Button 2"), s"clicked $c")))
      // the inner close button hides its group
      _ <- buttons(2).btn.click
      _ <- Check.eventually(buttons(2).widget.exec(_.visible).flatMap(v => Check(!v, "close button didn't hide its group")))
      // and the two left share the column: (360 - 10) / 2
      _ <- Check.eventually(gui.exec(buttons.map(_.widget.core.h)).flatMap(hs =>
             Check(hs.take(2).forall(_ == 175), s"heights after closing: $hs")))
    yield ()
