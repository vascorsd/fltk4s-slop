package fltktest

import fltk.*
import harness.Find

/** Checks [[Buttons]] from outside: one button of each class with its
  * tooltip and FLTK's button type, a compact keypad, and a scheme choice that
  * shows and sets the scheme.
  */
object ButtonsCheck extends harness.Example:
  def source = harness.Source.fltk("test/buttons.cxx")
  def run(): Unit = _root_.fltktest.Buttons.main(Array.empty)

  override def selfTest(): Unit =
    val names = Seq("Fl_Button", "Fl_Return_Button", "Fl_Repeat_Button",
      "Fl_Round_Button", "Fl_Light_Button", "Fl_Check_Button")
    val all = names.map(l => Find.widgets.collectFirst { case b: ButtonExt if b.label == l => b }
      .getOrElse(throw AssertionError(s"no button '$l'")))
    assert(all.map(_.tooltip) == names, all.map(_.tooltip).toString)
    // FLTK's Fl_Light_Button constructor makes it a toggle button, and the round
    // and check buttons inherit that; the other three are push buttons
    val (push, toggle) = (ButtonType.Normal.code, ButtonType.Toggle.code)
    val types = all.map(_.typeCode)
    assert(types == Seq(push, push, push, toggle, toggle, toggle), s"button types $types")
    val kp = Find.all[fltk.Button].filter(b => b.parent.exists(!_.isWindow))
    assert(kp.map(_.label).sorted == ((0 to 9).map(_.toString) :+ ".").sorted, s"keypad ${kp.map(_.label)}")
    assert(kp.forall(b => b.compact && b.selectionColor == Color.Selection), "keypad not compact")
    // the scheme choice shows the current scheme and changes it
    val schemeChoice = Find.labelled[Choice]("Active FLTK Scheme:")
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
