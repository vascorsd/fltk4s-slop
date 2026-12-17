// Ported from fltk-rs `fltk/examples/defaults.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/defaults.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Defaults.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.App
import fltk.effect.*
import harness.Check

/** fltk-rs examples/defaults.rs: global theming (colors, font, box types,
  * border radius) set through App, in one `gui.exec`, before any widget is
  * created. The face of Times is read first and kept in the Ui.
  */
object Defaults extends harness.FpExample:
  def name    = "rs/defaults"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Defaults.scala")

  final case class Ui(win: Window, btn1: Button, out: Frame, timesFace: String)

  private def button(label: String): fltk.Button =
    val b = fltk.Button().withLabel(label)
    b.color = Color.Red.darker
    b.selectionColor = Color.Red.darker.darker
    b

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      timesFace <- Resource.eval(gui.exec {
                     val face = App.getFont(Font.Times)
                     App.background(55, 55, 55)
                     App.background2(0, 0, 0)
                     App.foreground(255, 255, 255)
                     App.setFontSize(16)
                     App.setFrameType2(BoxType.UpBox, BoxType.RFlatBox)
                     App.setFrameType2(BoxType.DownBox, BoxType.RFlatBox)
                     App.setFrameBorderRadiusMax(15)
                     App.setFont(Font.Times)
                     App.setVisibleFocus(false)
                     face
                   })
      win  <- gui.window(fltk.Window().withSize(400, 300))
      flex <- win.child(fltk.Flex(0, 0, 400, 300).column())
      _    <- Resource.eval(flex.exec { f => f.setMargins(100, 60, 100, 60); f.setPad(10) })
      btn1 <- flex.child(button("Increment"))
      out  <- flex.child { val o = fltk.Frame().withLabel("0"); o.color = Color.Green.darker; o }
      _    <- flex.child(button("Decrement"))
      _    <- Resource.eval(win.show)
    yield Ui(win, btn1, out, timesFace)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    gui.exec((App.fontSize, App.frameBorderRadiusMax, ui.btn1.core.labelSize, App.getFont(Font.Helvetica))).flatMap {
      (size, radius, btnSize, slot0) =>
        Check(size == 16, s"font size $size") >>
          Check(radius == 15, s"radius $radius") >>
          Check(btnSize == 16, s"new widgets use the default size, got $btnSize") >>
          // set_font(Times) puts Times' face into slot 0 (the default label font).
          Check(slot0 == ui.timesFace, s"slot 0 is '$slot0'")
    }
