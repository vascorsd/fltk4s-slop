// Ported from FLTK `test/input_choice.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/input_choice.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/input_choice.cxx: an `Fl_Input_Choice` and an `Fl_Choice`
  * side by side in a group that a check button activates and deactivates,
  * a scheme chooser, and a terminal logging every callback.
  */
object InputChoice extends harness.Example:
  def source = harness.Source.fltk("test/input_choice.cxx")

  val TERMINAL_HEIGHT = 150

  // Globals
  private var gTty: Terminal = null

  private var activeGroup: Group      = null
  private var in: fltk.InputChoice    = null
  private var choice: Choice          = null
  private var active: CheckButton     = null

  def activeCb(b: CheckButton, g: Group): Unit =
    if b.value then
      g.activate()
      gTty.append("activate group\n")
    else
      g.deactivate()
      gTty.append("deactivate group\n")
    g.redraw()
    if b.changed then
      gTty.append("Callback: changed() is set\n")
      b.clearChanged()

  def inputChoiceCb(in: fltk.InputChoice): Unit =
    gTty.append(s"Fl_Input_Choice value='${in.value}'\n")

  def choiceCb(in: Choice): Unit =
    gTty.append(s"Fl_Choice       value='${in.value}'\n")

  def run(): Unit =
    val win = DoubleWindow(300, 200 + TERMINAL_HEIGHT, "input_choice")
    gTty = Terminal(0, 200, win.w, TERMINAL_HEIGHT)

    // this group can be activated and deactivated:
    activeGroup = Group(0, 0, 300, 120)

    // all *_Choice widgets must be aligned for easier visual comparison:
    in = fltk.InputChoice(180, 40, 100, 25, "Fl_Input_Choice:")
    in.setCallback(inputChoiceCb)
    in.add("one")
    in.add("two")
    in.add("three")
    in.valueIndex = 0

    choice = Choice(180, 70, 100, 25, "Fl_Choice:")
    choice.setCallback(choiceCb)
    choice.addItem("aaa")
    choice.addItem("bbb")
    choice.addItem("ccc")
    choice.value = 1

    activeGroup.end()

    // Interactive control of scheme
    val sch = FlSchemeChoice(180, 120, 100, 25, "Choose scheme:")
    sch.visibleFocus = false

    active = CheckButton(50, 160, 160, 30, "Activate/deactivate")
    active.setCallback(activeCb(_, activeGroup))
    active.value = true

    win.end()
    win.resizable(win)
    win.sizeRange(200, 160)
    win.show()
    App.run()
    win.delete()

  override def selfTest(): Unit =
    assert(in.value == "one" && choice.value == 1)
    in.doCallback()
    choice.doCallback()
    active.value = false
    active.doCallback()
    assert(!activeGroup.active && !in.activeR && !choice.activeR, "the group wasn't deactivated")
    // a click sets changed() before the callback; the callback clears it
    active.value = true
    active.setChanged()
    active.doCallback()
    assert(activeGroup.active && !active.changed)
    in.valueIndex = 2
    in.doCallback()
    val log = gTty.text().linesIterator.map(_.trim).filter(_.nonEmpty).toList
    assert(log == List(
      "Fl_Input_Choice value='one'",
      "Fl_Choice       value='1'",
      "deactivate group",
      "activate group",
      "Callback: changed() is set",
      "Fl_Input_Choice value='three'"), log.mkString("\n"))
