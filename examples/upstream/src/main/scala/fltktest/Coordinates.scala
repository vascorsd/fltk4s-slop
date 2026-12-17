// Ported from FLTK `test/coordinates.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/coordinates.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/coordinates.cxx: subwindows and groups in one window, labelled
  * with their coordinates: children of a subwindow are placed relative to
  * it, children of a group relative to the main window. A status line shows
  * the mouse position.
  */
object Coordinates extends harness.Example:
  def source = harness.Source.fltk("test/coordinates.cxx")

  private def box(x: Int, y: Int, w: Int, h: Int, c: Color, t: String): Frame =
    val b = Frame(x, y, w, h, t)
    b.align = Align.Inside | Align.Center
    b.box = BoxType.DownBox
    b.labelColor = c
    b.labelSize = 11
    b

  private def title(x: Int, y: Int, w: Int, h: Int, c: Color, t: String): Frame =
    val b = Frame(x, y, w, h, t)
    b.align = Align.Inside | Align.Center | Align.Top
    b.box = BoxType.NoBox
    b.labelColor = c
    b.labelSize = 12
    b

  private var window: Window      = null
  private var messageBox: Frame   = null
  private var tlWindow: Window    = null
  private var trGroup: Group      = null
  private var tlBox: Frame        = null
  private var brBox: Frame        = null
  private var trBox: Frame        = null
  private var blBox: Frame        = null

  /** MainWindow(X, Y, T) */
  private def mainWindow(w: Int, h: Int, t: String): Window =
    val win = Window(w, h, t)
    tlWindow = Window(0, 0, 250, 100)
    tlWindow.box = BoxType.EngravedBox
    title(10, 10, 230, 40, Color.Red, "Fl_Window TL(0, 0, 250, 100)\nx, y relative to main window")
    tlBox = box(25, 50, 200, 40, Color.Red, "Fl_Box tl(25, 50, 200, 40)\nx, y relative to TL window")
    tlWindow.end()

    val brWindow = Window(250, 100, 250, 100)
    brWindow.box = BoxType.EngravedBox
    title(10, 10, 230, 40, Color.Magenta, "Fl_Window BR(250, 100, 250, 100)\nx, y relative to main window")
    brBox = box(25, 50, 200, 40, Color.Magenta, "Fl_Box br(25, 50, 200, 40)\nx, y relative to BR window")
    brWindow.end()

    trGroup = Group(250, 0, 250, 100)
    trGroup.box = BoxType.EngravedBox
    title(260, 10, 230, 40, Color.Blue, "Fl_Group TR(250, 0, 250, 100)\nx, y relative to main window")
    trBox = box(275, 50, 200, 40, Color.Blue, "Fl_Box tr(275, 50, 200, 40)\nx, y relative to main window")
    trGroup.end()

    val blGroup = Group(0, 100, 250, 100)
    blGroup.box = BoxType.EngravedBox
    title(10, 110, 230, 40, Color.Black, "Fl_Group BL(0, 100, 250, 100)\nx, y relative to main window")
    blBox = box(25, 150, 200, 40, Color.Black, "Fl_Box bl(25, 150, 200, 40)\nx, y relative to main window")
    blGroup.end()

    // member variable
    messageBox = Frame(0, 201, 500, 30)
    messageBox.align = Align.Inside | Align.Center
    messageBox.box = BoxType.EngravedBox
    messageBox.labelFont = Font.Courier
    messageBox.labelSize = 12
    win.end()

    // handle(): after Fl_Window::handle (the hook runs after the widget's own handling)
    win.handle((w, ev) => onEvent(w, ev, App.eventX, App.eventY))
    win

  /** MainWindow::handle's switch, with the event position as parameters. */
  def onEvent(w: Window, event: Event, ex: Int, ey: Int): Boolean =
    val fmt = "Mouse position relative to main window: %3d,%3d"
    if event == Event.Enter || event == Event.Leave then
      messageBox.label = ""
      true
    else if event == Event.Move || event == Event.Drag then
      if 0 < ex && ex < w.w && 0 < ey && ey < w.h then messageBox.label = fmt.format(ex, ey)
      else messageBox.label = ""
      true
    else false

  def run(): Unit =
    window = mainWindow(500, 232, "FLTK Coordinate Systems")
    window.show()
    App.run()

  override def selfTest(): Unit =
    // a subwindow's children are relative to it, a group's to the window
    assert(tlWindow.isWindow && !trGroup.isWindow)
    assert(tlBox.x == 25 && tlBox.y == 50 && brBox.x == 25 && brBox.y == 50, "subwindow children not relative")
    assert(trBox.x == 275 && blBox.y == 150, "group children not window-relative")
    assert(tlBox.window.exists(_.raw == tlWindow.raw) && trBox.window.exists(_.raw == window.raw))
    // the status line
    assert(onEvent(window, Event.Move, 123, 45))
    assert(messageBox.label == "Mouse position relative to main window: 123, 45", s"'${messageBox.label}'")
    onEvent(window, Event.Drag, 600, 10) // outside
    assert(messageBox.label == "")
    onEvent(window, Event.Move, 7, 8)
    onEvent(window, Event.Leave, 0, 0)
    assert(messageBox.label == "")
    // and through FLTK's dispatch: an enter event reaches the handler
    onEvent(window, Event.Move, 7, 8)
    window.handleEvent(Event.Enter)
    assert(messageBox.label == "", "the handle hook didn't run")
