// Ported from fltk-rs `fltk/examples/pong.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/pong.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/pong.rs: a window draw hook (the paddle), a handle hook
  * (mouse and keys) and a timer moving a ball widget. Rust's idle callback
  * with `app::sleep(0.016)` is a 16 ms repeating timer here.
  */
object Pong:
  private val KeyA = Key.fromChar('a')
  private val KeyD = Key.fromChar('d')

  final class Ball(w: Int, h: Int):
    val wid = Frame(0, 0, w, h)
    wid.box = BoxType.OFlatBox
    wid.color = Color.White
    var pos = (0, 0)  // x and y positions
    var dir = (1, 1)  // x and y directions

  def main(args: Array[String]): Unit =
    var paddlePos = 320 // paddle's starting x position
    val wind = Window().withSize(800, 600).withLabel("Pong!")
    wind.centerScreen()
    val ball = Ball(40, 40)
    wind.color = Color.Black
    wind.end()
    wind.show()

    // called whenever the window is drawn and redrawn
    wind.draw { _ =>
      Draw.setDrawColor(Color.White)
      Draw.rectf(paddlePos, 540, 160, 20)
    }

    wind.handle { (_, ev) =>
      ev match
        case Event.Focus => true // to get KeyDown events
        case Event.KeyDown =>
          App.eventKey match
            case Key.Left | `KeyA`  => paddlePos -= 30; true
            case Key.Right | `KeyD` => paddlePos += 30; true
            case _                  => false
        case Event.Move =>
          paddlePos = App.eventX - 80 // mouse x relative to the paddle's centre
          true
        case _ => false
    }

    App.repeat(0.016) { _ =>
      ball.pos = (ball.pos._1 + 10 * ball.dir._1, ball.pos._2 + 10 * ball.dir._2)
      if ball.pos._2 == 540 - 40 && ball.pos._1 > paddlePos - 40 && ball.pos._1 < paddlePos + 160 then
        ball.dir = (ball.dir._1, -1) // bounce off the paddle
      if ball.pos._2 == 0 then ball.dir = (ball.dir._1, 1)
      if ball.pos._1 == 800 - 40 then ball.dir = (-1, ball.dir._2)
      if ball.pos._1 == 0 then ball.dir = (1, ball.dir._2)
      if ball.pos._2 > 600 then // missed: start again
        ball.pos = (0, 0)
        ball.dir = (1, 1)
      ball.wid.resize(ball.pos._1, ball.pos._2, 40, 40)
      wind.redraw()
    }
    App.run()
