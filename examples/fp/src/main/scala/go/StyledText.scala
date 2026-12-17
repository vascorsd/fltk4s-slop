// Ported from go-fltk `examples/styled_text/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/styled_text/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/go/StyledText.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package go

import cats.effect.{IO, Resource}

import fltk.effect.*

/** go-fltk examples/styled_text/main.go: a text display with a style buffer
  * (two styles, one per line). The buffers are resources, freed after the
  * window.
  */
object StyledText extends harness.FpExample:
  def name    = "go/styled_text"
  def mirrors = Some("examples/upstream/src/main/scala/go/StyledText.scala")

  final case class Ui(win: Window, disp: Widget[fltk.TextDisplay], buf: fltk.TextBuffer, sbuf: fltk.TextBuffer)

  private val entries = List(
    fltk.StyleTableEntry(color = Color.Red, font = Font.Helvetica, size = 14),
    fltk.StyleTableEntry(color = Color.Blue, font = Font.Helvetica, size = 14)
  )

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _    <- Resource.eval(gui.setScheme(Scheme.Oxy))
      buf  <- gui.owned(fltk.TextBuffer())
      sbuf <- gui.owned(fltk.TextBuffer())
      win  <- gui.window(600, 400, "")
      disp <- win.child {
                val d = fltk.TextDisplay(0, 0, 600, 400)
                d.setBuffer(buf)
                d.setHighlightData(sbuf, entries)
                d
              }
      _    <- Resource.eval(win.show)
      _    <- Resource.eval(gui.exec {
                buf.append("Hello\n")
                sbuf.append("A" * "Hello\n".length)
                buf.append("World\n")
                sbuf.append("B" * "World\n".length)
              })
    yield Ui(win, disp, buf, sbuf)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    gui.exec {
      assert(buf.text == "Hello\nWorld\n")
      assert(disp.core.styleBuffer.map(_.text).contains("AAAAAA" + "BBBBBB"))
      assert(sbuf.length == buf.length, "one style char per text byte")
    }
