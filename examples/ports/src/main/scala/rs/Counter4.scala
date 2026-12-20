// Ported from fltk-rs `fltk/examples/counter4.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/counter4.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/counter4.rs: a model that signals changes with a custom
  * event (40) sent through `App.handleMain`, picked up by the frame's handler.
  */
object Counter4:
  private val Changed = Event(40)

  final class Model(private var count: Int):
    def increment(): Unit = { count += 1; App.handleMain(Changed) }
    def decrement(): Unit = { count -= 1; App.handleMain(Changed) }
    def value: Int = count

  def main(args: Array[String]): Unit =
    val counter = Model(0)
    val wind = Window().withSize(160, 200).withLabel("Counter")
    val flex = Flex.defaultFill().column()
    flex.setMargins(30, 40, 30, 40)
    flex.setPad(10)
    val butInc = Button().withLabel("+")
    val frame = Frame().withLabel(counter.value.toString)
    val butDec = Button().withLabel("-")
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
