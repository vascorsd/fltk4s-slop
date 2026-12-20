// Ported from fltk-rs `fltk/examples/messages.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/messages.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/messages.rs: a worker thread sends a message every second
  * through a channel; the `waitEvent` loop applies it to a frame.
  */
object Messages:
  enum Message:
    case Increment(step: Int)
    case Decrement(step: Int)

  def main(args: Array[String]): Unit =
    val wind  = Window().withSize(400, 300)
    val frame = Frame().sizeOf(wind).withLabel("0")
    var v = 0
    wind.show()

    val (s, r) = App.channel[Message]()
    val worker = Thread(() => while true do { App.sleep(1.0); s.send(Message.Increment(2)) })
    worker.setDaemon(true)
    worker.start()

    while App.waitEvent() do
      r.recv() match
        case Some(Message.Increment(step)) => v += step; frame.label = v.toString
        case _                             => ()
