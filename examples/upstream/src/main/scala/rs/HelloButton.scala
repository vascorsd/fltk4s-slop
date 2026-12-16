package rs

import fltk.*

/** fltk-rs examples/hello_button.rs */
object HelloButton extends harness.Example:
  def source = "fltk-rs/fltk/examples/hello_button.rs"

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
