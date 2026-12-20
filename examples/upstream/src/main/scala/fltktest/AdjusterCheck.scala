package fltktest

import fltk.*
import harness.Find

/** Checks [[Adjuster]] from outside: one wide and one tall adjuster, each
  * box shows its own adjuster's formatted value.
  */
object AdjusterCheck extends harness.Example:
  def source = harness.Source.fltk("test/adjuster.cxx")
  def run(): Unit = _root_.fltktest.Adjuster.main(Array.empty)

  override def selfTest(): Unit =
    val List(a1, a2) = Find.all[fltk.Adjuster]: @unchecked
    val List(b1, b2) = Find.all[Frame]: @unchecked
    assert(a1.w > a1.h && a2.h > a2.w, "one wide and one tall adjuster")
    val before = b1.label
    assert(before == a1.format && before.toDoubleOption.contains(0.0), s"initial label '$before'")
    a1.value = 2.5
    a1.doCallback()
    assert(b1.label == a1.format && b1.label.toDoubleOption.contains(2.5), s"label after change: '${b1.label}'")
    assert(b2.label == a2.format && b2.label != b1.label, "the other box is independent")
