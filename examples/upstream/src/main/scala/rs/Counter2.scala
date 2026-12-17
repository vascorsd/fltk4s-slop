// Ported from fltk-rs `fltk/examples/counter2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/counter2.rs: the counter driven by a channel and an
  * `App.waitEvent()` loop (Rust's `app.wait()`).
  */
object Counter2 extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter2.rs")

  enum Message:
    case Increment, Decrement

  private var butInc: Button = null
  private var butDec: Button = null
  private var frame: Frame   = null

  def run(): Unit =
    val wind = Window().withSize(160, 200).withLabel("Counter")
    val flex = Flex.defaultFill().column()
    flex.setMargins(30, 40, 30, 40)
    flex.setPad(10)
    butInc = Button().withLabel("+")
    frame = Frame().withLabel("0")
    butDec = Button().withLabel("-")
    flex.end()
    wind.end()
    wind.show()

    val (s, r) = App.channel[Message]()
    butInc.emit(s, Message.Increment)
    butDec.emit(s, Message.Decrement)

    while App.waitEvent() do
      val label = frame.label.toInt
      r.recv().foreach {
        case Message.Increment => frame.label = (label + 1).toString
        case Message.Decrement => frame.label = (label - 1).toString
      }

  // The loop handles the messages after this timer returns; checked at the end.
  override def selfTest(): Unit =
    for _ <- 1 to 5 do butInc.doCallback()
    butDec.doCallback()

  override def finalCheck(): Unit =
    assert(frame.label == "4", s"label '${frame.label}'")
