package sevenguis

import fltk.*
import harness.Find

/** Checks [[Counter]] from outside: three clicks count to 3, and the row
  * keeps go-fltk's layout (FLTK's Flex defaults, a 5 px gap).
  */
object CounterCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/7GUIs/counter/main.go")
  def run(): Unit = _root_.sevenguis.Counter.main(Array.empty)

  override def selfTest(): Unit =
    val text = Find.all[Output].head
    val btn  = Find.labelled[Button]("Count")
    for _ <- 1 to 3 do btn.doCallback()
    assert(text.value == "3", s"'${text.value}'")
    assert(text.w + btn.w + 5 == 140 && btn.x == text.x + text.w + 5 && text.h == 25, s"layout ${text.w} ${btn.x}")
