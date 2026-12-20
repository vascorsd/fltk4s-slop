package fltktest

import fltk.*
import harness.Find

/** Checks [[Coordinates]] from outside: a subwindow's children are placed
  * relative to it, a group's relative to the window, and mouse moves inside
  * the window (not outside it) show in the status line.
  */
object CoordinatesCheck extends harness.Example:
  def source = harness.Source.fltk("test/coordinates.cxx")
  def run(): Unit = _root_.fltktest.Coordinates.main(Array.empty)

  override def selfTest(): Unit =
    val window = Find.labelled[Window]("FLTK Coordinate Systems")
    val tlBox  = Find.labelled[Frame]("Fl_Box tl(25, 50, 200, 40)\nx, y relative to TL window")
    val brBox  = Find.labelled[Frame]("Fl_Box br(25, 50, 200, 40)\nx, y relative to BR window")
    val trBox  = Find.labelled[Frame]("Fl_Box tr(275, 50, 200, 40)\nx, y relative to main window")
    val blBox  = Find.labelled[Frame]("Fl_Box bl(25, 150, 200, 40)\nx, y relative to main window")
    val messageBox = Find.all[Frame].find(f => f.y == 201 && f.labelFont == Font.Courier)
      .getOrElse(throw AssertionError("no status line"))
    // a subwindow's children are relative to it, a group's to the window
    assert(tlBox.parent.exists(_.isWindow) && trBox.parent.exists(!_.isWindow))
    assert(tlBox.x == 25 && tlBox.y == 50 && brBox.x == 25 && brBox.y == 50, "subwindow children not relative")
    assert(trBox.x == 275 && blBox.y == 150, "group children not window-relative")
    assert(tlBox.window.exists(w => tlBox.parent.exists(_.raw == w.raw)) && trBox.window.exists(_.raw == window.raw))
    // the status line, with mouse moves through FLTK's dispatch
    Find.mouse(Event.Move, window, 123, 45)
    assert(messageBox.label == "Mouse position relative to main window: 123, 45", s"'${messageBox.label}'")
    Find.mouse(Event.Drag, window, 600, 10) // outside
    assert(messageBox.label == "", s"'${messageBox.label}'")
    Find.mouse(Event.Move, window, 7, 8)
    assert(messageBox.label == "Mouse position relative to main window:   7,  8", s"'${messageBox.label}'")
    window.handleEvent(Event.Leave)
    assert(messageBox.label == "")
    // and an enter event clears it too
    Find.mouse(Event.Move, window, 7, 8)
    window.handleEvent(Event.Enter)
    assert(messageBox.label == "", "the handle hook didn't run")
