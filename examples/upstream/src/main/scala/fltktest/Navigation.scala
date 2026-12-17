// Ported from FLTK `test/navigation.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/navigation.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.scalanative.libc.stdlib

import fltk.*

/** FLTK test/navigation.cxx: up to 10000 randomly placed, non-overlapping
  * inputs, inserted in reading order, to try keyboard navigation (Tab,
  * arrows); a light button toggles `Fl::OPTION_ARROW_FOCUS`.
  */
object Navigation extends harness.Example:
  def source = harness.Source.fltk("test/navigation.cxx")

  val WIDTH  = 600
  val HEIGHT = 300
  val GRID   = 25

  private val OPTION_ARROW_FOCUS = 0 // Fl::OPTION_ARROW_FOCUS (no Fl::option in core)
  private def option(o: Int): Boolean = fltk.sys.fl.Fl_option(o) != 0
  private def option(o: Int, on: Boolean): Unit = fltk.sys.fl.Fl_set_option(o, if on then 1 else 0)

  private var window: Window             = null
  private var arrowfocusButt: LightButton = null

  def toggleArrowFocusCb(b: LightButton): Unit =
    option(OPTION_ARROW_FOCUS, b.value)

  def run(): Unit =
    // (argv[1] would seed rand(); without it, rand() starts from C's default seed)
    window = Window(WIDTH, HEIGHT + 40, "navigation")
    // Include a toggle button to control arrow focus
    arrowfocusButt = LightButton(10, HEIGHT + 10, 130, 20, " Arrow Focus")
    arrowfocusButt.setCallback(toggleArrowFocusCb)
    arrowfocusButt.value = option(OPTION_ARROW_FOCUS) // use default
    arrowfocusButt.tooltip = "Control horizontal arrow key focus navigation behavior.\n" +
      "e.g. Fl::OPTION_ARROW_FOCUS"
    window.end() // don't auto-add children
    for _ <- 0 until 10000 do
      // make up a random size of widget:
      var x = stdlib.rand() % (WIDTH / GRID + 1) * GRID
      var y = stdlib.rand() % (HEIGHT / GRID + 1) * GRID
      var w = stdlib.rand() % (WIDTH / GRID + 1) * GRID
      if w < x then { w = x - w; x -= w } else w = w - x
      var h = stdlib.rand() % (HEIGHT / GRID + 1) * GRID
      if h < y then { h = y - h; y -= h } else h = h - y
      if !(w < GRID || h < GRID || w < h) then
        // find where to insert it and see if it intersects something:
        var j = -1
        var n = 0
        var intersects = false
        while !intersects && n < window.childCount do
          val o = window.child(n).get
          if x < o.x + o.w && x + w > o.x && y < o.y + o.h && y + h > o.y then intersects = true
          else
            if j < 0 && (y < o.y || (y == o.y && x < o.x)) then j = n
            n += 1
        // skip if intersection:
        if !intersects then
          window.insert(Input(x, y, w, h), if j < 0 then window.childCount else j)
    window.show()
    App.run()

  override def selfTest(): Unit =
    val kids = window.children
    val inputs = kids.collect { case i: Input => i }
    assert(inputs.size > 20 && kids.size == inputs.size + 1, s"${inputs.size} inputs")
    // no two widgets overlap, and they are in reading order (top to bottom, left to right)
    for a <- kids; b <- kids if a ne b do
      assert(!(a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y), s"overlap: $a $b")
    val order = kids.map(k => (k.y, k.x))
    assert(order == order.sorted, "children aren't in reading order")
    assert(inputs.forall(i => i.w >= GRID && i.h >= GRID && i.w >= i.h))
    // the light button toggles the option
    val before = option(OPTION_ARROW_FOCUS)
    arrowfocusButt.value = !before
    arrowfocusButt.doCallback()
    assert(option(OPTION_ARROW_FOCUS) == !before)
    arrowfocusButt.value = before
    arrowfocusButt.doCallback()
    assert(option(OPTION_ARROW_FOCUS) == before)
