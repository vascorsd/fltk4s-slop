// Ported from FLTK `test/subwindow.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/subwindow.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/subwindow.cxx: a window inside a window, each with a toggle
  * button, a box that turns red while the mouse is over it, two inputs and
  * a menu button; the inner one shows a hand cursor and resizes with the
  * outer one. A right click anywhere opens a popup menu.
  *
  * The C++ `testwindow::handle` runs `Fl_Window::handle` and acts only if it
  * returned 0. cfltk's hook can't see that result (it runs after the base
  * handler, and the results are OR-ed), so on a click the hook asks
  * `Fl::pushed()`: `Fl_Group::handle` makes the child that took the click
  * the pushed widget (src/Fl_Group.cxx:221-232). DEBUG and DEBUG_POS are
  * off in the C++, so the window draws nothing extra and prints nothing.
  */
object Subwindow:
  /** `class EnterExit : public Fl_Box`: red while the mouse is over it. */
  def enterExit(x: Int, y: Int, w: Int, h: Int, l: String): Frame =
    val b = Frame(x, y, w, h, l)
    b.box = BoxType.BorderBox
    b.handle { (b, e) =>
      if e == Event.Enter then { b.color = Color.Red; b.redraw(); true }
      else if e == Event.Leave then { b.color = Color.Background; b.redraw(); true } // FL_GRAY
      else false
    }
    b

  /** `class testwindow : public Fl_Window`. */
  final class TestWindow(val win: Window, b: BoxType):
    var cx = 0
    var cy = 0
    var key: Char = 0.toChar // the last key typed (drawn only with DEBUG_POS)
    private var crsr = Cursor.Default
    win.box = b
    def useCursor(c: Cursor): Unit = crsr = c

    win.handle { (w, e) =>
      if crsr != Cursor.Default then
        if e == Event.Enter then w.setCursor(crsr)
        if e == Event.Leave then w.setCursor(Cursor.Default)
      if e == Event.Focus then true
      else if e == Event.Push then
        // did Fl_Window::handle give the click to a child?
        val toChild = App.pushed.exists(p => p != w && p.inside(w))
        if !toChild then App.setFocus(w)
        true
      else if e == Event.KeyDown && App.eventText.nonEmpty then
        if App.eventKey == Key.Escape || App.eventCommand then false
        else
          key = App.eventText.charAt(0)
          cx = App.eventX
          cy = App.eventY
          w.redraw()
          true
      else false
    }

  var popup: MenuButton = null

  val bigmess = "this|is|only|a test" // `#if 1`; the `#else` list isn't used

  var window: TestWindow = null
  var subwindow: TestWindow = null

  def main(args: Array[String]): Unit =
    window = TestWindow(Window(400, 400, "outer"), BoxType.UpBox)
    ToggleButton(310, 310, 80, 80, "&outer")
    enterExit(10, 310, 80, 80, "enterexit")
    Input(160, 310, 140, 25, "input1:")
    Input(160, 340, 140, 25, "input2:")
    MenuButton(5, 150, 80, 25, "menu&1").addChoice(bigmess)
    subwindow = TestWindow(Window(100, 100, 200, 200, "inner"), BoxType.DownBox)
    ToggleButton(110, 110, 80, 80, "&inner")
    enterExit(10, 110, 80, 80, "enterexit")
    MenuButton(50, 20, 80, 25, "menu&2").addChoice(bigmess)
    Input(55, 50, 140, 25, "input1:")
    Input(55, 80, 140, 25, "input2:")
    subwindow.win.resizable(subwindow.win)
    window.win.resizable(subwindow.win)
    subwindow.win.end()
    subwindow.useCursor(Cursor.Hand)
    Frame(0, 0, 400, 100,
      "A child Fl_Window with children of its own may " +
        "be useful for imbedding controls into a GL or display " +
        "that needs a different visual.  There are bugs with the " +
        "origins being different between drawing and events, " +
        "which I hope I have solved.").align = Align.Wrap // Fl_Box(FL_NO_BOX, ...): a Frame has no box
    popup = MenuButton(0, 0, 400, 400)
    popup.popupType = MenuButtonType.Popup3
    popup.addChoice("This|is|a popup|menu")
    popup.addChoice(bigmess)
    window.win.show()
    App.run()
