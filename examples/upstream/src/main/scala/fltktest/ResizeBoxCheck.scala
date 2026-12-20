package fltktest

import fltk.*
import harness.Find

/** Checks [[ResizeBox]] from outside: for each radio button, the boxes
  * move and stretch around the resizable line as FLTK's resize rule says,
  * and go back when the window does; with "off" nothing moves.
  */
object ResizeBoxCheck extends harness.Example:
  def source = harness.Source.fltk("test/resizebox.cxx")
  def run(): Unit = _root_.fltktest.ResizeBox.main(Array.empty)

  override def selfTest(): Unit =
    import ResizeRule.{Rect, rectOf}
    val window = Find.window
    val (w1, w3) = (_root_.fltktest.ResizeBox.w1, _root_.fltktest.ResizeBox.w3)
    val box    = Find.all[Frame].last // the resizable line, made last
    val center = window.children.find(c => c.color == Color.byIndex(8) && c.w == 2 * w1).get
    val right  = window.children.find(c => c.color == Color.byIndex(13) && c.h == w3).get
    val labels = Map(6 -> "@6>", 8 -> "@8>", 4 -> "@4>", 2 -> "@2>", 0 -> "off")

    /** The window's resizable: the line, or none for "off". */
    def resizables(v: Int) = Map[Widget, Option[Widget]](window -> Option.when(v != 0)(box))
    /** Picks a radio button (as a click would) and records the layout FLTK
      * gives a bigger window from then on.
      */
    def pick(v: Int): ResizeRule.Node =
      Find.all[RadioButton].foreach(_.value = false)
      val b = Find.labelled[RadioButton](labels(v))
      b.value = true
      b.doCallback()
      ResizeRule.snapshot(window, resizables(v))

    assert(Find.labelled[RadioButton]("@6>").value, "@6> isn't picked at the start")
    assert(rectOf(box) == Rect(120, 40, 0, 80) && box.label.startsWith("re\n"), s"@6> box at ${rectOf(box)}")

    // "@6>": the resizable is a vertical line on the hole's right side.
    var layout = ResizeRule.snapshot(window, resizables(6))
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
