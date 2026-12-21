// Ported from FLTK `test/inactive.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/inactive.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/inactive.fl: a group of many kinds of widgets, and two radio
  * buttons that activate and deactivate the group, to show how each kind
  * looks when inactive.
  */
object Inactive:
  def main(args: Array[String]): Unit =
    val window = DoubleWindow(420, 369, "")
    val theGroup = Group(25, 25, 375, 295, "activate()/deactivate() called on this Fl_Group")
    theGroup.box = BoxType.EngravedFrame
    theGroup.align = Align.Top | Align.Inside // align 17

    Button(50, 50, 105, 20, "button")
    val light = LightButton(50, 75, 105, 20, "light button")
    light.value = true
    light.align = Align.Inside // align 16

    val onOff = Group(50, 100, 105, 20)
    val on = Button(50, 100, 52, 20, "On").withType(ButtonType.Radio.code)
    on.value = true
    on.compact = true
    val off = Button(102, 100, 53, 20, "Off").withType(ButtonType.Radio.code)
    off.compact = true
    onOff.end()

    val child = Group(50, 150, 105, 105, "Child group")
    child.box = BoxType.DownFrame
    for (label, color, y) <- List(("red", 1, 192), ("green", 2, 212), ("blue", 4, 232)) do
      val b = CheckButton(54, y, 97, 20, label).withType(ButtonType.Radio.code)
      b.downBox = BoxType.DiamondDownBox
      b.selectionColor = Color(color)
      b.labelColor = Color(color)
    CheckButton(54, 152, 97, 20, "check").downBox = BoxType.DownBox
    RoundButton(54, 172, 97, 20, "round").downBox = BoxType.RoundDownBox
    child.end()

    val slider = Slider(165, 50, 24, 205, "Fl_Slider")
    slider.value = 0.5
    val input = Input(195, 50, 195, 30)
    input.value = "Fl_Input" // static_value: FLTK keeps the pointer instead of a copy
    val menu = MenuButton(245, 90, 130, 30, "menu")
    // FLUID makes a static array: five items with the same label (add()
    // would replace an item with the same name).
    menu.setMenu(MenuItem("item", "item", "item", "item", "item"))
    val value = ValueOutput(245, 130, 130, 30, "value:")
    value.maximum = 10000
    value.step = 1
    value.textFont = Font.CourierBold // textfont 5
    value.textSize = 24
    value.textColor = Color(4)
    val box = Frame(245, 170, 140, 50, "Fl_Box")
    box.box = BoxType.EmbossedFrame
    box.labelType = LabelType.Shadow
    box.labelFont = Font.HelveticaBoldItalic // labelfont 3
    box.labelSize = 38
    Scrollbar(40, 274, 180, 20, "scrollbar").withType(ScrollbarType.Horizontal.code)
    Roller(235, 230, 25, 65, "roller")
    Dial(275, 235, 50, 50, "dial")
    Clock(335, 235, 50, 50, "clock")
    theGroup.end()
    window.resizable(theGroup) // the group is marked resizable...

    val active = Button(25, 330, 185, 25, "active").withType(ButtonType.Radio.code)
    active.value = true
    active.setCallback(_ => theGroup.activate())
    Button(220, 330, 180, 25, "inactive").withType(ButtonType.Radio.code).setCallback(_ => theGroup.deactivate())
    window.resizable(window) // ...and so is the window, set last as FLUID writes it
    window.end()
    window.show()
    App.run()
