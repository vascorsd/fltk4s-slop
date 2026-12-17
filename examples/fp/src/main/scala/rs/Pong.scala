// Ported from fltk-rs `fltk/examples/pong.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/pong.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Pong.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import fs2.Stream
import scala.concurrent.duration.*

import fltk.Key
import fltk.effect.*
import harness.{Check, Mvu}

/** fltk-rs examples/pong.rs: a ball and a paddle as a model. A 16 ms tick
  * stream (Rust: an idle callback with `app::sleep(0.016)`) moves the ball;
  * the mouse and keys the window takes move the paddle. The view moves the
  * ball widget and hands the paddle position to the window's draw hook.
  */
object Pong extends harness.FpExample:
  def name    = "rs/pong"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Pong.scala")

  private val KeyA = Key.fromChar('a')
  private val KeyD = Key.fromChar('d')

  // ---- model / update ------------------------------------------------------------
  final case class Model(paddle: Int, pos: (Int, Int), dir: (Int, Int), steps: Int)

  enum Msg:
    case Step
    case PaddleBy(dx: Int)
    case PaddleAt(mouseX: Int)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.PaddleBy(dx)     => m.copy(paddle = m.paddle + dx)
    case Msg.PaddleAt(mouseX) => m.copy(paddle = mouseX - 80) // mouse x relative to the paddle's centre
    case Msg.Step =>
      var pos = (m.pos._1 + 10 * m.dir._1, m.pos._2 + 10 * m.dir._2)
      var dir = m.dir
      if pos._2 == 540 - 40 && pos._1 > m.paddle - 40 && pos._1 < m.paddle + 160 then
        dir = (dir._1, -1) // bounce off the paddle
      if pos._2 == 0 then dir = (dir._1, 1)
      if pos._1 == 800 - 40 then dir = (-1, dir._2)
      if pos._1 == 0 then dir = (1, dir._2)
      if pos._2 > 600 then // missed: start again
        pos = (0, 0)
        dir = (1, 1)
      m.copy(pos = pos, dir = dir, steps = m.steps + 1)

  /** What the window's draw hook needs (GUI thread only). */
  final class Paddle:
    var x     = 320 // paddle's starting x position
    var draws = 0

  final case class Ui(win: Window, ball: Frame, paddle: Paddle, mvu: Mvu[Model])

  private def keyMove(k: Key): Option[Int] = k match
    case Key.Left | `KeyA`  => Some(-30)
    case Key.Right | `KeyD` => Some(30)
    case _                  => None

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      built  <- PortKit.built(gui) {
                  val wind = fltk.Window().withSize(800, 600).withLabel("Pong!")
                  wind.centerScreen()
                  val ball = fltk.Frame(0, 0, 40, 40)
                  ball.box = BoxType.OFlatBox
                  ball.color = Color.White
                  wind.color = Color.Black
                  wind.end()
                  val paddle = Paddle()
                  // called whenever the window is drawn and redrawn
                  wind.draw { _ =>
                    paddle.draws += 1
                    fltk.Draw.setDrawColor(Color.White)
                    fltk.Draw.rectf(paddle.x, 540, 160, 20)
                  }
                  (wind, (gui.wrap(ball), paddle))
                }
      (win, (ball, paddle)) = built
      _      <- Resource.eval(win.show)
      events <- win.subscribeClaimedEvents { e =>
                  e.event match
                    case Event.Focus   => true // to get KeyDown events
                    case Event.KeyDown => keyMove(e.key).isDefined
                    case Event.Move    => true
                    case _             => false
                }
      input   = events.collect {
                  case e if e.event == Event.KeyDown => Msg.PaddleBy(keyMove(e.key).get)
                  case e if e.event == Event.Move    => Msg.PaddleAt(e.x)
                }
      ticks   = Stream.fixedRate[IO](16.millis).as(Msg.Step)
      mvu    <- Mvu(Model(320, (0, 0), (1, 1), 0), ticks.merge(input))(update) { (_, m) =>
                  gui.exec {
                    paddle.x = m.paddle
                    ball.core.resize(m.pos._1, m.pos._2, 40, 40)
                    win.core.redraw()
                  }
                }
    yield Ui(win, ball, paddle, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      r <- win.exec(w => (w.handleEvent(Event.Focus), w.handleEvent(Event.Paste)))
      _ <- Check(r._1, "focus not taken")
      _ <- Check(!r._2, "unrelated event taken")
      // the core version checks these at the deadline
      _ <- Check.eventually(mvu.model.flatMap(m => Check(m.steps > 5, s"only ${m.steps} steps")))
      _ <- Check.eventually(gui.exec(paddle.draws).flatMap(n => Check(n > 0, "paddle never drawn")))
      // the ball widget is where the model says (retried: the ball keeps moving)
      _ <- Check.eventually(for
             m <- mvu.model
             b <- ball.exec(b => (b.x, b.y))
             _ <- Check(b == m.pos, s"ball at $b, expected ${m.pos}")
           yield ())
    yield ()
