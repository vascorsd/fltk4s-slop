// Ported from FLTK `test/valuators.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/valuators.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.collection.mutable
import scala.scalanative.libc.stdio
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.*

/** FLTK test/valuators.fl: every valuator class with its types (sliders,
  * value sliders, value input and output, scrollbars, adjusters, counters,
  * spinners, dials, rollers), each logging its value to a terminal.
  *
  * FLUID's user data (the name logged) is kept in [[names]]; as in the
  * original, the value output's is on its group, so it logs "???".
  */
object Valuators:
  var tty: Terminal = null
  /** The user data FLUID gives each widget. */
  val names = mutable.Map.empty[Widget, String]

  /** C's `%g` (the original logs with printf; Java's %g differs). */
  def g(d: Double): String = Zone {
    val buf = alloc[CChar](64)
    stdio.snprintf(buf, 64.toCSize, c"%g", d)
    fromCString(buf)
  }

  private def log(o: Widget, value: Double): Unit =
    val name = names.getOrElse(o, "???")
    tty.append(s"callback(): $name value() = \u001b[1m${g(value)}\u001b[0m\n")

  def callback(o: Widget & ValuatorExt): Unit = log(o, o.value)
  // Spinner doesn't derive from Fl_Valuator..
  def callbackSpinner(o: Spinner): Unit = log(o, o.value)

  /** FLUID's per-widget settings: user data, callback, tooltip, label size 8. */
  private def valuator[W <: Widget & ValuatorExt](o: W, userData: String | Null, tooltip: String | Null = null): W =
    if userData != null then names(o) = userData
    o.setCallback(callback)
    if tooltip != null then o.tooltip = tooltip
    o.labelSize = 8
    o

  /** A labelled group (engraved box, bold label) holding what `body` creates. */
  private def inGroup(x: Int, y: Int, w: Int, h: Int, label: String, align: Align = Align.Top | Align.Inside)(body: => Unit): Group =
    val g = Group(x, y, w, h, label)
    g.box = BoxType.EngravedBox
    g.labelFont = Font.HelveticaBold
    g.align = align
    body
    g.end()
    g

  /** `selection_color 1`: FL_RED. */
  private def red[W <: Widget](o: W): W = { o.selectionColor = Color(1); o }

  def main(args: Array[String]): Unit =
    val w = DoubleWindow(580, 640, "Valuator classes, showing values for type()")
    w.color = Color(43)
    w.selectionColor = Color(43)

    inGroup(10, 10, 280, 210, "Fl_Slider") {
      red(valuator(Slider(30, 45, 20, 145, "0"), "Fl_Slider FL_VERT_SLIDER", "Vertical Slider")).align = Align.Top
      red(valuator(Slider(70, 55, 20, 145, "FL_VERT_FILL_SLIDER").withType(SliderType.VerticalFill.code), "Fl_Slider FL_VERT_FILL_SLIDER"))
      val vns = red(valuator(Slider(105, 45, 20, 145, "FL_VERT_NICE_SLIDER").withType(SliderType.VerticalNice.code), "Fl_Slider FL_VERT_NICE_SLIDER"))
      vns.box = BoxType.FlatBox; vns.color = Color(10); vns.align = Align.Top
      red(valuator(Slider(140, 80, 130, 20, "FL_HORIZONTAL").withType(SliderType.Horizontal.code), "Fl_Slider FL_HORIZONTAL"))
      red(valuator(Slider(140, 120, 130, 20, "FL_HOR_FILL_SLIDER").withType(SliderType.HorizontalFill.code), "Fl_Slider FL_HOR_FILL_SLIDER"))
      val hns = red(valuator(Slider(140, 160, 130, 20, "FL_HOR_NICE_SLIDER").withType(SliderType.HorizontalNice.code), "Fl_Slider FL_HOR_NICE_SLIDER"))
      hns.box = BoxType.FlatBox; hns.color = Color(10)
    }

    inGroup(10, 230, 280, 210, "Fl_Value_Slider") {
      red(valuator(ValueSlider(30, 260, 30, 145, "0"), "FL_VERT_SLIDER", "Value Slider")).align = Align.Top
      red(valuator(ValueSlider(70, 275, 30, 140, "FL_VERT_FILL_SLIDER").withType(SliderType.VerticalFill.code), "Fl_Value_Slider FL_VERT_FILL_SLIDER"))
      val vvns = red(valuator(ValueSlider(110, 260, 20, 145, "FL_VERT_NICE_SLIDER").withType(SliderType.VerticalNice.code), "Fl_Value_Slider FL_VERT_NICE_SLIDER"))
      vvns.box = BoxType.FlatBox; vvns.color = Color(10); vvns.align = Align.Top
      red(valuator(ValueSlider(140, 290, 130, 20, "FL_HOR_SLIDER").withType(SliderType.Horizontal.code), "Fl_Value_Slider FL_HOR_SLIDER"))
      red(valuator(ValueSlider(140, 330, 130, 20, "FL_HOR_FILL_SLIDER").withType(SliderType.HorizontalFill.code), "Fl_Value_Slider FL_HOR_FILL_SLIDER"))
      val vhns = red(valuator(ValueSlider(140, 370, 130, 20, "FL_HOR_NICE_SLIDER").withType(SliderType.HorizontalNice.code), "Fl_Value_Slider FL_HOR_NICE_SLIDER"))
      vhns.box = BoxType.FlatBox; vhns.color = Color(10)
    }

    inGroup(10, 450, 135, 50, "Fl_Value_Input") {
      val vi = valuator(ValueInput(30, 470, 105, 25, "0"), "Fl_Value_Input", "Value Input")
      vi.maximum = 100; vi.step = 0.1
    }

    inGroup(155, 450, 135, 50, "Fl_Value_Output") { // user_data {"Fl_Value_Output"}: on the group
      val vo = valuator(ValueOutput(170, 470, 105, 25, "0"), null, "Value Output")
      vo.maximum = 100; vo.step = 0.1
    }

    inGroup(300, 10, 130, 120, "   Fl_Scrollbar", Align.Top | Align.Left | Align.Inside) {
      val hsb = valuator(Scrollbar(305, 55, 95, 20, "FL_HORIZONTAL").withType(ScrollbarType.Horizontal.code), "Fl_Scrollbar FL_HORIZONTAL", "Horizontal Scrollbar")
      hsb.maximum = 100; hsb.value = 20
      val vsb = valuator(Scrollbar(405, 30, 20, 90, "FL_VERTICAL (0) ->"), "Fl_Scrollbar FL_VERTICAL", "Vertical Scrollbar")
      vsb.align = Align.Top | Align.Left | Align.Right
      vsb.maximum = 100; vsb.value = 20
    }

    inGroup(440, 10, 130, 120, "Fl_Adjuster") {
      valuator(Adjuster(450, 60, 75, 25, "w()>h()"), "Fl_Adjuster w()>h()", "Horizontal Adjuster")
      valuator(Adjuster(530, 35, 25, 75, "w()<h()"), "Fl_Adjuster w()<h()", "Vertical Adjuster")
    }

    inGroup(300, 140, 130, 120, "Fl_Counter") {
      valuator(Counter(310, 175, 110, 25, "0"), "Fl_Counter", "Standard Counter")
      valuator(Counter(310, 215, 110, 25, "FL_SIMPLE_COUNTER").withType(CounterType.Simple.code), "Fl_Counter FL_SIMPLE_COUNTER", "Simple Counter")
    }

    inGroup(440, 140, 130, 120, "Fl_Spinner") {
      def spinner(o: Spinner, userData: String): Spinner =
        names(o) = userData
        o.setCallback(callbackSpinner)
        o.labelSize = 8
        o.align = Align.Bottom
        o
      val si = spinner(Spinner(465, 176, 80, 24, "FL_INT_INPUT"), "Fl_Spinner FL_INT_INPUT")
      si.minimum = -30; si.maximum = 30; si.step = 2; si.value = 5
      val sf = spinner(Spinner(465, 216, 80, 24, "FL_FLOAT_INPUT").withType(1 /* FL_FLOAT_INPUT */), "Fl_Spinner FL_FLOAT_INPUT")
      sf.minimum = 0; sf.maximum = 1; sf.step = 0.01; sf.value = 0.05
      sf.wrap = false // disable wrap mode
    }

    inGroup(300, 270, 270, 105, "Fl_Dial") {
      val d0 = red(valuator(Dial(320, 295, 65, 65, "0"), "Fl_Dial", "Standard Dial"))
      d0.color = Color(10); d0.value = 0.5
      d0.setAngles(0, 315)
      val d1 = red(valuator(Dial(400, 295, 65, 65, "FL_LINE_DIAL").withType(DialType.Line.code), "Fl_Dial FL_LINE_DIAL", "Line Dial"))
      d1.color = Color(10); d1.value = 0.5
      val d2 = red(valuator(Dial(480, 295, 65, 65, "FL_FILL_DIAL").withType(DialType.Fill.code), "Fl_Dial FL_FILL_DIAL", "Fill Dial"))
      d2.color = Color(10); d2.value = 1
      d2.setAngles(0, 360)
    }

    inGroup(300, 385, 150, 115, "Fl_Roller") {
      valuator(Roller(315, 390, 20, 95, "0"), "Fl_Roller FL_VERTICAL", "Vertical Roller")
      valuator(Roller(345, 430, 90, 20, "FL_HORIZONTAL").withType(1 /* FL_HORIZONTAL */), "Fl_Roller FL_HORIZONTAL", "Horizontal Roller")
    }

    val note = Frame(460, 385, 110, 115, "Some widgets have color(FL_GREEN) and color2(FL_RED) to show the areas these effect.")
    note.box = BoxType.BorderFrame
    note.color = Color(0); note.selectionColor = Color(0)
    note.labelSize = 11
    note.align = Align.Wrap

    tty = Terminal(10, 513, 560, 117)
    tty.ansi = true
    w.end()
    w.show()
    App.run()
