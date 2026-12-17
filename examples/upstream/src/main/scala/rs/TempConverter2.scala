// Ported from fltk-rs `fltk/examples/temp_converter2.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/temp_converter2.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/temp_converter2.rs: the converter as an app object with
  * global styles and a channel-driven `waitEvent` loop.
  */
object TempConverter2 extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/temp_converter2.rs")

  enum Message:
    case CelciusChanged, FahrenheitChanged

  private def makeLabel(label: String): Frame =
    val f = Frame().withLabel(label).withAlign(Align.Inside | Align.Bottom)
    f.labelType = LabelType.Engraved
    f

  private def cToF(v: Double) = v * 9.0 / 5.0 + 32.0
  private def fToC(v: Double) = (v - 32.0) * 5.0 / 9.0

  final class MyApp:
    MyApp.initStyles()
    private val (s, r) = App.channel[Message]()
    val win  = Window().withSize(150, 200)
    val flex = Flex().withSize(130, 180).centerOf(win).column()
    makeLabel("Celcius")
    val inp1 = FloatInput().withSize(0, 40)
    makeLabel("Fahrenheit")
    val inp2 = FloatInput().withSize(0, 40)
    flex.fixed(inp1, 30)
    flex.fixed(inp2, 30)
    flex.end()
    win.end()
    win.makeResizable(true)
    win.show()

    inp1.value = 0.0.toString
    inp2.value = 32.0.toString
    inp1.when = CallbackTrigger.Changed
    inp2.when = CallbackTrigger.Changed
    inp1.emit(s, Message.CelciusChanged)
    inp2.emit(s, Message.FahrenheitChanged)

    def run(): Unit =
      while App.waitEvent() do
        r.recv().foreach {
          case Message.CelciusChanged =>
            inp2.value = f"${cToF(inp1.value.toDoubleOption.getOrElse(0.0))}%.4f"
          case Message.FahrenheitChanged =>
            inp1.value = f"${fToC(inp2.value.toDoubleOption.getOrElse(0.0))}%.4f"
        }

  object MyApp:
    def initStyles(): Unit =
      App.setScheme(Scheme.Gleam)
      App.setBackgroundColor(170, 189, 206)
      App.setBackground2Color(255, 255, 255)
      App.setForegroundColor(0, 0, 0)
      App.setSelectionColor(255, 160, 63)
      App.setInactiveColor(130, 149, 166)
      App.setFontSize(16)

  private var app: MyApp = null

  def run(): Unit =
    App.init()
    app = MyApp()
    app.run()

  override def selfTest(): Unit =
    app.inp2.value = "212"
    app.inp2.doCallback()

  override def finalCheck(): Unit =
    assert(app.inp1.value == "100.0000", s"C = '${app.inp1.value}'")
    assert(app.inp1.h == 30 && app.inp2.h == 30, s"fixed heights ${app.inp1.h}, ${app.inp2.h}")
