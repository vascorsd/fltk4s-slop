// Ported from fltk-rs `fltk/examples/counter4.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter4.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/counter4.rs: a model that signals changes with a custom
  * event (40) sent through `App.handleMain`, picked up by the frame's handler.
  */
object Counter4 extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/counter4.rs")

  private val Changed = Event(40)

  final class Model(private var count: Int):
    def increment(): Unit = { count += 1; App.handleMain(Changed) }
    def decrement(): Unit = { count -= 1; App.handleMain(Changed) }
    def value: Int = count

  private var butInc: Button = null
  private var butDec: Button = null
  private var frame: Frame   = null

  def run(): Unit =
    val counter = Model(0)
    val wind = Window().withSize(160, 200).withLabel("Counter")
    val flex = Flex.defaultFill().column()
    flex.setMargins(30, 40, 30, 40)
    flex.setPad(10)
    butInc = Button().withLabel("+")
    frame = Frame().withLabel(counter.value.toString)
    butDec = Button().withLabel("-")
    flex.end()
    wind.end()
    wind.show()

    butInc.setCallback(_ => counter.increment())
    butDec.setCallback(_ => counter.decrement())

    frame.handle { (f, ev) =>
      if ev == Changed then { f.label = counter.value.toString; true }
      else false
    }
    App.run()

  override def selfTest(): Unit =
    butDec.doCallback(); butDec.doCallback(); butInc.doCallback()
    // The label only changes if the custom event reached the frame.
    assert(frame.label == "-1", s"label '${frame.label}'")
