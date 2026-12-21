package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TableAsContainer]] from outside: 50 x 50 cells, each a widget
  * (light buttons in even columns, set by the program's rule; inputs with
  * "row.col" in odd ones). Scrolling makes the table move the widgets onto
  * their cells (CONTEXT_RC_RESIZE).
  */
object TableAsContainerCheck extends harness.Example:
  def source = harness.Source.fltk("examples/table-as-container.cxx")
  def run(): Unit = _root_.fltkexamples.TableAsContainer.main(Array.empty)

  override def selfTest(): Unit =
    val t = Find.labelled[Table]("FLTK widget table")
    assert(t.rows == 50 && t.cols == 50 && t.children.size == 2500, s"${t.rows} x ${t.cols}, ${t.children.size} children")
    def at(r: Int, c: Int) = t.child(r * 50 + c).get
    at(3, 4) match
      case b: LightButton => assert(b.label == "3/4 " && b.value == (((3 + 4 * 2) & 4) != 0), s"3/4: ${b.label} ${b.value}")
      case other          => throw AssertionError(s"cell 3/4 is $other")
    at(3, 5) match
      case i: Input => assert(i.value == "3.5", i.value)
      case other    => throw AssertionError(s"cell 3/5 is $other")
    assert((0 until 50).map(c => at(0, c).isInstanceOf[LightButton]) == (0 until 50).map(_ % 2 == 0), "button / input columns")
    def onItsCell(r: Int, c: Int) =
      val w = at(r, c)
      t.findCell(TableContext.Table, r, c).contains((w.x, w.y, w.w, w.h))
    t.rowPosition = 20
    t.colPosition = 10
    App.waitFor(0.05)
    assert(t.rowPosition == 20 && onItsCell(20, 10) && onItsCell(25, 13), s"after scrolling: cell 20/10 at ${(at(20, 10).x, at(20, 10).y)}")
    t.rowPosition = 0
    t.colPosition = 0
    App.waitFor(0.05)
    assert(onItsCell(0, 0) && onItsCell(2, 3), "after scrolling back")
