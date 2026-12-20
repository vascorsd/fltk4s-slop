package rs

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[Pong]] from outside: the window takes the focus (for keys) and
  * no unrelated event, the timer moves the ball along its 10 px steps, and
  * the window's draw hook paints the paddle.
  */
object PongCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/pong.rs")
  def run(): Unit = _root_.rs.Pong.main(Array.empty)

  private var ball: Frame  = null
  private var start        = (0, 0)
  private var moved        = false

  private def pos = (ball.x, ball.y)

  override def selfTest(): Unit =
    val wind = Find.window
    assert(wind.handleEvent(Event.Focus), "focus not taken")
    assert(!wind.handleEvent(Event.Paste), "unrelated event taken")
    ball = Find.all[Frame].head
    start = pos
    // 0.2 s is a dozen 16 ms steps
    App.addTimeout(0.2)(_ => moved = pos != start)
    // the paddle: a 160x20 white bar at y = 540 (where along it depends on
    // the mouse; the ball is still far above it)
    Using.resource(ImageSurface(wind.w, wind.h)) { surf =>
      surf.draw(wind)
      Using.resource(surf.image()) { img =>
        val (iw, d) = (img.dataW, img.depth)
        val px      = img.toRgbData
        def white(x: Int, y: Int) = (0 until 3).forall(c => (px((y * iw + x) * d + c) & 0xff) > 200)
        val row = (0 until img.dataW).filter(white(_, 550))
        assert(row.nonEmpty && row.size == row.last - row.head + 1 && (row.size - 160).abs <= 1,
          s"no 160 px paddle: ${row.size} white pixels at y = 550")
      }
    }

  override def finalCheck(): Unit =
    assert(moved, s"the ball stayed at $start")
    val (x, y) = pos
    assert(x % 10 == 0 && y % 10 == 0 && x >= 0 && x <= 760 && y >= 0 && y <= 610, s"ball at ${(x, y)}")
    assert(ball.w == 40 && ball.h == 40, s"ball is ${ball.w}x${ball.h}")
