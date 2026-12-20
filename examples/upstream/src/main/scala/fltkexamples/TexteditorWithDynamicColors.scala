// Ported from FLTK `examples/texteditor-with-dynamic-colors.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/texteditor-with-dynamic-colors.cxx
//   Copyright 2018 Greg Ercolano. Copyright 1998-2018 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/texteditor-with-dynamic-colors.cxx: a text editor that
  * colors digits as they are typed, 0-4 green and 5-9 red, from the text
  * buffer's modify callback, which keeps a style buffer in step.
  *
  * The C++ subclasses Fl_Text_Editor (MyEditor); here it is a wrapper
  * holding the editor and its two buffers. As in the original, a
  * replacement (inserting and deleting at once) only resizes the style
  * buffer: it inserts the new styles, then removes the deleted length from
  * the same position, so the new characters keep styles of the old ones
  * and aren't colored (selfTest shows it).
  */
object TexteditorWithDynamicColors extends harness.Example:
  def source = harness.Source.fltk("examples/texteditor-with-dynamic-colors.cxx")

  // Custom class to demonstrate a specialized text editor
  final class MyEditor(x: Int, y: Int, w: Int, h: Int) extends WidgetWrapper[TextEditor]:
    val widget = TextEditor(x, y, w, h)

    // Style table for the respective styles
    private val stable = Seq(
      // FONT COLOR      FONT FACE    FONT SIZE
      // --------------- ------------ --------------
      StyleTableEntry(Color.Black, Font.Courier, 14),     // A - Black
      StyleTableEntry(Color.DarkGreen, Font.Courier, 14), // B - Green
      StyleTableEntry(Color.Red, Font.Courier, 14),       // C - Red
    )
    val tbuff = TextBuffer() // text buffer
    val sbuff = TextBuffer() // style buffer
    widget.setBuffer(tbuff)
    widget.setHighlightData(sbuff, stable)
    tbuff.addModifyCallback(modifyCallback)

    // Modify callback handler
    private def modifyCallback(pos: Int,       // position of update
                               nInserted: Int, // number of inserted chars
                               nDeleted: Int,  // number of deleted chars
                               nRestyled: Int, // number of restyled chars (unused here)
                               deleted: String // text deleted (unused here)
                              ): Unit =
      // Nothing inserted or deleted?
      if nInserted == 0 && nDeleted == 0 then return

      // Characters inserted into tbuff?
      //     Insert same number of chars into style buffer..
      if nInserted > 0 then
        sbuff.insert(pos, "A" * nInserted) // insert "A"s into style buffer

      // Characters deleted from tbuff?
      //    Delete same number of chars from style buffer..
      if nDeleted > 0 then
        sbuff.remove(pos, pos + nDeleted)
        return // nothing more to do; deleting won't affect our single char coloring

      // Focus on characters inserted
      val start = pos
      val end   = pos + nInserted

      // SIMPLE EXAMPLE:
      //     Color the digits 0-4 in green, 5-9 in red.
      for i <- start until end do
        val c = tbuff.charAt(i).getOrElse(0)
        if "01234".contains(c.toChar) then sbuff.replace(i, i + 1, "B")      // style 'B' (green)
        else if "56789".contains(c.toChar) then sbuff.replace(i, i + 1, "C") // style 'C' (red)
        else sbuff.replace(i, i + 1, "A")                                    // style 'A' (black)

    def text(v: String): Unit = tbuff.text = v

  private var med: MyEditor = null

  def run(): Unit =
    val win = Window(720, 480, "Text Editor With Dynamic Coloring")
    med = MyEditor(10, 10, win.w - 20, win.h - 20)
    // Initial text in editor.
    med.text("In this editor, digits 0-4 are shown in green, 5-9 shown in red.\n" +
             "So here's some numbers 0123456789.\n" +
             "Coloring is handled automatically by the add_modify_callback().\n" +
             "\n" +
             "You can type here to test. ")
    win.resizable(med.widget)
    win.show()
    App.run()

  private def styles(s: String): String =
    s.map(c => if "01234".contains(c) then 'B' else if "56789".contains(c) then 'C' else 'A')

  override def selfTest(): Unit =
    val (t, s) = (med.tbuff, med.sbuff)
    assert(s.text == styles(t.text), s"styles don't follow the text:\n${s.text}")
    assert(s.text.contains("BBBBBCCCCC"), "0123456789 not colored")
    // typing at the end, through the editor
    med.widget.insertPosition = t.length
    med.widget.insert("a7 b2")
    assert(s.text.endsWith("ACAAB") && s.length == t.length, s"typed: ${s.text.takeRight(5)}")
    // deleting keeps the style buffer the same length
    t.remove(t.length - 2, t.length)
    assert(t.text.endsWith("a7 ") && s.text.endsWith("ACA"), s"after delete: ${s.text.takeRight(3)}")
    assert(s.length == t.length && s.text == styles(t.text), s"after delete:\n${s.text}")
    // a replacement isn't colored (see above): "99" over "0123" keeps the styles of "23"
    val at = t.text.indexOf("0123")
    t.replace(at, at + 4, "99")
    assert(s.length == t.length, s"lengths ${s.length} vs ${t.length}")
    assert(s.textRange(at, at + 2).contains("BB"), s"replaced styles ${s.textRange(at, at + 2)}")
    // a two-byte character gets two style bytes: the digit after it is still colored
    med.widget.insertPosition = t.length
    med.widget.insert("é7")
    assert(s.length == t.length, s"lengths ${s.length} vs ${t.length}")
    assert(s.text.endsWith("AAC"), s"styles of é7: ${s.text.takeRight(3)}")
