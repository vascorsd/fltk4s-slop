package fltktest

import fltk.*
import harness.Find

/** Checks [[InputTest]] from outside: the toggle buttons set every input's
  * `when`; an input's callback prints its label and value; "print changed()"
  * prints the inputs whose changed flag is set, with the character at the
  * cursor, and clears the flags; the Tab and Arrow Nav buttons set the
  * multiline input's tab navigation and FLTK's arrow-focus option; the color
  * buttons show the colors they change.
  */
object InputTestCheck extends harness.Example:
  def source = harness.Source.fltk("test/input.cxx")
  def run(): Unit = _root_.fltktest.InputTest.main(Array.empty)

  override def selfTest(): Unit =
    val tty = Find.all[Terminal].head
    val inputs = Find.all[Widget].collect { case i: InputExt => i }
    assert(inputs.map(_.label) == List("Normal:", "Float:", "Int:", "&Secret:", "&Multiline:"), inputs.map(_.label).toString)
    val List(normal, float, int, secret, multiline) = inputs: @unchecked
    assert(float.isInstanceOf[FloatInput] && int.isInstanceOf[IntInput] && secret.isInstanceOf[SecretInput] &&
      multiline.isInstanceOf[MultilineInput] && multiline.wrap)
    assert(inputs.take(4).forall(_.when == CallbackTrigger.Never))
    def printed = tty.text().linesIterator.map(_.trim).filter(_.nonEmpty).toList

    // an input's callback
    Find.enter(normal, "hello")
    assert(printed.lastOption.contains("Callback for Normal: 'hello'"), printed.toString)

    // the toggles combine into every input's `when`
    def toggle(label: String) = Find.press(Find.labelled[ToggleButton](label))
    toggle("FL_WHEN_CHANGED")
    assert(inputs.forall(_.when == CallbackTrigger.Changed), inputs.map(_.when.name).toString)
    toggle("FL_WHEN_NOT_CHANGED")
    toggle("FL_WHEN_ENTER_KEY")
    assert(inputs.forall(_.when == (CallbackTrigger.Changed | CallbackTrigger.NotChanged | CallbackTrigger.EnterKey)))
    toggle("FL_WHEN_CHANGED")
    assert(inputs.forall(_.when == (CallbackTrigger.NotChanged | CallbackTrigger.EnterKey)), inputs.map(_.when.name).toString)
    toggle("FL_WHEN_RELEASE")
    toggle("FL_WHEN_NOT_CHANGED")
    toggle("FL_WHEN_ENTER_KEY")
    assert(inputs.forall(_.when == CallbackTrigger.Release), inputs.map(_.when.name).toString)
    toggle("FL_WHEN_RELEASE")
    assert(inputs.forall(_.when == CallbackTrigger.Never))

    // "print changed()": the changed inputs, with the character at the
    // cursor. Not Normal: running its callback cleared its flag
    // (Fl_Widget::do_callback, src/Fl_Widget.cxx:384-386).
    assert(!normal.changed)
    int.value = "12"; int.setChanged(); int.position = 2 // at the end: no character
    float.value = "3.5"; float.setChanged(); float.position = 1
    multiline.value = "héllo"; multiline.setChanged(); multiline.position = 1
    val before = printed.size
    Find.press(Find.labelled[fltk.Button]("&print changed()"))
    assert(printed.drop(before) == List(
      "Float: '3.5'", "Symbol at cursor position: .",
      "Int: '12'", "Symbol at cursor position:",
      "&Multiline: 'héllo'", "Symbol at cursor position: é"), printed.drop(before).toString)
    assert(inputs.forall(!_.changed))
    Find.press(Find.labelled[fltk.Button]("&print changed()"))
    assert(printed.size == before + 6, "nothing changed since, so nothing printed")

    // Tab Nav sets the multiline input's tab navigation, Arrow Nav FLTK's option
    val tabNav = Find.labelled[LightButton](" Tab Nav")
    assert(tabNav.value == multiline.tabNav)
    Find.press(tabNav)
    assert(tabNav.value == multiline.tabNav)
    Find.press(tabNav)
    assert(tabNav.value == multiline.tabNav)
    val arrowNav = Find.labelled[LightButton](" Arrow Nav")
    val arrowFocus = App.option(AppOption.ArrowFocus)
    assert(arrowNav.value == arrowFocus)
    Find.press(arrowNav)
    assert(App.option(AppOption.ArrowFocus) == !arrowFocus)
    Find.press(arrowNav)
    assert(App.option(AppOption.ArrowFocus) == arrowFocus)

    // the color buttons show the input's colors; the label stays readable
    val colors = List("color", "selection_color", "textcolor").map(Find.labelled[fltk.Button](_))
    assert(colors.map(_.color) == List(normal.color, normal.selectionColor, normal.textColor))
    assert(colors.tail.forall(b => b.labelColor == Color.Black.contrast(b.color)))
