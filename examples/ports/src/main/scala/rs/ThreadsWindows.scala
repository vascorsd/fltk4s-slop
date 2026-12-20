// Ported from fltk-rs `fltk/examples/threads_windows.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/threads_windows.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/threads_windows.rs: buttons start worker threads that
  * report back through a channel; results go to the counter and to a second
  * window with a HelpView.
  */
object ThreadsWindows:
  enum Message:
    case Increment, Decrement, Activate, Deactivate
    case Msg(text: String)

  private def setHelpText(v: HelpView, s: String): Unit =
    v.value = s

  def main(args: Array[String]): Unit =
    val wind = Window().withSize(160, 200).withLabel("Counter")
    val col = Flex().withSize(120, 140).centerOf(wind).column()
    col.setSpacing(10)
    val butInc = Button().withLabel("+")
    val frame = Frame().withLabel("0")
    val butDec = Button().withLabel("-")
    col.end()
    wind.end()
    wind.show()

    val msgWind = Window().withSize(120, 100).withLabel("Message")
    val msgview = HelpView().withSize(120, 100)
    msgview.align = Align.Center
    msgWind.end()

    val (s, r) = App.channel[Message]()
    def work(result: Message, text: String): Unit =
      s.send(Message.Deactivate)
      Thread { () =>
        Thread.sleep(1000)
        s.send(result)
        s.send(Message.Msg(text))
        s.send(Message.Activate)
      }.start()
    butInc.setCallback(_ => work(Message.Increment, "Incremented"))
    butDec.setCallback(_ => work(Message.Decrement, "Decremented"))

    while App.waitEvent() do
      r.recv().foreach { msg =>
        val label = frame.label.toInt
        msg match
          case Message.Increment  => frame.label = (label + 1).toString
          case Message.Decrement  => frame.label = (label - 1).toString
          case Message.Activate   => butInc.activate(); butDec.activate()
          case Message.Deactivate => butInc.deactivate(); butDec.deactivate()
          case Message.Msg(t)     => setHelpText(msgview, t); msgWind.show()
      }
