// Ported from fltk-rs `fltk/examples/threads_windows.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/threads_windows.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/threads_windows.rs: buttons start worker threads that
  * report back through a channel; results go to the counter and to a second
  * window with a HelpView.
  *
  * Deviation: the worker delay (1s upstream) is a field so the smoke test
  * can shorten it.
  */
object ThreadsWindows extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/threads_windows.rs")

  enum Message:
    case Increment, Decrement, Activate, Deactivate
    case Msg(text: String)

  @volatile private var delayMs = 1000L
  private var butInc: Button   = null
  private var butDec: Button   = null
  private var frame: Frame     = null
  private var msgWind: Window  = null
  private var lastMessage      = ""
  private var messages         = 0 // text messages received, one per finished worker

  private def setHelpText(v: HelpView, s: String): Unit =
    v.value = s

  def run(): Unit =
    val wind = Window().withSize(160, 200).withLabel("Counter")
    val col = Flex().withSize(120, 140).centerOf(wind).column()
    col.setSpacing(10)
    butInc = Button().withLabel("+")
    frame = Frame().withLabel("0")
    butDec = Button().withLabel("-")
    col.end()
    wind.end()
    wind.show()

    msgWind = Window().withSize(120, 100).withLabel("Message")
    val msgview = HelpView().withSize(120, 100)
    msgview.align = Align.Center
    msgWind.end()

    val (s, r) = App.channel[Message]()
    def work(result: Message, text: String): Unit =
      s.send(Message.Deactivate)
      Thread { () =>
        Thread.sleep(delayMs)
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
          case Message.Msg(t)     => setHelpText(msgview, t); lastMessage = t; messages += 1; msgWind.show()
      }

  override def selfTest(): Unit =
    delayMs = 100
    butInc.doCallback()
    butInc.doCallback()
    butDec.doCallback()

  override def finalCheck(): Unit =
    assert(frame.label == "1", s"label '${frame.label}'")
    // "1" is also the label after only the first worker: check all three reported.
    assert(messages == 3, s"$messages of 3 workers reported")
    assert(butInc.active && butDec.active, "buttons left inactive")
    assert(msgWind.shown && (lastMessage == "Incremented" || lastMessage == "Decremented"), lastMessage)
