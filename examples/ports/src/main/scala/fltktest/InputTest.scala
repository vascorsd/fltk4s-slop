// Ported from FLTK `test/input.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/input.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.nio.charset.StandardCharsets.UTF_8

import fltk.*

/** FLTK test/input.cxx: the five input types (normal, float, int, secret,
  * multiline). Toggle buttons choose when the inputs call back (each
  * callback prints to the terminal at the bottom); "print changed()" prints
  * the inputs whose changed flag is set and the character at their cursor;
  * three buttons pick FLTK's background, selection and text colors.
  *
  * Not ported: `Fl::args(argc, argv)` (examples don't read argv) and the F1
  * and F2 shortcuts of the float and int inputs: cfltk has no setter for
  * `Fl_Input_::shortcut` (docs/FINDINGS.md §9). The `&` shortcuts in the
  * labels work (Alt-S, Alt-M).
  */
object InputTest:
  final val TerminalHeight = 120

  // Globals
  var tty: Terminal = null

  def cb(ob: InputExt): Unit =
    tty.append(s"Callback for ${ob.label} '${ob.value}'\n")

  var when: CallbackTrigger = CallbackTrigger.Never
  val input = new Array[InputExt](5)

  def toggleCb(o: ToggleButton, v: CallbackTrigger): Unit =
    if o.value then when = when | v else when = CallbackTrigger(when.code & ~v.code)
    for i <- 0 until 5 do input(i).when = when

  /** `Fl_Input_::index(i)`: the character starting at byte `i` of the value
    * (cfltk doesn't bind it; it decodes the UTF-8 there, src/Fl_Input_.cxx).
    * At the end of the value it is 0, which prints as nothing.
    */
  def symbolAt(i: InputExt, pos: Int): String =
    val bytes = i.value.getBytes(UTF_8)
    if pos >= bytes.length then ""
    else Character.toString(new String(bytes, pos, bytes.length - pos, UTF_8).codePointAt(0))

  def test(i: InputExt): Unit =
    if i.changed then
      i.clearChanged(); tty.append(s"${i.label} '${i.value}'\n")
      tty.append(s"Symbol at cursor position: ${symbolAt(i, i.position)}\n")

  def buttonCb(): Unit =
    for i <- 0 until 5 do test(input(i))

  def colorCb(button: fltk.Button, v: Int): Unit =
    val c = v match
      case 0 => Color.Background2
      case 1 => Color.Selection
      case _ => Color.Foreground
    for (r, g, b) <- Dialog.colorChooser(null, initial = c.toRgb) do
      App.setColor(c, r, g, b); App.redraw()
      button.labelColor = Color.Black.contrast(c)
      button.redraw()

  def tabnavCb(b: LightButton, fmi: MultilineInput): Unit =
    fmi.tabNav = b.value

  def arrownavCb(b: LightButton): Unit =
    App.setOption(AppOption.ArrowFocus, b.value)

  def main(args: Array[String]): Unit =
    // the following line sets the correct color scheme, so that
    // calling contrast below will return good results
    App.getSystemColors()
    val window = Window(400, 420 + TerminalHeight, "")
    tty = Terminal(0, 420, window.w, TerminalHeight)

    var y = 10
    input(0) = Input(70, y, 300, 30, "Normal:"); y += 35
    input(0).tooltip = "Normal input field"
    // input(0).cursorColor = Color.Selection
    // input(0).maximumSize = 20
    input(1) = FloatInput(70, y, 300, 30, "Float:"); y += 35
    input(1).tooltip = "Input field for floating-point number (F1)"
    // input(1).shortcut(FL_F+1): no cfltk setter (see above)
    input(2) = IntInput(70, y, 300, 30, "Int:"); y += 35
    input(2).tooltip = "Input field for integer number (F2)"
    // input(2).shortcut(FL_F+2): no cfltk setter (see above)
    input(3) = SecretInput(70, y, 300, 30, "&Secret:"); y += 35
    input(3).tooltip = "Input field for password (Alt-S)"
    val multiline = MultilineInput(70, y, 300, 100, "&Multiline:"); y += 105
    input(4) = multiline
    input(4).tooltip = "Input field for short text with newlines (Alt-M)"
    input(4).wrap = true

    for i <- 0 until 4 do
      input(i).when = CallbackTrigger.Never; input(i).setCallback(cb)
    var y1 = y

    def toggle(label: String, v: CallbackTrigger, tip: String): Unit =
      val b = ToggleButton(10, y, 200, 25, label)
      b.setCallback(toggleCb(_, v)); y += 25
      b.tooltip = tip
    toggle("FL_WHEN_CHANGED", CallbackTrigger.Changed, "Do callback each time the text changes")
    toggle("FL_WHEN_RELEASE", CallbackTrigger.Release, "Do callback when widget loses focus")
    toggle("FL_WHEN_ENTER_KEY", CallbackTrigger.EnterKey, "Do callback when user hits Enter key")
    toggle("FL_WHEN_NOT_CHANGED", CallbackTrigger.NotChanged, "Do callback even if the text is not changed")
    y += 5
    val print = fltk.Button(10, y, 200, 25, "&print changed()"); y += 25
    print.setCallback(_ => buttonCb())
    print.tooltip = "Print widgets that have changed() flag set"

    val tabNav = LightButton(10, y, 100, 25, " Tab Nav")
    tabNav.tooltip = "Control tab navigation for the multiline input field"
    tabNav.setCallback(tabnavCb(_, multiline))
    tabNav.value = input(4).tabNav
    val arrowNav = LightButton(110, y, 100, 25, " Arrow Nav"); y += 25
    arrowNav.tooltip = "Control horizontal arrow key focus navigation behavior.\n" +
      "e.g. Fl::OPTION_ARROW_FOCUS"
    arrowNav.setCallback(arrownavCb)
    arrowNav.value = input(4).tabNav
    arrowNav.value = App.option(AppOption.ArrowFocus)

    var b = fltk.Button(220, y1, 120, 25, "color"); y1 += 25
    b.color = input(0).color; b.setCallback(colorCb(_, 0))
    b.tooltip = "Color behind the text"
    b = fltk.Button(220, y1, 120, 25, "selection_color"); y1 += 25
    b.color = input(0).selectionColor; b.setCallback(colorCb(_, 1))
    b.labelColor = Color.Black.contrast(b.color)
    b.tooltip = "Color behind selected text"
    b = fltk.Button(220, y1, 120, 25, "textcolor"); y1 += 25
    b.color = input(0).textColor; b.setCallback(colorCb(_, 2))
    b.labelColor = Color.Black.contrast(b.color)
    b.tooltip = "Color of the text"

    window.end()
    window.resizable(tty)
    window.show()
    App.run()
