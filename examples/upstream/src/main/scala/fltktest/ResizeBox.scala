// Ported from FLTK `test/resizebox.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resizebox.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/resizebox.cxx: a ring of boxes around a hole, and radio
  * buttons that make a zero-width or zero-height box along one side of the
  * hole the window's resizable (or none: "off"). Resizing the window shows
  * how the boxes on either side of that line move or stretch.
  */
object ResizeBox extends harness.Example:
  def source = harness.Source.fltk("test/resizebox.cxx")

  var big = false
  def w1: Int = if big then 60 else 40
  val B       = 0
  def w3: Int = 5 * w1 + 6 * B

  var window: DoubleWindow = null
  var box: Frame           = null
  /** The window's resizable, as set by the buttons (for the checks). */
  private var windowResizable: Option[Widget] = None
  private var buttons = Map.empty[Int, RadioButton]

  def bCb(w: Int): Unit =
    if window.w != w3 || window.h != w3 then
      Dialog.message("Put window back to minimum size before changing")
    else
      window.initSizes()
      if w == 0 then
        box.hide(); window.box = BoxType.FlatBox; window.makeResizable(false); windowResizable = None
      else
        w match
          case 8 => box.resize(w1 + B, w1, 2 * w1, B)
          case 2 => box.resize(w1 + B, w1 + B + 2 * w1, 2 * w1, B)
          case 4 => box.resize(w1 + B, w1, B, 2 * w1)
          case 6 => box.resize(w1 + B + 2 * w1, w1 + B, B, 2 * w1)
          case _ => ()
        window.box = BoxType.NoBox
        if w == 6 || w == 4 then box.label = "re\nsiz\nab\nle"
        else box.label = "resizable"
        box.show()
        window.resizable(box)
        windowResizable = Some(box)
        window.redraw()

  def run(): Unit =
    window = DoubleWindow(w3, w3, "")
    window.box = BoxType.NoBox
    for x <- 0 until 4; y <- 0 until 4 do
      if !((x == 1 || x == 2) && (y == 1 || y == 2)) then
        val n = Frame(x * (B + w1) + B, y * (B + w1) + B, w1, w1)
        n.box = BoxType.EngravedBox // FL_FRAME_BOX
        n.color = Color.byIndex(x + y + 8)
    def frame(x: Int, y: Int, w: Int, h: Int, c: Int): Unit =
      val n = Frame(x, y, w, h)
      n.box = BoxType.EngravedBox
      n.color = Color.byIndex(c)
    frame(B, 4 * w1 + 5 * B, 4 * w1 + 3 * B, w1, 12)
    frame(4 * w1 + 5 * B, B, w1, 5 * w1 + 4 * B, 13)
    frame(w1 + B + B, w1 + B + B, 2 * w1 + B, 2 * w1 + B, 8)

    def radio(x: Int, y: Int, label: String, v: Int): RadioButton =
      val r = RadioButton(x, y, 20, 20, label)
      r.setCallback(_ => bCb(v))
      buttons += v -> r
      r
    val b = radio(w1 + B + 50, w1 + B + 30, "@6>", 6)
    radio(w1 + B + 30, w1 + B + 10, "@8>", 8)
    radio(w1 + B + 10, w1 + B + 30, "@4>", 4)
    radio(w1 + B + 30, w1 + B + 50, "@2>", 2)
    radio(w1 + B + 30, w1 + B + 30, "off", 0)

    box = Frame(0, 0, 0, 0, "resizable")
    box.box = BoxType.FlatBox
    box.color = Color.Dark2
    b.value = true
    b.doCallback()
    window.end()

    window.sizeRange(w3, w3)
    window.show()
    App.run()

  /** Picks a radio button (as a click would) and checks the layout FLTK
    * gives a bigger window from then on.
    */
  private def pick(v: Int): ResizeRule.Node =
    buttons.values.foreach(_.value = false)
    buttons(v).value = true
    buttons(v).doCallback()
    ResizeRule.snapshot(window, Map(window -> windowResizable))

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    val center = window.children.find(c => c.color == Color.byIndex(8) && c.w == 2 * w1).get
    val right  = window.children.find(c => c.color == Color.byIndex(13) && c.h == w3).get
    assert(rectOf(box) == Rect(120, 40, 0, 80) && box.label.startsWith("re\n"), s"@6> box at ${rectOf(box)}")

    // "@6>": the resizable is a vertical line on the hole's right side.
    var layout = ResizeRule.snapshot(window, Map(window -> windowResizable))
    ResizeRule.resizeWindow(window, 300, 250)
    ResizeRule.check(layout)
    // the hole's box stretches to the line; the right column moves
    assert(rectOf(center) == Rect(40, 40, 180, 130), s"center ${rectOf(center)}")
    assert(rectOf(right) == Rect(260, 0, 40, 250), s"right column ${rectOf(right)}")
    ResizeRule.resizeWindow(window, w3, w3)
    ResizeRule.check(layout)

    // "@8>": a horizontal line on the hole's top side
    layout = pick(8)
    assert(rectOf(box) == Rect(40, 40, 80, 0) && box.label == "resizable", s"@8> box at ${rectOf(box)}")
    ResizeRule.resizeWindow(window, 300, 250)
    ResizeRule.check(layout)
    assert(rectOf(center) == Rect(40, 90, 180, 80), s"center ${rectOf(center)}")
    ResizeRule.resizeWindow(window, w3, w3)

    // "@2>" and "@4>": the other two sides
    for v <- Seq(2, 4) do
      layout = pick(v)
      ResizeRule.resizeWindow(window, 290, 260)
      ResizeRule.check(layout)
      ResizeRule.resizeWindow(window, w3, w3)

    // "off": no resizable, the boxes stay put
    layout = pick(0)
    assert(!box.visible && window.box == BoxType.FlatBox, "off")
    ResizeRule.resizeWindow(window, 300, 250)
    ResizeRule.check(layout)
    assert(rectOf(center) == Rect(40, 40, 80, 80), s"center ${rectOf(center)}")
    ResizeRule.resizeWindow(window, w3, w3)
