// Ported from cfltk `examples/counter.c`
//   https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/examples/counter.c
//   Copyright (c) 2019 Mohammed Alyousef. MIT: examples/upstream/licenses/cfltk-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package cfltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.*

/** cfltk examples/counter.c ("Flutter-like"): Flex layout, a custom-drawn
  * shadow under the app bar, and a counter button.
  */
object Counter extends harness.Example:
  def source = harness.Source.cfltk("examples/counter.c")

  private val Blue    = 0x42a5f500
  private val SelBlue = 0x3f51b500
  private val Gray    = 0x75757500
  private val Width   = 600
  private val Height  = 400

  private var count: Ptr[Fl_Box]  = null
  private var but: Ptr[Fl_Button] = null

  // the button's callback
  private val cb: Fl_Callback = CFuncPtr2.fromScalaFunction { (_: Ptr[Fl_Widget], data: Ptr[Byte]) =>
    val cnt = data.asInstanceOf[Ptr[Fl_Box]]
    val v   = fromCString(frame.Fl_Box_label(cnt)).trim.toInt + 1
    Zone(frame.Fl_Box_set_label(cnt, toCString(v.toString))) // set_label copies
  }

  // the bar's custom drawn shadow
  private val drawShadow: custom_draw_callback = CFuncPtr2.fromScalaFunction { (w: Ptr[Fl_Widget], _: Ptr[Byte]) =>
    draw.Fl_set_color_rgb(211.toUByte, 211.toUByte, 211.toUByte)
    draw.Fl_rectf(0, widget.Fl_Widget_height(w), widget.Fl_Widget_width(w), 3)
  }

  def run(): Unit =
    import fltk.{Align, BoxType, Color, Font}
    fl.Fl_init_all() // init all styles
    val w   = window.Fl_Window_new(100, 100, Width, Height, c"Flutter-like")
    val col = group.Fl_Flex_new(0, 0, Width, Height, null)
    val bar = frame.Fl_Box_new(0, 0, 0, 0, c"  FLTK App!")
    group.Fl_Flex_set_size(col, bar.asInstanceOf[Ptr[Fl_Widget]], 60)
    frame.Fl_Box_set_align(bar, (Align.Left | Align.Inside).code)
    val text = frame.Fl_Box_new(0, 0, 0, 0, c"You have pushed the button this many times:")
    frame.Fl_Box_set_align(text, (Align.Bottom | Align.Inside).code)
    count = frame.Fl_Box_new(0, 0, 0, 0, c"0")
    frame.Fl_Box_set_align(count, (Align.Top | Align.Inside).code)
    val row = group.Fl_Flex_new(0, 0, 0, 0, null)
    group.Fl_Flex_set_type(row, 1) // row
    group.Fl_Flex_set_size(col, row.asInstanceOf[Ptr[Fl_Widget]], 60)
    frame.Fl_Box_new(0, 0, 0, 0, null)
    but = button.Fl_Button_new(Width - 100, Height - 100, 60, 60, c"@+6plus")
    group.Fl_Flex_set_size(row, but.asInstanceOf[Ptr[Fl_Widget]], 60)
    val spacing1 = frame.Fl_Box_new(0, 0, 0, 0, null)
    group.Fl_Flex_set_size(row, spacing1.asInstanceOf[Ptr[Fl_Widget]], 20)
    group.Fl_Flex_end(row)
    val spacing2 = frame.Fl_Box_new(0, 0, 0, 0, null)
    group.Fl_Flex_set_size(col, spacing2.asInstanceOf[Ptr[Fl_Widget]], 20)
    group.Fl_Flex_end(col)
    window.Fl_Window_end(w)
    window.Fl_Window_resizable(w, w.asInstanceOf[Ptr[Byte]])
    window.Fl_Window_show(w)

    fl.Fl_background(255.toUByte, 255.toUByte, 255.toUByte)
    fl.Fl_set_visible_focus(0)

    frame.Fl_Box_set_box(bar, BoxType.FlatBox.code)
    frame.Fl_Box_set_label_size(bar, 22)
    frame.Fl_Box_set_label_color(bar, Color.White.code.toUInt)
    frame.Fl_Box_set_color(bar, Blue.toUInt)
    frame.Fl_Box_draw(bar, drawShadow, null)

    frame.Fl_Box_set_label_size(text, 18)
    frame.Fl_Box_set_label_font(text, Font.Times.code)

    frame.Fl_Box_set_label_size(count, 36)
    frame.Fl_Box_set_label_color(count, Gray.toUInt)

    button.Fl_Button_set_color(but, Blue.toUInt)
    button.Fl_Button_set_selection_color(but, SelBlue.toUInt)
    button.Fl_Button_set_label_color(but, Color.White.code.toUInt)
    button.Fl_Button_set_box(but, BoxType.OFlatBox.code)
    button.Fl_Button_set_callback(but, cb, count.asInstanceOf[Ptr[Byte]])
    fl.Fl_run()

  override def selfTest(): Unit =
    for _ <- 1 to 3 do button.Fl_Button_do_callback(but)
    val l = fromCString(frame.Fl_Box_label(count))
    assert(l == "3", s"count is '$l'")
