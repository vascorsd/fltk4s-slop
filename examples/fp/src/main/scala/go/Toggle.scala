// Ported from go-fltk `examples/toggle/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/toggle/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/Toggle.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}

import fltk.effect.*
import harness.Mvu

/** go-fltk examples/toggle (MIT, Piotr Wieczorek): a switch-style toggle
  * button whose knob (an `@+9circle` symbol label) moves on click. The model
  * is the button's value; the view aligns the knob.
  */
object Toggle extends harness.FpExample:
  def name    = "go/toggle"
  def mirrors = Some("examples/upstream/src/main/scala/go/Toggle.scala")

  final case class Ui(win: Window, btn: Widget[fltk.ToggleButton], mvu: Mvu[Boolean])

  private def myToggleButton(x: Int, y: Int, w: Int, h: Int): fltk.ToggleButton =
    val btn = fltk.ToggleButton(x, y, w, h, "@+9circle")
    btn.color = Color(0x58585800)
    btn.selectionColor = Color(0x00008b00)
    btn.box = BoxType.RFlatBox
    btn.downBox = BoxType.RFlatBox
    btn.visibleFocus = false
    btn.labelColor = Color.White
    btn.align = Align.Inside | Align.Left
    btn

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _      <- Resource.eval(gui.exec(fltk.App.setBackgroundColor(0, 0, 0)))
      win    <- gui.window(200, 200, "")
      t      <- win.child(myToggleButton(70, 90, 60, 15))
      _      <- Resource.eval(win.show)
      values <- t.subscribeCallbacks(_.value)
      mvu    <- Mvu(false, values)((_, v) => v) { (prev, on) =>
                  if prev.isEmpty then IO.unit // the initial state is already drawn
                  else t.exec { b =>
                    b.align = if on then Align.Inside | Align.Right else Align.Inside | Align.Left
                    b.parent.foreach(_.redraw())
                  }
                }
    yield Ui(win, t, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- mvu.after(btn.exec { b => b.value = true; b.doCallback() })
      _ <- btn.exec(b => assert(b.align == (Align.Inside | Align.Right), s"align ${b.align.code}"))
      _ <- mvu.after(btn.exec { b => b.value = false; b.doCallback() })
      _ <- btn.exec(b => assert(b.align == (Align.Inside | Align.Left)))
      _ <- btn.exec(b => assert(b.color.toRgb == (0x58, 0x58, 0x58), b.color.toHexString))
    yield ()
