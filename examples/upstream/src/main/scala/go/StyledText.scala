// Ported from go-fltk `examples/styled_text/main.go`
//   https://github.com/pwiecz/go-fltk/blob/3e944122e7b1f66db5e3a968e679285930c7e10e/examples/styled_text/main.go
//   Copyright (c) 2021 Piotr Wieczorek. MIT: examples/upstream/licenses/go-fltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package go

import fltk.*

/** go-fltk examples/styled_text/main.go: a text display with a style buffer
  * (two styles, one per line).
  */
object StyledText extends harness.Example:
  def source = harness.Source.goFltk("examples/styled_text/main.go")

  private var disp: TextDisplay = null
  private var buf, sbuf: TextBuffer = null

  def run(): Unit =
    App.setScheme(Scheme.Oxy)

    val entries = List(
      StyleTableEntry(color = Color.Red, font = Font.Helvetica, size = 14),
      StyleTableEntry(color = Color.Blue, font = Font.Helvetica, size = 14)
    )

    buf = TextBuffer()
    sbuf = TextBuffer()

    val window = Window(600, 400, "")
    disp = TextDisplay(0, 0, 600, 400)
    disp.setBuffer(buf)
    disp.setHighlightData(sbuf, entries)
    window.end()
    window.show()

    buf.append("Hello\n")
    sbuf.append("A" * "Hello\n".length)
    buf.append("World\n")
    sbuf.append("B" * "World\n".length)

    App.run()

  override def selfTest(): Unit =
    assert(buf.text == "Hello\nWorld\n")
    assert(disp.styleBuffer.map(_.text).contains("AAAAAA" + "BBBBBB"))
    assert(sbuf.length == buf.length, "one style char per text byte")
