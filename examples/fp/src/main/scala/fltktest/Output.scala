// Ported from FLTK `test/output.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/output.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Output.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.{Check, Mvu}

/** FLTK test/output.cxx: an `Fl_Output` and an `Fl_Multiline_Output` that
  * mirror an input field as you type, with sliders for their font and size.
  * Model: text, font and size; the view puts them on both outputs.
  */
object Output extends harness.FpExample:
  def name    = "fltktest/output"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Output.scala")

  final case class Model(text: String, font: Int, size: Int)

  enum Msg:
    case Typed(text: String)
    case FontSet(font: Int)
    case SizeSet(size: Int)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.Typed(t)   => m.copy(text = t)
    case Msg.FontSet(f) => m.copy(font = f)
    case Msg.SizeSet(s) => m.copy(size = s)

  final case class Ui(window: Widget[fltk.DoubleWindow], input: Input, sizes: Widget[fltk.HorValueSlider], fonts: Widget[fltk.HorValueSlider],
      text2: Widget[fltk.MultilineOutput], text: Widget[fltk.Output], mvu: Mvu[Model])

  private def slider(y: Int, label: String, lo: Int, hi: Int, v: Int) =
    val s = fltk.HorValueSlider(50, y, 350, 25, label)
    s.align = Align.Left
    s.setBounds(lo, hi)
    s.setStep(1)
    s.value = v
    s

  val start = "The quick brown fox\njumped over\nthe lazy dog."

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(fltk.DoubleWindow(400, 400, "output"))
      input  <- window.input(50, 375, 350, 25) // when(FL_WHEN_CHANGED)
      _      <- Resource.eval(input.setValue(start)) // static_value(): cfltk has value() only
      sizes  <- window.child(slider(350, "Size", 1, 64, 14))
      fonts  <- window.child(slider(325, "Font", 0, 15, 0))
      text2  <- window.child {
                  val t = fltk.MultilineOutput(100, 150, 200, 100, "Fl_Multiline_Output")
                  t.value = start
                  t.align = Align.Bottom
                  t.tooltip = "This is an Fl_Multiline_Output widget."
                  t
                }
      _      <- Resource.eval(window.exec(_.resizable(text2.core)))
      text   <- window.child {
                  val t = fltk.Output(100, 90, 200, 30, "Fl_Output")
                  t.value = start
                  t.align = Align.Bottom
                  t.tooltip = "This is an Fl_Output widget."
                  t
                }
      _      <- Resource.eval(window.show)
      typed  <- input.subscribeCallbacks(i => Msg.Typed(i.value))
      fontsS <- fonts.subscribeCallbacks(s => Msg.FontSet(s.value.toInt))
      sizesS <- sizes.subscribeCallbacks(s => Msg.SizeSet(s.value.toInt))
      mvu    <- Mvu(Model(start, 0, 14), typed.merge(fontsS).merge(sizesS))(update) { (prev, m) =>
                  // only what changed (the start values are already on the widgets)
                  gui.exec {
                    val outs = Seq[fltk.InputExt](text.core, text2.core)
                    prev.foreach { p =>
                      if p.text != m.text then outs.foreach(_.value = m.text)
                      if p.font != m.font then outs.foreach { o => o.textFont = Font(m.font); o.redraw() }
                      if p.size != m.size then outs.foreach { o => o.textSize = m.size; o.redraw() }
                    }
                  }
                }
    yield Ui(window, input, sizes, fonts, text2, text, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def outs = gui.exec((text.core.value, text2.core.value))
    for
      o <- outs
      _ <- Check(o == (start, start), "outputs don't start with the input's text")
      _ <- mvu.after(input.exec { i => i.value = "hello\nworld"; i.doCallback() })
      o <- outs
      _ <- Check(o == ("hello\nworld", "hello\nworld"), s"output is '${o._1}'")
      _ <- mvu.after(fonts.exec { s => s.value = 4; s.doCallback() })
      f <- gui.exec((text.core.textFont, text2.core.textFont))
      _ <- Check(f == (Font.Courier, Font.Courier))
      _ <- mvu.after(sizes.exec { s => s.value = 30; s.doCallback() })
      z <- gui.exec((text.core.textSize, text2.core.textSize))
      _ <- Check(z == (30, 30))
      r <- gui.exec(text.core.readonly && text2.core.readonly)
      _ <- Check(r, "outputs are read-only")
    yield ()
