// Ported from fltk-rs `fltk/examples/format_text.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/format_text.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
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
object FormatText:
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

  /** The fonts of the "Font" choice, in its items' order. */
  private val Fonts = Vector(Font.Courier, Font.Helvetica, Font.Times)

  def main(args: Array[String]): Unit =
    val style = Style()

    App.setScheme(Scheme.Gleam)
    val wind  = Window().withSize(500, 200).withLabel("Highlight")
    val vpack = Pack(4, 4, 492, 192)
    vpack.spacing = 4
    val textEditor = TextEditor().withSize(492, 163)

    val hpack = Pack(4, 4, 492, 25).withType(PackType.Horizontal.code)
    hpack.spacing = 8
    val font = Choice().withSize(130, 25)
    val choice = Choice().withSize(130, 25)
    val size = Spinner().withSize(60, 25)

    val color = Choice().withSize(100, 25)
    val btnClear = Button().withSize(40, 25).withLabel("X")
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
