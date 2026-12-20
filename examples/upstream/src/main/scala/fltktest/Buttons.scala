// Ported from FLTK `test/buttons.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/buttons.cxx
//   Copyright 1998-2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/buttons.cxx: one of each button class (plain, return, repeat,
  * round, light, check), a compact keypad group and a scheme chooser.
  */
object Buttons extends harness.Example:
  def source = harness.Source.fltk("test/buttons.cxx")

  private var window: Window     = null
  private var all: Seq[ButtonExt] = Nil
  private var kp: Array[fltk.Button] = null
  private var schemeChoice: Choice = null

  def run(): Unit =
    window = Window(420, 170, "buttons")
    val b1 = fltk.Button(10, 10, 130, 30, "Fl_Button")
    b1.tooltip = "Fl_Button"
    val b2 = ReturnButton(150, 10, 160, 30, "Fl_Return_Button")
    b2.tooltip = "Fl_Return_Button"
    val b3 = RepeatButton(10, 50, 130, 30, "Fl_Repeat_Button")
    b3.tooltip = "Fl_Repeat_Button"
    val b4 = RoundButton(150, 50, 160, 30, "Fl_Round_Button")
    b4.tooltip = "Fl_Round_Button"
    val b5 = LightButton(10, 90, 130, 30, "Fl_Light_Button")
    b5.tooltip = "Fl_Light_Button"
    val b6 = CheckButton(150, 90, 160, 30, "Fl_Check_Button")
    b6.tooltip = "Fl_Check_Button"
    all = Seq(b1, b2, b3, b4, b5, b6)

    val keypad = Group(320, 10, 90, 120)
    kp = new Array[fltk.Button](11)
    kp(7) = fltk.Button(320, 10, 30, 30, "7")
    kp(8) = fltk.Button(350, 10, 30, 30, "8")
    kp(9) = fltk.Button(380, 10, 30, 30, "9")
    kp(4) = fltk.Button(320, 40, 30, 30, "4")
    kp(5) = fltk.Button(350, 40, 30, 30, "5")
    kp(6) = fltk.Button(380, 40, 30, 30, "6")
    kp(1) = fltk.Button(320, 70, 30, 30, "1")
    kp(2) = fltk.Button(350, 70, 30, 30, "2")
    kp(3) = fltk.Button(380, 70, 30, 30, "3")
    kp(0) = fltk.Button(320, 100, 60, 30, "0")
    kp(10) = fltk.Button(380, 100, 30, 30, ".")
    for i <- 0 until 11 do
      kp(i).compact = true
      kp(i).selectionColor = Color.Selection
    keypad.end()

    // Add a scheme choice widget for easier testing. Position the widget at
    // the right window border so the menu popup doesn't cover the check boxes etc.
    schemeChoice = FlSchemeChoice(180, 130, 130, 30, "Active FLTK Scheme:")
    schemeChoice.tooltip = "Fl_Scheme_Choice"

    window.end()
    window.resizable(window)
    window.sizeRange(320, 130)
    window.show()
    App.run()

  override def selfTest(): Unit =
    assert(all.map(_.tooltip) == Seq("Fl_Button", "Fl_Return_Button", "Fl_Repeat_Button",
      "Fl_Round_Button", "Fl_Light_Button", "Fl_Check_Button"), all.map(_.tooltip).toString)
    // FLTK's Fl_Light_Button constructor makes it a toggle button, and the round
    // and check buttons inherit that; the other three are push buttons
    val (push, toggle) = (ButtonType.Normal.code, ButtonType.Toggle.code)
    val types = all.map(_.typeCode)
    assert(types == Seq(push, push, push, toggle, toggle, toggle), s"button types $types")
    assert(kp.forall(b => b.compact && b.selectionColor == Color.Selection), "keypad not compact")
    // the scheme choice shows the current scheme and changes it
    val before = App.scheme
    assert(schemeChoice.choice.contains(FlSchemeChoice.schemes.find(_._2 == before).get._1),
      s"scheme choice shows ${schemeChoice.choice}, scheme is $before")
    try
      schemeChoice.value = 1 // plastic
      schemeChoice.doCallback()
      assert(App.scheme == Scheme.Plastic, s"scheme is ${App.scheme}")
      schemeChoice.value = 3 // gleam
      schemeChoice.doCallback()
      assert(App.scheme == Scheme.Gleam, s"scheme is ${App.scheme}")
    finally App.setScheme(before)
    FlSchemeChoice.initValue(schemeChoice)
    assert(schemeChoice.choice.contains(FlSchemeChoice.schemes.find(_._2 == before).get._1))
