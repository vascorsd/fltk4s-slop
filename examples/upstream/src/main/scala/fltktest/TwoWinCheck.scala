package fltktest

import fltk.*
import harness.Find

/** Checks [[TwoWin]] from outside: the windows are where the program put
  * them, and each window's button moves the keyboard focus to the input in
  * the other window.
  */
object TwoWinCheck extends harness.Example:
  def source = harness.Source.fltk("test/twowin.cxx")
  def run(): Unit = _root_.fltktest.TwoWin.main(Array.empty)

  override def selfTest(): Unit =
    val win1 = Find.labelled[DoubleWindow]("win1")
    val win2 = Find.labelled[DoubleWindow]("win2")
    def input(w: DoubleWindow): Input = w.children.collect { case i: Input => i }.head
    def button(w: DoubleWindow): Button = w.children.collect { case b: Button => b }.head
    def same(a: Option[Widget], b: Widget) = a.exists(_.widgetPtr == b.widgetPtr)
    assert(win1.x == 200 && win2.x == 400, s"positions ${win1.x}, ${win2.x}")
    assert(button(win1).label == "b1" && button(win2).label == "b2", "buttons")
    button(win1).doCallback()
    assert(same(App.focus, input(win2)), s"b1 didn't move the focus to win2's input: ${App.focus}")
    button(win2).doCallback()
    assert(same(App.focus, input(win1)), s"b2 didn't move the focus to win1's input: ${App.focus}")
