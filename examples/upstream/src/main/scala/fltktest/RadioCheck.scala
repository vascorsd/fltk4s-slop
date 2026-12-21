package fltktest

import fltk.*
import harness.Find

/** Checks [[Radio]] from outside: a click on a button with the callback
  * shows its label, value and changed flag; the radio buttons of a group
  * exclude each other; the custom-look radio buttons have no callback.
  */
object RadioCheck extends harness.Example:
  def source = harness.Source.fltk("test/radio.fl")
  def run(): Unit = Find.keepingOutput(_root_.fltktest.Radio.main(Array.empty))

  override def selfTest(): Unit =
    val info = Find.all[MultilineOutput].head
    def shown(label: String, value: Int, changed: Int) = s"Label: '$label'\nValue: $value\nChanged: $changed"
    def press(label: String): Unit = Find.press(Find.labelled[ButtonExt](label))
    // A normal button is back up when its callback runs, and marked changed
    // (Fl_Button::handle, FL_RELEASE).
    press("&Fl_Button A1")
    assert(info.value == shown("&Fl_Button A1", 0, 1), info.value)
    press("Fl_Light_Button &C")
    assert(info.value == shown("Fl_Light_Button &C", 1, 1), info.value)
    press("Fl_Light_Button &C")
    assert(info.value == shown("Fl_Light_Button &C", 0, 1), info.value)
    val radios = (1 to 4).map(i => Find.labelled[RoundButton](s"radio &$i"))
    press("radio &2")
    assert(info.value == shown("radio &2", 1, 1), info.value)
    press("radio &4")
    assert(radios.map(_.value) == Seq(false, false, false, true), s"radios: ${radios.map(_.value)}")
    // The custom ones: exclusive too, and no callback.
    val custom = Find.all[Button].filter(_.label == "radio")
    assert(custom.size == 4, s"${custom.size} custom radios")
    Find.press(custom(1))
    Find.press(custom(2))
    assert(custom.map(_.value) == Seq(false, false, true, false), s"custom: ${custom.map(_.value)}")
    assert(info.value == shown("radio &4", 1, 1), s"a custom radio called back: ${info.value}")
    // Each callback also printed its message.
    assert(Find.printed.mkString("\n") == List(shown("&Fl_Button A1", 0, 1), shown("Fl_Light_Button &C", 1, 1),
      shown("Fl_Light_Button &C", 0, 1), shown("radio &2", 1, 1), shown("radio &4", 1, 1)).mkString("\n"),
      s"printed: ${Find.printed}")
    press("Fl_Check_Button &D")
