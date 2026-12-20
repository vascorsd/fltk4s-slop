// Ported from fltk-rs `fltk/examples/format_text.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/format_text.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/FormatText.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.syntax.all.*
import fs2.concurrent.SignallingRef

import fltk.{PackType, StyleTableEntry, TextAttr, TextBuffer, WrapMode}
import fltk.effect.*
import harness.Check

/** fltk-rs examples/format_text.rs: a rich-text editor. A style buffer and a
  * compact style table follow the edits; the choices/spinner style the
  * selection.
  *
  * The styling is a pure function (`applyStyle`: table and style text in,
  * new ones out). FLTK needs the style buffer updated at the moment the text
  * changes, so the text buffer's modify callback stays a core hook that
  * applies it synchronously, and the table lives on the GUI thread
  * (`Styles`). The controls' callbacks, with the style and the selection
  * read when they run, are one stream of messages; so are the editor's
  * key/button releases, which show the cursor's style in the controls.
  *
  * Deviations: upstream looks the "Font" choice's label up with
  * `Font::by_name`, which finds no "Times" in FLTK's macOS font table
  * ("TimesNewRomanPSMT"), so Times gave Helvetica; here the labels map to
  * `Font.Courier`/`Helvetica`/`Times`. And to show the cursor's style it looks
  * the colour up without the "#" its items have, so the colour choice never
  * followed the cursor.
  */
object FormatText extends harness.FpExample:
  def name    = "rs/format_text"
  def mirrors = Some("examples/upstream/src/main/scala/rs/FormatText.scala")

  /** Applies `style` to the style text `styles` (one char per text char:
    * 'A' + its index in `table`), adding the style to the table if it's new;
    * unused styles are then removed to keep the table compact. Inserts
    * `insItems` chars at `pos`, else deletes `delItems` there, else restyles
    * `replStart` until `replEnd` (the original's precedence).
    */
  def applyStyle(
      table: Vector[StyleTableEntry],
      styles: String,
      pos: Option[Int],
      insItems: Option[Int],
      delItems: Option[Int],
      replStart: Option[Int],
      replEnd: Option[Int],
      style: StyleTableEntry
  ): (Vector[StyleTableEntry], String) =
    // get existent style or create new one
    val (t1, styleChar) =
      table.indexWhere(s => s.font == style.font && s.size == style.size && s.color == style.color && s.attr == style.attr) match
        case -1 => (table :+ style, (table.length + 65).toChar.toString)
        case i  => (table, (i + 65).toChar.toString)
    // insert, delete or replace char index style
    val s1 = insItems match
      case Some(n) if n > 0 => styles.patch(pos.get, styleChar * n, 0)
      case _ =>
        delItems match
          case Some(n) if n > 0 => styles.patch(pos.get, "", n)
          case _ =>
            replEnd match
              case Some(e) if e > 0 => styles.patch(replStart.get, styleChar * (e - replStart.get), e - replStart.get)
              case _                => styles
    // compact styles and reorganize the char index (as the original: swaps)
    val styleIndex = s1.map(_ - 65).distinct.sorted
    val t          = t1.toArray
    var s          = s1
    for (v, i) <- styleIndex.zipWithIndex do
      val tmp = t(i); t(i) = t(v); t(v) = tmp
      s = s.replace((v + 65).toChar, (i + 65).toChar)
    // remove unused indexes
    (t.toVector.take(styleIndex.length), s)

  /** The style table and the editor's style buffer. GUI thread only: the
    * modify callback updates them while the text changes.
    */
  final class Styles(val editor: fltk.TextEditor, val styleBuffer: TextBuffer):
    var table = Vector.empty[StyleTableEntry]
    def apply(pos: Option[Int], ins: Option[Int], del: Option[Int], rs: Option[Int], re: Option[Int], style: StyleTableEntry): Unit =
      val (t, s) = applyStyle(table, styleBuffer.text, pos, ins, del, rs, re, style)
      table = t
      if styleBuffer.text != s then styleBuffer.text = s
      editor.setHighlightData(styleBuffer, table.toList)

  /** The fonts of the "Font" choice, in its items' order. */
  val Fonts = Vector(Font.Courier, Font.Helvetica, Font.Times)

  /** The style controls. */
  final case class Controls(font: Widget[fltk.Choice], choice: Widget[fltk.Choice], size: Widget[fltk.Spinner],
      color: Widget[fltk.Choice], btnClear: Button):
    /** The style they show. GUI thread. */
    def style: StyleTableEntry =
      val attr = choice.core.value match
        case 0 => TextAttr.None
        case 1 => TextAttr.Underline
        case 2 => TextAttr.StrikeThrough
        case v => throw IllegalStateException(s"unreachable: $v")
      val c      = color.core
      val color0 = Color.fromHexString(c.text(c.value).get.trim)
      val font0  = Fonts(font.core.value)
      StyleTableEntry(color0, font0, size.core.value.toInt, attr, Color.Black)

  enum Msg:
    /** A control changed: restyle the selection, if any, with `style`. */
    case Restyle(selection: Option[(Int, Int)], style: StyleTableEntry)
    /** "X": clear the selection's style, or all of it. */
    case Clear(selection: Option[(Int, Int)])
    /** A key or mouse button was released: show the style at `pos`. */
    case Cursor(pos: Int)

  final case class Ui(
      win: Window,
      editor: Widget[fltk.TextEditor],
      buf: TextBuffer,
      styles: Styles,
      controls: Controls,
      handled: SignallingRef[IO, Int],
      failed: IO[Nothing]
  )

  private def handle(styles: Styles, c: Controls, buf: TextBuffer)(msg: Msg): IO[Unit] = c.font.gui.exec {
    msg match
      case Msg.Restyle(sel, style) =>
        sel.foreach((s, e) => styles(None, None, None, Some(s), Some(e), style))
      case Msg.Clear(sel) =>
        c.font.core.value = 0
        c.size.core.value = 18.0
        c.color.core.value = 0
        sel match
          case Some((s, e)) =>
            c.choice.core.value = 0
            styles(None, None, None, Some(s), Some(e), c.style)
          case None =>
            styles(None, None, None, Some(0), Some(buf.length),
              StyleTableEntry(Color.Black, Font.Courier, 16, TextAttr.None, Color.Black))
      case Msg.Cursor(i) =>
        // get the style from the current cursor position
        styles.editor.styleBuffer.foreach { buff =>
          buff.textRange(i, i + 1).filter(_.nonEmpty).foreach { t =>
            styles.table.lift(t.head - 65).foreach { st =>
              val (f, cl) = (c.font.core, c.color.core)
              f.findItem(st.font.name).foreach(f.setItem)
              c.size.core.value = st.size.toDouble
              val (r, g, b) = st.color.toRgb
              cl.findItem(f"#$r%02x$g%02x$b%02x").foreach(cl.setItem)
            }
          }
        }
  }

  def ui(gui: Gui): Resource[IO, Ui] =
    // The buffers outlive the window (a display uses its buffers until deleted).
    def buffer = Resource.make(gui.exec(TextBuffer()))(b => gui.exec(b.close()))
    for
      buf         <- buffer
      styleBuffer <- buffer
      _           <- Resource.eval(gui.setScheme(Scheme.Gleam))
      win         <- gui.window(fltk.Window().withSize(500, 200).withLabel("Highlight"))
      vpack       <- win.child { val p = fltk.Pack(4, 4, 492, 192); p.spacing = 4; p }
      editor      <- vpack.child(fltk.TextEditor().withSize(492, 163))
      hpack       <- vpack.child {
                       val p = fltk.Pack(4, 4, 492, 25).withType(PackType.Horizontal.code)
                       p.spacing = 8
                       p
                     }
      font        <- hpack.child(fltk.Choice().withSize(130, 25))
      choice      <- hpack.child(fltk.Choice().withSize(130, 25))
      size        <- hpack.child(fltk.Spinner().withSize(60, 25))
      color       <- hpack.child(fltk.Choice().withSize(100, 25))
      btnClear    <- hpack.child(fltk.Button().withSize(40, 25).withLabel("X"))
      _           <- Resource.eval(win.show)
      controls     = Controls(font, choice, size, color, btnClear)
      styles      <- Resource.eval(gui.exec {
                       editor.core.wrapMode(WrapMode.AtBounds, 0)
                       editor.core.setBuffer(buf)
                       val f = font.core
                       f.addChoice("Courier|Helvetica|Times"); f.value = 0; f.tooltip = "Font"
                       val ch = choice.core
                       ch.addChoice("Normal|Underline|Strike"); ch.value = 0
                       val s = size.core
                       s.value = 18.0; s.step = 1.0; s.setRange(12.0, 28.0); s.tooltip = "Size"
                       val c = color.core
                       c.tooltip = "Color"
                       c.addChoice("#000000|#ff0000|#00ff00|#0000ff|#ffff00|#00ffff")
                       c.value = 0
                       btnClear.core.labelColor = Color.Red
                       btnClear.core.tooltip = "Clear style"
                       // set colors
                       for item <- c.items; lbl <- item.label do item.labelColor = Color.fromHexString(lbl.trim)
                       val styles = Styles(editor.core, styleBuffer)
                       // typing: style the new text with the controls' style, as it changes
                       buf.addModifyCallback { (pos, insItems, delItems, _, _) =>
                         if insItems > 0 || delItems > 0 then
                           val st = controls.style
                           styles(Some(pos), Some(insItems), Some(delItems), None, None, st)
                       }
                       styles
                     })
      sel          = () => buf.selectionPosition
      restyles    <- List(color, choice, font).map(_.subscribeCallbacks(_ => Msg.Restyle(sel(), controls.style)))
                       .appended(size.subscribeCallbacks(_ => Msg.Restyle(sel(), controls.style)))
                       .sequence
      clears      <- btnClear.subscribeCallbacks(_ => Msg.Clear(sel()))
      cursors     <- editor.subscribeEventsWith(e =>
                       Option.when(e.event == Event.KeyUp || e.event == Event.Released)(Msg.Cursor(editor.core.insertPosition)))
      handled     <- Resource.eval(SignallingRef[IO].of(0))
      failed      <- harness.Logic(
                       (clears :: cursors.unNone :: restyles).reduce(_ merge _)
                         .foreach(m => handle(styles, controls, buf)(m) >> handled.update(_ + 1)).compile.drain)
    yield Ui(win, editor, buf, styles, controls, handled, failed)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    import controls.*
    /** Runs `action` (one message) and waits until it's handled. */
    def after(action: IO[Unit]): IO[Unit] =
      handled.get.flatMap(n => action >> IO.race(handled.waitUntil(_ > n), failed).void)
    def state = gui.exec((editor.core.styleBuffer.map(_.text), styles.table))
    for
      // typing: the modify callback styles the new text with the current style (synchronously)
      st <- gui.exec { buf.insert(0, "abc"); (editor.core.styleBuffer.map(_.text), styles.table) }
      _  <- Check(st._1.contains("AAA"), s"styles ${st._1}")
      _  <- Check(st._2.length == 1 && st._2(0).size == 18 && st._2(0).color == Color.Black, s"table ${st._2}")
      // red for the selected first char: a second style
      _  <- after(color.exec { c => buf.select(0, 1); c.value = 1; c.doCallback() })
      st <- state
      _  <- Check(st._1.contains("BAA"), s"styles ${st._1}")
      _  <- Check(st._2.length == 2 && st._2(1).color == Color.fromHex(0xff0000), s"table ${st._2}")
      // Times for it: the label maps to Font.Times
      _  <- after(font.exec { f => f.value = 2; f.doCallback() })
      st <- state
      s0  = st._1.map(t => st._2(t(0) - 65))
      _  <- Check(s0.exists(s => s.font == Font.Times && s.color == Color.fromHex(0xff0000)), s"styles ${st._1}, table ${st._2}")
      // the controls follow the cursor: a key released on the first char shows its style
      at <- editor.exec { e =>
              font.core.value = 0
              color.core.value = 0
              val at = e.insertPosition
              e.insertPosition = 0
              at
            }
      _  <- after(editor.exec(_.handleEvent(Event.KeyUp)).void)
      fc <- gui.exec((font.core.value, color.core.value))
      _  <- Check(fc == (2, 1), s"font ${fc._1}, color ${fc._2}")
      _  <- editor.exec { e =>
              e.insertPosition = at
              font.core.value = 0
              color.core.value = 0
            }
      // underline the rest
      _  <- after(choice.exec { c => buf.select(1, 3); c.value = 1; c.doCallback() })
      st <- state
      _  <- Check(st._1.contains("ABB"), s"styles ${st._1}") // "BCC", renumbered
      // the old style A is gone: the table stays compact
      _  <- Check(st._2.length == 2, s"table ${st._2}")
      _  <- Check(st._2(1).attr == TextAttr.Underline, s"table ${st._2}")
      // "X" without a selection: one plain style for everything
      _  <- after(btnClear.exec { b => buf.unselect(); b.doCallback() })
      st <- state
      _  <- Check(st._1.contains("AAA"), s"styles ${st._1}")
      _  <- Check(st._2.toList == List(StyleTableEntry(Color.Black, Font.Courier, 16, TextAttr.None, Color.Black)),
              s"table ${st._2}")
    yield ()
