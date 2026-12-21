// Ported from FLTK `test/offscreen.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/offscreen.cxx
//   Copyright 1998-2018 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/offscreen.cxx: a timer draws random lines of changing colors and
  * widths into a 1000x1000 offscreen buffer, starting afresh every 300 lines;
  * the window shows a part of it, which you drag around with the mouse.
  *
  * The original compares the graphics driver's scale with the one it made
  * the offscreen at (`Fl_Graphics_Driver::default_driver().scale()`, not in
  * cfltk); the port asks for the scale of the window's screen, which is what
  * that driver scale follows. The drag arithmetic is a method of its own, so
  * that the check can call it (it can't send mouse events).
  */
object OffscreenTest:
  // constants to define the view etc.
  val OffscreenSize      = 1000
  val WinSize            = 512
  val FirstUsefulColor   = 56
  val LastUsefulColor    = 255
  val NumIterations      = 300
  val MaxLineWidth       = 9
  val DeltaTime          = 0.1

  var mainWindow: DoubleWindow = null

  final class OscrBox(x: Int, y: Int, w: Int, h: Int):
    val box = Frame(x, y, w, h, "")
    // The offscreen surface
    var oscr: Offscreen | Null = null
    // variables used to handle "dragging" of the view within the box
    private var x1, y1 = 0          // drag start positions
    private var dragState = 0       // non-zero if drag is in progress
    var pageX = (OffscreenSize - WinSize) / 2 // top left of view area, roughly centred
    var pageY = (OffscreenSize - WinSize) / 2
    // Width and height of the offscreen surface
    var offscW, offscH = 0
    var iters = NumIterations + 1   // Must be set on first pass!
    private var scale = 0f          // current screen scaling factor value
    private val random = scala.util.Random() // srand(time(NULL))
    private var icol = FirstUsefulColor
    private var ox = OffscreenSize / 2
    private var oy = OffscreenSize / 2

    def hasOscr: Boolean = oscr != null

    // Generate "random" values for the line display
    private def randomVal(v: Int): Double = random.nextDouble() * v

    box.draw({ b =>
      val (wd, ht, xo, yo) = (b.w, b.h, b.x, b.y)
      Draw.setDrawColor(Color.grayRamp(19)) // a light grey background shade
      Draw.rectf(xo, yo, wd, ht)              // fill the box with this colour
      // then add the offscreen on top of the grey background
      oscr match
        case o: Offscreen => // offscreen exists
          val now = Screen.scale(mainWindow.screenNum)
          if scale != now then // the screen scaling factor has changed
            o.rescale()
            scale = now
          o.copy(xo, yo, wd, ht, pageX, pageY)
        case null => // create offscreen
          // some hosts may need a valid window context to base the offscreen on...
          mainWindow.makeCurrent()
          offscW = OffscreenSize
          offscH = OffscreenSize
          oscr = Offscreen(offscW, offscH)
          scale = Screen.scale(mainWindow.screenNum)
    }, superDraw = false)
    box.onDelete(() => if oscr != null then oscr.nn.close())

    /** The FL_DRAG case: moves the view by how far the mouse went since the
      * last event, to (x2, y2) on the screen, keeping it within bounds.
      */
    def dragTo(x2: Int, y2: Int): Unit =
      val xoff = x1 - x2
      val yoff = y1 - y2
      x1 = x2
      y1 = y2
      pageX += xoff
      pageY += yoff
      // check the page bounds
      if pageX < -box.w then pageX = -box.w
      else if pageX > offscW then pageX = offscW
      if pageY < -box.h then pageY = -box.h
      else if pageY > offscH then pageY = offscH
      box.redraw()

    def pushAt(xr: Int, yr: Int): Unit =
      x1 = xr
      y1 = yr
      dragState = 1 // drag

    // The base Fl_Box::handle runs first (cfltk's default), and the results are OR-ed.
    box.handle { (_, ev) =>
      // handle dragging of visible page area - if a valid context exists
      if !hasOscr then false
      else ev match
        case Event.Enter   => mainWindow.setCursor(Cursor.Move); true
        case Event.Leave   => mainWindow.setCursor(Cursor.Default); true
        case Event.Push    => pushAt(App.eventXRoot, App.eventYRoot); true
        case Event.Drag    => if dragState == 1 then dragTo(App.eventXRoot, App.eventYRoot); true
        case Event.Released => dragState = 0; true
        case _             => false
    }

    def oscrDrawing(): Unit =
      oscr match
        case null => () // no valid offscreen, nothing to do here
        case o: Offscreen =>
          o.drawing { // Open the offscreen context for drawing
            if iters > NumIterations then // clear the offscreen and start afresh
              Draw.setDrawColor(Color.White)
              Draw.rectf(0, 0, offscW, offscH)
              iters = 0
            iters += 1

            icol += 1
            if icol > LastUsefulColor then icol = FirstUsefulColor
            Draw.setDrawColor(Color(icol)) // set the colour

            val drx = randomVal(offscW)
            val dry = randomVal(offscH)
            val drt = randomVal(MaxLineWidth)

            val ex = drx.toInt
            val ey = dry.toInt
            Draw.setLineStyle(LineStyle.Solid, drt.toInt)
            Draw.line(ox, oy, ex, ey)
            ox = ex
            oy = ey
            Draw.setLineStyle(LineStyle.Solid, 0)
          } // close the offscreen context
          box.redraw()
  end OscrBox

  var osBox: OscrBox = null // a widget to view the offscreen with

  def main(args: Array[String]): Unit =
    var dim1 = WinSize
    mainWindow = DoubleWindow(dim1, dim1, "Offscreen demo")
    mainWindow.begin()

    dim1 -= 10
    osBox = OscrBox(5, 5, dim1, dim1)
    mainWindow.end()
    mainWindow.resizable(osBox.box)

    mainWindow.show()

    App.repeat(DeltaTime)(_ => osBox.oscrDrawing()) // add_timeout + repeat_timeout
    App.run()
