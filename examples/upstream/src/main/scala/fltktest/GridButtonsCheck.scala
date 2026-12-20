package fltktest

import fltk.*
import harness.Find

/** Checks [[GridButtons]] from outside: the buttons keep their size and
  * pairs, and only the two empty columns grow (equally) with the window.
  */
object GridButtonsCheck extends harness.Example:
  def source = harness.Source.fltk("test/grid_buttons.cxx")
  def run(): Unit = _root_.fltktest.GridButtons.main(Array.empty)

  override def selfTest(): Unit =
    val win  = Find.window
    val grid = Find.all[Grid].head
    val bs   = Seq("New", "Options", "About", "Help", "Quit").map(Find.labelled[fltk.Button](_))
    val Seq(b0, b1, b3, b4, b6) = bs: @unchecked
    def gaps(w: Int): (Int, Int) =
      win.resize(win.x, win.y, w, 200)
      grid.layout()
      assert(bs.forall(b => b.w == 80 && b.h == 30), "buttons keep their size")
      assert(b0.x == 10 && b6.x + 80 == w - 10, s"margins: ${b0.x}, ${w - b6.x - 80}")
      assert(b1.x == b0.x + 90 && b4.x == b3.x + 90, "buttons in pairs, 10 px apart")
      // the empty columns 2 and 5 (each followed by a 10 px gap) take the rest
      (b3.x - 10 - (b1.x + 80), b6.x - 10 - (b4.x + 80))
    val (g2, g5) = gaps(460)
    assert(math.abs(g2 - g5) <= 1, s"empty columns $g2 and $g5")
    val (h2, h5) = gaps(660)
    assert(math.abs(h2 - h5) <= 1 && h2 + h5 == g2 + g5 + 200, s"after resize: $h2 and $h5")
    gaps(460)
