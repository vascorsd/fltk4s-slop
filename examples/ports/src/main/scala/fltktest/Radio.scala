// Ported from FLTK `test/radio.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/radio.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/radio.fl: every kind of button, two groups of radio buttons,
  * and a box showing the label, value and changed flag of the button whose
  * callback ran last.
  */
object Radio:
  def main(args: Array[String]): Unit =
    val window = DoubleWindow(369, 214, "")
    var cbInfo: MultilineOutput = null

    def buttonCb(b: Widget & ButtonExt): Unit =
      val msg = s"Label: '${b.label}'\nValue: ${if b.value then 1 else 0}\nChanged: ${if b.changed then 1 else 0}"
      cbInfo.value = msg
      cbInfo.redraw()
      println(msg)

    def withCb[B <: Widget & ButtonExt](b: B, tooltip: String): B =
      b.tooltip = tooltip
      b.setCallback(x => buttonCb(x))
      b

    val a1 = withCb(Button(20, 10, 160, 30, "&Fl_Button A1"), "Normal button (callback called only when released)")
    a1.labelSize = 13
    val a2 = withCb(Button(20, 44, 160, 30, "Fl_Button &A2"), "Normal button with callback called when changed (push and released)")
    a2.labelSize = 13
    a2.when = CallbackTrigger.Changed // when 1
    withCb(ReturnButton(20, 78, 160, 30, "Fl_Return_Button &B"), "Button with Return key as default shortcut").labelSize = 13
    withCb(LightButton(20, 113, 160, 30, "Fl_Light_Button &C"), "Button with toggle state and a visual indicator of the current state").labelSize = 13
    val d = withCb(CheckButton(20, 148, 160, 30, "Fl_Check_Button &D"), "Check button with toggle state")
    d.downBox = BoxType.DownBox
    d.labelSize = 13
    val e = withCb(RoundButton(20, 178, 160, 30, "Fl_Round_Button &E"), "Round Button with toggle state")
    e.downBox = BoxType.RoundDownBox
    e.labelSize = 13

    val radios = Group(190, 10, 70, 120)
    radios.box = BoxType.ThinUpFrame
    for i <- 1 to 4 do
      val r = withCb(RoundButton(190, 10 + 30 * (i - 1), 70, 30, s"radio &$i").withType(ButtonType.Radio.code),
        "Radio button, only one button is set at a time, in the corresponding group.")
      r.downBox = BoxType.RoundDownBox
    radios.end()

    val custom = Group(270, 10, 90, 120)
    custom.box = BoxType.ThinUpBox
    for i <- 0 until 4 do
      val b = Button(280, 20 + 25 * i, 20, 20, "radio").withType(ButtonType.Radio.code)
      b.tooltip = "Custom look button, only one button is set at a time, in the corresponding group."
      b.selectionColor = Color(1)
      b.align = Align.Right // align 8
    custom.end()

    cbInfo = MultilineOutput(190, 148, 170, 62, "callback:")
    cbInfo.align = Align.Top | Align.Left | Align.Wrap // align 133
    cbInfo.textSize = 12
    window.end()
    window.show()
    App.run()
