// Ported from fltk-rs `fltk/examples/format_text.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/format_text.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.collection.mutable.ArrayBuffer

import fltk.*

/** fltk-rs examples/format_text.rs: a rich-text editor. A style buffer and a
  * compact style table follow the edits; the choices/spinner style the
  * selection.
  *
  * Deviations: upstream looks the "Font" choice's label up with
  * `Font::by_name`, which finds no "Times" in FLTK's macOS font table
  * ("TimesNewRomanPSMT"), so Times gave Helvetica; here the labels map to
  * `Font.Courier`/`Helvetica`/`Times`. And to show the cursor's style it looks
  * the colour up without the "#" its items have, so the colour choice never
  * followed the cursor.
  */
object FormatText extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/format_text.rs")

  final class Style:
    val styleTable = ArrayBuffer.empty[StyleTableEntry]

    /** Applies the style to the text editor, creating it if it doesn't exist.
      * Unused styles are removed from the table to keep it compact.
      */
    def applyStyle(
        pos: Option[Int],
        insItems: Option[Int],
        delItems: Option[Int],
        replStart: Option[Int],
        replEnd: Option[Int],
        font: Font,
        size: Int,
        color: Color,
        attr: TextAttr,
        textEditor: TextEditor
    ): Unit =
      val styleBuffer = textEditor.styleBuffer.getOrElse(TextBuffer())

      // get existent style or create new one
      val styleChar =
        styleTable.indexWhere(s => s.font == font && s.size == size && s.color == color && s.attr == attr) match
          case -1 =>
            styleTable += StyleTableEntry(color, font, size, attr, Color.Black)
            (styleTable.length + 64).toChar.toString
          case i => (i + 65).toChar.toString

      // insert, delete or replace char index style to the style_buffer
      insItems match
        case Some(n) if n > 0 => styleBuffer.insert(pos.get, styleChar * n) // insert items with style
        case _ =>
          delItems match
            case Some(n) if n > 0 => styleBuffer.remove(pos.get, pos.get + n) // delete items with style
            case _ =>
              replEnd match
                case Some(n) if n > 0 => // replace items style
                  styleBuffer.replace(replStart.get, replEnd.get, styleChar * (replEnd.get - replStart.get))
                case _ => ()

      // compact styles on the buffer and reorganize the char index on the style_buffer
      val styleIndex = styleBuffer.text.map(_ - 65).distinct.sorted
      for (v, i) <- styleIndex.zipWithIndex do
        val tmp = styleTable(i); styleTable(i) = styleTable(v); styleTable(v) = tmp
        styleBuffer.text = styleBuffer.text.replace((v + 65).toChar, (i + 65).toChar)

      // remove unused indexes
      styleTable.dropRightInPlace(styleTable.length - styleIndex.length)
      textEditor.setHighlightData(styleBuffer, styleTable.toList)
      // uncomment this line to see that the style_table is compact
      // println(s"total styles: ${styleTable.length}")

  private var textEditor: TextEditor = null
  private var style: Style           = null
  private var font, choice, color: Choice = null
  private var size: Spinner          = null
  private var btnClear: Button       = null

  /** The fonts of the "Font" choice, in its items' order. */
  private val Fonts = Vector(Font.Courier, Font.Helvetica, Font.Times)

  def run(): Unit =
    style = Style()

    App.setScheme(Scheme.Gleam)
    val wind  = Window().withSize(500, 200).withLabel("Highlight")
    val vpack = Pack(4, 4, 492, 192)
    vpack.spacing = 4
    textEditor = TextEditor().withSize(492, 163)

    val hpack = Pack(4, 4, 492, 25).withType(PackType.Horizontal.code)
    hpack.spacing = 8
    font = Choice().withSize(130, 25)
    choice = Choice().withSize(130, 25)
    size = Spinner().withSize(60, 25)

    color = Choice().withSize(100, 25)
    btnClear = Button().withSize(40, 25).withLabel("X")
    hpack.end()

    vpack.end()
    wind.end()
    wind.show()

    textEditor.wrapMode(WrapMode.AtBounds, 0)
    textEditor.setBuffer(TextBuffer())

    font.addChoice("Courier|Helvetica|Times")
    font.value = 0
    font.tooltip = "Font"

    choice.addChoice("Normal|Underline|Strike")
    choice.value = 0

    size.value = 18.0
    size.step = 1.0
    size.setRange(12.0, 28.0)
    size.tooltip = "Size"

    color.tooltip = "Color"
    color.addChoice("#000000|#ff0000|#00ff00|#0000ff|#ffff00|#00ffff")
    color.value = 0

    btnClear.labelColor = Color.Red
    btnClear.tooltip = "Clear style"

    // set colors
    for item <- color.items; lbl <- item.label do item.labelColor = Color.fromHexString(lbl.trim)

    def selectedColor = Color.fromHexString(color.text(color.value).get.trim)
    def selectedFont  = Fonts(font.value)

    textEditor.buffer.get.addModifyCallback { (pos, insItems, delItems, _, _) =>
      val attr =
        if choice.value == 1 then TextAttr.Underline
        else if choice.value == 2 then TextAttr.StrikeThrough
        else TextAttr.None
      if insItems > 0 || delItems > 0 then
        style.applyStyle(Some(pos), Some(insItems), Some(delItems), None, None,
          selectedFont, size.value.toInt, selectedColor, attr, textEditor)
    }

    color.setCallback { _ =>
      val attr = choice.value match
        case 0 => TextAttr.None
        case 1 => TextAttr.Underline
        case 2 => TextAttr.StrikeThrough
        case v => throw IllegalStateException(s"unreachable: $v")
      textEditor.buffer.foreach { buf =>
        buf.selectionPosition.foreach { (s, e) =>
          style.applyStyle(None, None, None, Some(s), Some(e),
            selectedFont, size.value.toInt, selectedColor, attr, textEditor)
        }
      }
    }

    // get the style from the current cursor position
    textEditor.handle { (te, e) =>
      e match
        case Event.KeyUp | Event.Released =>
          te.styleBuffer.foreach { buff =>
            val i = te.insertPosition
            buff.textRange(i, i + 1).filter(_.nonEmpty).foreach { t =>
              style.styleTable.lift(t.head - 65).foreach { st =>
                font.findItem(st.font.name).foreach(font.setItem)
                size.value = st.size.toDouble
                val (r, g, b) = st.color.toRgb
                color.findItem(f"#$r%02x$g%02x$b%02x").foreach(color.setItem)
              }
            }
          }
          true
        case _ => false
    }

    choice.setCallback(_ => color.doCallback())
    font.setCallback(_ => color.doCallback())
    size.setCallback(_ => color.doCallback())

    // clear style of the current selection or, if no text is selected, clear all text style
    btnClear.setCallback { _ =>
      textEditor.buffer.get.selectionPosition match
        case Some(_) =>
          font.value = 0
          size.value = 18.0
          color.value = 0
          choice.value = 0
          color.doCallback()
        case None =>
          font.value = 0
          size.value = 18.0
          color.value = 0
          style.applyStyle(None, None, None, Some(0), Some(textEditor.buffer.get.length),
            Font.Courier, 16, Color.Black, TextAttr.None, textEditor)
    }

    App.run()

  override def selfTest(): Unit =
    val buf = textEditor.buffer.get
    // typing: the modify callback styles the new text with the current style
    buf.insert(0, "abc")
    def styles = textEditor.styleBuffer.map(_.text)
    assert(styles.contains("AAA"), s"styles $styles")
    assert(style.styleTable.length == 1 && style.styleTable(0).size == 18 && style.styleTable(0).color == Color.Black,
      s"table ${style.styleTable}")
    // red for the selected first char: a second style
    buf.select(0, 1)
    color.value = 1
    color.doCallback()
    assert(styles.contains("BAA"), s"styles $styles")
    assert(style.styleTable.length == 2 && style.styleTable(1).color == Color.fromHex(0xff0000), s"table ${style.styleTable}")
    // Times for it: the label maps to Font.Times
    font.value = 2
    font.doCallback() // -> color's callback
    def styleAt(i: Int) = style.styleTable(textEditor.styleBuffer.get.text(i) - 65)
    assert(styleAt(0).font == Font.Times && styleAt(0).color == Color.fromHex(0xff0000), s"table ${style.styleTable}")
    // the controls follow the cursor: a key released on the first char shows its style
    font.value = 0
    color.value = 0
    val at = textEditor.insertPosition
    textEditor.insertPosition = 0
    textEditor.handleEvent(Event.KeyUp)
    assert(font.value == 2 && color.value == 1, s"font ${font.value}, color ${color.value}")
    textEditor.insertPosition = at
    font.value = 0
    color.value = 0
    // underline the rest
    buf.select(1, 3)
    choice.value = 1
    choice.doCallback() // -> color's callback
    assert(styles.contains("ABB"), s"styles $styles") // "BCC", renumbered
    // the old style A is gone: the table stays compact
    assert(style.styleTable.length == 2, s"table ${style.styleTable}")
    assert(style.styleTable(1).attr == TextAttr.Underline)
    // "X" without a selection: one plain style for everything
    buf.unselect()
    btnClear.doCallback()
    assert(styles.contains("AAA"), s"styles $styles")
    assert(style.styleTable.toList == List(StyleTableEntry(Color.Black, Font.Courier, 16, TextAttr.None, Color.Black)),
      s"table ${style.styleTable}")
