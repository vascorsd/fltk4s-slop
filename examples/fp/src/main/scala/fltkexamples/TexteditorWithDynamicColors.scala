// Ported from FLTK `examples/texteditor-with-dynamic-colors.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/texteditor-with-dynamic-colors.cxx
//   Copyright 2018 Greg Ercolano. Copyright 1998-2018 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/TexteditorWithDynamicColors.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}

import fltk.effect.*
import fltk.StyleTableEntry
import harness.{Check, Loop}

/** FLTK examples/texteditor-with-dynamic-colors.cxx: a text editor that
  * colors digits as they are typed, 0-4 green and 5-9 red, keeping a style
  * buffer in step with the text buffer.
  *
  * The text buffer's modify callback emits a snapshot of each change
  * (position, the inserted text, the deleted length); a [[Loop]] applies the
  * same change to the style buffer, with the styles a pure function of the
  * inserted text. Changes are applied in order, so the style buffer follows
  * even if several edits arrive before it catches up.
  *
  * As in the original, a replacement (inserting and deleting at once) only
  * resizes the style buffer: it inserts the new styles, then removes the
  * deleted length from the same position, so the new characters keep styles
  * of the old ones and aren't colored (the test shows it).
  */
object TexteditorWithDynamicColors extends harness.FpExample:
  def name    = "fltkexamples/texteditor_with_dynamic_colors"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/TexteditorWithDynamicColors.scala")

  // Style table for the respective styles
  private val stable = Seq(
    // FONT COLOR      FONT FACE    FONT SIZE
    // --------------- ------------ --------------
    StyleTableEntry(Color.Black, Font.Courier, 14),     // A - Black
    StyleTableEntry(Color.DarkGreen, Font.Courier, 14), // B - Green
    StyleTableEntry(Color.Red, Font.Courier, 14),       // C - Red
  )

  /** A change of the text buffer. Positions and counts are in bytes. */
  final case class Change(pos: Int, nInserted: Int, inserted: String, nDeleted: Int)

  /** SIMPLE EXAMPLE: color the digits 0-4 in green, 5-9 in red. */
  def style(c: Char): Char = if "01234".contains(c) then 'B' else if "56789".contains(c) then 'C' else 'A'

  /** The styles of inserted text, one per UTF-8 byte: a style buffer needs one
    * byte per text byte. The bytes of a non-ASCII character are never digits,
    * so they are all 'A' (the original's char_at per byte gives the same).
    */
  def stylesOf(inserted: String): String =
    inserted.getBytes(java.nio.charset.StandardCharsets.UTF_8).map(b => style((b & 0xff).toChar)).mkString

  /** The style buffer edit for a change: insert styles, or (deleting won't
    * affect our single char coloring) remove the deleted length; a
    * replacement does both, and its inserted text keeps plain styles.
    */
  def restyle(sbuff: fltk.TextBuffer, c: Change): Unit =
    if c.nInserted > 0 || c.nDeleted > 0 then
      if c.nDeleted > 0 then
        // Insert same number of chars into style buffer.. then delete the deleted ones
        if c.nInserted > 0 then sbuff.insert(c.pos, "A" * c.nInserted)
        sbuff.remove(c.pos, c.pos + c.nDeleted)
      else sbuff.insert(c.pos, stylesOf(c.inserted))

  final case class Ui(win: Window, editor: Widget[fltk.TextEditor], tbuff: fltk.TextBuffer, sbuff: fltk.TextBuffer, loop: Loop[Unit])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      tbuff   <- gui.owned(fltk.TextBuffer()) // text buffer
      sbuff   <- gui.owned(fltk.TextBuffer()) // style buffer
      changes <- Emitter[Change]
      _       <- Resource.make(gui.exec(tbuff.addModifyCallback { (pos, nInserted, nDeleted, _, _) =>
                   // the snapshot: the inserted text, read while it's there
                   changes.emit(Change(pos, nInserted, if nInserted > 0 then tbuff.textRange(pos, pos + nInserted).getOrElse("") else "", nDeleted))
                 }))(r => gui.exec(r.remove()))
      win     <- gui.window(720, 480, "Text Editor With Dynamic Coloring")
      editor  <- win.child {
                   val e = fltk.TextEditor(10, 10, 720 - 20, 480 - 20)
                   e.setBuffer(tbuff)
                   e.setHighlightData(sbuff, stable)
                   e
                 }
      _       <- Resource.eval(win.exec(_.resizable(editor.core)) >> win.show)
      loop    <- Loop((), changes.stream)((_, c) => gui.exec(restyle(sbuff, c)))
      // Initial text in editor.
      _       <- Resource.eval(loop.after(gui.exec(tbuff.text =
                   "In this editor, digits 0-4 are shown in green, 5-9 shown in red.\n" +
                   "So here's some numbers 0123456789.\n" +
                   "Coloring is handled automatically by the add_modify_callback().\n" +
                   "\n" +
                   "You can type here to test. ")))
    yield Ui(win, editor, tbuff, sbuff, loop)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def styles(s: String): String = s.map(style)
    def both = gui.exec((tbuff.text, sbuff.text))
    for
      b <- both
      _ <- Check(b._2 == styles(b._1), s"styles don't follow the text:\n${b._2}")
      _ <- Check(b._2.contains("BBBBBCCCCC"), "0123456789 not colored")
      // typing at the end, through the editor
      _ <- loop.after(editor.exec { e => e.insertPosition = tbuff.length; e.insert("a7 b2") })
      b <- both
      _ <- Check(b._2.endsWith("ACAAB") && b._2.length == b._1.length, s"typed: ${b._2.takeRight(5)}")
      // deleting keeps the style buffer the same length
      _ <- loop.after(gui.exec(tbuff.remove(tbuff.length - 2, tbuff.length)))
      b <- both
      _ <- Check(b._1.endsWith("a7 ") && b._2.endsWith("ACA"), s"after delete: ${b._2.takeRight(3)}")
      _ <- Check(b._2.length == b._1.length && b._2 == styles(b._1), s"after delete:\n${b._2}")
      // a replacement isn't colored (see above): "99" over "0123" keeps the styles of "23"
      at = b._1.indexOf("0123")
      _ <- loop.after(gui.exec(tbuff.replace(at, at + 4, "99")))
      _ <- gui.exec {
             assert(sbuff.length == tbuff.length, s"lengths ${sbuff.length} vs ${tbuff.length}")
             assert(sbuff.textRange(at, at + 2).contains("BB"), s"replaced styles ${sbuff.textRange(at, at + 2)}")
           }
      // a two-byte character gets two style bytes: the digit after it is still colored
      _ <- loop.after(editor.exec { e => e.insertPosition = tbuff.length; e.insert("é7") })
      _ <- gui.exec {
             assert(sbuff.length == tbuff.length, s"lengths ${sbuff.length} vs ${tbuff.length}")
             assert(sbuff.text.endsWith("AAC"), s"styles of é7: ${sbuff.text.takeRight(3)}")
           }
    yield ()
