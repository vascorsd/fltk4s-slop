package fltktest

import fltk.*
import harness.Find

/** Checks [[GridAlignment]] from outside, at two window sizes: the blue
  * boxes fill the top row's cells, so they give each column's extent; the
  * other widgets are placed against them as their alignment says (filled,
  * centered, in a corner, stretched one way, spanning cells).
  */
object GridAlignmentCheck extends harness.Example:
  def source = harness.Source.fltk("test/grid_alignment.cxx")
  def run(): Unit = _root_.fltktest.GridAlignment.main(Array.empty)

  override def selfTest(): Unit =
    val win = Find.window
    val grid = _root_.fltktest.GridAlignment.grid
    val c = grid.children
    assert(c.size == 32, s"${c.size} children")
    // creation order: per column a blue (row 0) and a red (row 6) box; per
    // row 1..5 a red (column 0) and a green (column 6) box; two magenta;
    // the line, the title, the footer, two inputs, the button
    val blue   = (0 until 7).map(i => c(2 * i))
    val red6   = (0 until 7).map(i => c(2 * i + 1))
    val red    = (1 to 5).map(r => r -> c(14 + 2 * (r - 1))).toMap
    val green  = (1 to 5).map(r => r -> c(15 + 2 * (r - 1))).toMap
    val (magenta4, magenta5, line, title, footer) = (c(24), c(25), c(26), c(27), c(28))
    val inputs = List(c(29), c(30), c(31))
    def right(w: Widget) = w.x + w.w
    def bottom(w: Widget) = w.y + w.h
    def cx(w: Widget) = w.x + w.w / 2
    def cy(w: Widget) = w.y + w.h / 2

    def dump = c.zipWithIndex.map((w, i) => s"$i:${w.x},${w.y},${w.w}x${w.h}").mkString(" ")
    def check(w: Int, h: Int): Unit =
      win.resize(win.x, win.y, w, h)
      // columns: margin 8, gap 4; column 5 stays 4 wide; rows 0 and 6 are 40 high
      assert(blue.head.x == grid.x + 8 && blue.head.y == grid.y + 8, s"first cell at ${blue.head.x},${blue.head.y}")
      assert(blue.sliding(2).forall(p => p(1).x == right(p(0)) + 4), blue.map(b => (b.x, b.w)).toString)
      assert(right(blue.last) == grid.x + grid.w - 8 && blue(5).w == 4, dump)
      assert(blue.forall(_.h == blue.head.h) && red6.forall(_.h == blue.head.h) && bottom(red6.head) == grid.y + grid.h - 8, dump)
      assert(red6.zip(blue).forall((r, b) => r.x == b.x && r.w == b.w), dump)
      // column 0: filled; centered; bottom right twice; top right
      assert(red(1).x == blue(0).x && red(1).w == blue(0).w && red(1).y == bottom(blue(0)) + 4, dump)
      assert(red(2).w == 20 && cx(red(2)) == cx(blue(0)) && cy(red(2)) == cy(green(2)), s"centered at ${cx(red(2))},${cy(red(2))}")
      for r <- List(3, 4) do
        assert(right(red(r)) == right(blue(0)) && bottom(red(r)) == cy(green(r)) + 20, s"row $r at ${red(r).x},${red(r).y}")
      assert(right(red(5)) == right(blue(0)) && red(5).w == 20, dump)
      // column 6: centered
      assert(green.values.forall(g => g.w == 20 && cx(g) == cx(blue(6))), dump)
      // column 1: bottom left in row 4, top left in row 5 (as the red boxes)
      assert(magenta4.x == blue(1).x && bottom(magenta4) == bottom(red(4)) && magenta4.w == 20, dump)
      assert(magenta5.x == blue(1).x && magenta5.y == red(5).y && magenta5.h == 20, dump)
      // the title spans columns 1..5 of row 1; the line rows 1..5 of column 5, at its right
      assert(title.x == blue(1).x && right(title) == right(blue(5)) && title.y == red(1).y && title.h == red(1).h, dump)
      assert(line.w == 2 && right(line) == right(blue(5)) && line.y == red(1).y && bottom(line) == bottom(footer), dump)
      // the footer: columns 2..4 of row 5, at its bottom, 10 high; the inputs
      // and the button: columns 3..4, 30 high
      assert(footer.x == blue(2).x && right(footer) == right(blue(4)) && footer.h == 10, dump)
      assert(inputs.forall(i => i.x == blue(3).x && right(i) == right(blue(4)) && i.h == 30), dump)
      assert(inputs.zip(List(2, 3, 4)).forall((i, r) => cy(i) == cy(green(r))), inputs.map(cy).toString)
      // the gap below row 5 is 12 px, the others 4
      assert(red(5).y == bottom(red(4)) + 4 && red6.head.y == bottom(footer) + 12,
        s"row 5 at ${red(5).y}, row 4 ends at ${bottom(red(4))}; row 6 at ${red6.head.y}, row 5 ends at ${bottom(footer)}")
      // rows 2..4 (weight 0) stay 40 high (bottom-right boxes end 20 below
      // the centre); rows 0, 5, 6 (weight 50) and 1 (90) share the rest
      val row5 = bottom(footer) - red(5).y
      val rows = List(blue.head.h, red(1).h, 40, 40, 40, row5, red6.head.h)
      assert(rows.sum + 5 * 4 + 12 == grid.h - 2 * 8, s"rows $rows")
      // Fl_Grid's rule (src/Fl_Grid.cxx:410-445): each row gets
      // int(space * weight / total + 0.5) more; the rounding difference goes
      // to the row with the highest weight (row 1)
      val weights = List(50, 90, 0, 0, 0, 50, 50)
      val space = grid.h - 2 * 8 - (5 * 4 + 12) - 7 * 40
      val add = weights.map(wt => if wt > 0 then (space * wt).toFloat / weights.sum + 0.5f else 0f).map(_.toInt)
      val expected = add.map(_ + 40).updated(1, 40 + add(1) + space - add.sum)
      assert(rows == expected, s"rows $rows, expected $expected")
    check(440, 350)
    check(700, 500)
    check(440, 350)
