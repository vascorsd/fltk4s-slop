// Ported from fltk-rs `fltk/examples/hello_button.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/hello_button.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/hello_button.rs */
object HelloButton extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/hello_button.rs")

  private var frame: Frame   = null
  private var button: Button = null

  def run(): Unit =
    val wind = Window(100, 100, 400, 300, "Hello from rust")
    frame = Frame(0, 0, 400, 200, "")
    button = Button(160, 210, 80, 40, "Click me!")
    wind.end()
    wind.show()
    button.setCallback(_ => frame.label = "Hello World!")
    App.run()

  override def selfTest(): Unit =
    button.doCallback()
    assert(frame.label == "Hello World!", s"label is '${frame.label}'")
