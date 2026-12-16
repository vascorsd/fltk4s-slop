package go

import fltk.*

/** go-fltk examples/styled_text/main.go: a text display with a style buffer
  * (two styles, one per line).
  */
object StyledText extends harness.Example:
  def source = "go-fltk/examples/styled_text/main.go"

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
