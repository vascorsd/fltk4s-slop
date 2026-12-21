package fltktest

import fltk.*
import harness.Find

/** Checks [[FlexDemo]] from outside: the fixed sizes, margins and gaps of the
  * nested rows and columns at two window sizes, and the toggle button hiding
  * and showing the OK button and Box2 and adding and deleting "Box3".
  */
object FlexDemoCheck extends harness.Example:
  def source = harness.Source.fltk("test/flex_demo.cxx")
  def run(): Unit = _root_.fltktest.FlexDemo.main(Array.empty)

  override def selfTest(): Unit =
    val win = Find.window
    // in creation order: the column, row 1, its column, row 2, its column, row 4
    val List(col, row1, col1, row2, col2, row4) = Find.all[Flex]: @unchecked
    val something1 = Find.labelled[fltk.Button]("Something1")
    val something2 = Find.labelled[fltk.Button]("Something2")
    val toggle = Find.labelled[fltk.Button]("hide OK button")
    val box2 = Find.labelled[Frame]("Box2")
    val okay = row2.child(2).get
    assert(okay.label == "OK")

    def checkLayout(w: Int, h: Int): Unit =
      win.resize(win.x, win.y, w, h)
      assert(col.x == 5 && col.y == 5 && col.w == w - 10 && col.h == h - 10, s"col ${col.w}x${col.h}")
      // margins 6, 10, 6, 10 and a 6 px gap; rows 2 and 4 fixed at 90 and 30
      val rows = List(row1, row2, something1, row4, something2)
      assert(rows.forall(r => r.x == col.x + 6 && r.w == col.w - 12), rows.map(r => (r.x, r.w)).toString)
      assert(row1.y == col.y + 10, s"row 1 at ${row1.y}")
      rows.sliding(2).foreach { case List(a, b) => assert(b.y == a.y + a.h + 6, s"gap ${a.y + a.h} -> ${b.y}") }
      assert(something2.y + something2.h == col.y + col.h - 10, s"Something2 ends at ${something2.y + something2.h}")
      assert(row2.h == 90 && row4.h == 30, s"rows ${row2.h}, ${row4.h}")
      // the flexible rows share what is left
      val flexible = List(row1.h, something1.h, something2.h)
      assert(flexible.max - flexible.min <= 1 && flexible.sum == col.h - 20 - 4 * 6 - 120, flexible.toString)
      // row 2: Box2 50 wide, its column 100, no gap; laid out inside its
      // down box's 2 px frame (Fl_Flex.cxx:194-197)
      assert(box2.w == 50 && col2.w == 100, s"Box2 ${box2.w}, column ${col2.w}")
      val inRow2 = row2.children.toList
      assert(inRow2.head.x == row2.x + 2 && inRow2.sliding(2).forall { case List(a, b) => b.x == a.x + a.w } &&
        col2.x + col2.w == row2.x + row2.w - 2 && inRow2.forall(_.y == row2.y + 2), s"row 2 at ${row2.x}..${row2.x + row2.w}: ${inRow2.map(c => (c.x, c.w))}")
      // row 4: Cancel and OK 100 wide
      assert(row4.child(0).get.w == 100 && row4.child(1).get.w == 100 && row4.child(2).get.x == row4.x + 200, row4.children.map(c => (c.x, c.w)).toString)
      // column 1: a 5 px margin and gap; column 2: no margin, a 5 px gap
      val List(top1, bottom1) = col1.children.toList: @unchecked
      assert(top1.x == col1.x + 5 && top1.y == col1.y + 5 && bottom1.y == top1.y + top1.h + 5, s"Top1 at ${top1.x},${top1.y}")
      assert(bottom1.y + bottom1.h == col1.y + col1.h - 5, s"Bottom1 ends at ${bottom1.y + bottom1.h}, column at ${col1.y + col1.h}")
      val List(top2, bottom2) = col2.children.toList: @unchecked
      assert(top2.x == col2.x && top2.y == col2.y && bottom2.y == top2.y + top2.h + 5, s"Top2 at ${top2.x},${top2.y}")
    checkLayout(640, 480)
    checkLayout(900, 600)
    checkLayout(640, 480)

    // the toggle: hides OK and Box2, the others in row 2 share their space;
    // a "Box3" appears in row 1 before its column
    assert(row1.childCount == 5)
    val inputWidth = row2.child(3).get.w
    Find.press(toggle)
    assert(!okay.visible && !box2.visible && toggle.label == "show OK button")
    assert(row2.child(3).get.w > inputWidth, s"input ${row2.child(3).get.w} after hiding, $inputWidth before")
    assert(row1.childCount == 6 && row1.child(4).get.label == "Box3" && row1.child(5).get == col1)
    val box3 = row1.child(4).get
    assert(box3.w > 0 && box3.x + box3.w == col1.x, s"Box3 at ${box3.x}, ${box3.w} wide; column 1 at ${col1.x}")
    Find.press(toggle)
    assert(okay.visible && box2.visible && toggle.label == "hide OK button")
    assert(row2.child(3).get.w == inputWidth && box2.w == 50)
    assert(row1.childCount == 5 && row1.children.forall(_.label != "Box3"))
    assert(box3.isDeleted)
