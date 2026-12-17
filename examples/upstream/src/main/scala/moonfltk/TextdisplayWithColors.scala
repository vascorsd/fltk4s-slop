// Ported from MoonFLTK `examples/fltk/textdisplay-with-colors.lua`
//   https://github.com/stetre/moonfltk/blob/8c63723dbbc85e41be97e3a4685ab66e4ea72e7b/examples/fltk/textdisplay-with-colors.lua
//   Copyright (c) 2016 Stefano Trettel. MIT: examples/upstream/licenses/moonfltk-MIT.txt
// which was itself ported from FLTK `examples/textdisplay-with-colors.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/textdisplay-with-colors.cxx
//   Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package moonfltk

import fltk.*

/** moonfltk examples/fltk/textdisplay-with-colors.lua (from FLTK's
  * textdisplay-with-colors.cxx): a text display with a 4-color style table.
  *
  * The original also passes an "unfinished style" callback, which only gets
  * called for the style char after the table ('E' here) and never fires for
  * this text; it isn't bound in core, so it's left out.
  */
object TextdisplayWithColors extends harness.Example:
  def source = harness.Source.moonFltk("examples/fltk/textdisplay-with-colors.lua", harness.Source.fltk("examples/textdisplay-with-colors.cxx"))

  // Style table
  private val stable = List(
    // FONT COLOR      FONT FACE     FONT SIZE
    StyleTableEntry(Color.Red, Font.Courier, 18),        // A - Red
    StyleTableEntry(Color.DarkYellow, Font.Courier, 18), // B - Yellow
    StyleTableEntry(Color.DarkGreen, Font.Courier, 18),  // C - Green
    StyleTableEntry(Color.Blue, Font.Courier, 18)        // D - Blue
  )

  private var disp: TextDisplay = null
  private var tbuff, sbuff: TextBuffer = null

  def run(): Unit =
    val win = Window(640, 480, "Simple Text Display With Colors")
    disp = TextDisplay(20, 20, 640 - 40, 480 - 40)

    tbuff = TextBuffer() // text buffer
    sbuff = TextBuffer() // style buffer
    disp.setBuffer(tbuff)
    disp.setHighlightData(sbuff, stable)

    // Text
    tbuff.text = "Red Line 1\nYel Line 2\nGrn Line 3\nBlu Line 4\n" +
      "Red Line 5\nYel Line 6\nGrn Line 7\nBlu Line 8\n"
    // Style for text
    sbuff.text = "AAAAAAAAAA\nBBBBBBBBBB\nCCCCCCCCCC\nDDDDDDDDDD\n" +
      "AAAAAAAAAA\nBBBBBBBBBB\nCCCCCCCCCC\nDDDDDDDDDD\n"

    win.resizable(disp)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(tbuff.length == sbuff.length)
    assert(disp.countLines(0, tbuff.length, true) == 8)
    // the style of line 4 ("Blu") is D
    val l4 = tbuff.lineStart(tbuff.length - 1) - 4 * 11
    assert(tbuff.textRange(l4, l4 + 3).contains("Blu"), tbuff.textRange(l4, l4 + 3))
    assert(sbuff.textRange(l4, l4 + 3).contains("DDD"))
