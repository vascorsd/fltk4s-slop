package rs

import fltk.*
import harness.Find

/** Checks [[Calculator]] from outside, through its buttons and their
  * shortcuts: the display and the number being typed stay in step (upstream:
  * a crash, 24.5 and "04"), and 12 + 3 typed on the keyboard gives 15.
  */
object CalculatorCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/calculator.rs")
  def run(): Unit = _root_.rs.Calculator.main(Array.empty)
  override def minSmokeSeconds: Double = 1.5

  private var out: Output   = null
  private var problems      = List.empty[String]
  private var stepsLeft     = -1

  override def selfTest(): Unit =
    out = Find.all[Output].head
    def press(labels: String*): Unit = labels.foreach(Find.labelled[Button](_).doCallback())
    // Each step's messages go through the program's channel: its loop shows
    // the result after this timer returns, so each is checked a bit later.
    val steps: List[(String, () => Unit, String)] = List(
      ("CE =", () => press("CE", "="), "0.0"),
      ("12 + .5 =", () => press("1", "2", "+", ".", "5", "="), "12.5"),
      ("a digit after =", () => press("4"), "4"),
      ("C", () => press("C"), "0"),
      // the shortcuts: digits and + as typed, = on Enter
      ("12 + 3 = typed", () => { Find.typeText("12+3"); Find.key(Key.Enter) }, "15.0"))
    def next(rest: List[(String, () => Unit, String)]): Unit =
      stepsLeft = rest.size
      rest match
        case (what, act, want) :: tail =>
          act()
          App.addTimeout(0.1) { _ =>
            if out.value != want then problems ::= s"$what shows '${out.value}', expected '$want'"
            next(tail)
          }
        case Nil => ()
    next(steps)

  override def finalCheck(): Unit =
    assert(problems.isEmpty, problems.reverse.mkString("; "))
    assert(stepsLeft == 0, s"$stepsLeft steps not run")
    assert(out.value == "15.0", s"display shows '${out.value}'")
    // The packs were laid out when drawn: the buttons are side by side.
    val (b1, b2) = (Find.labelled[Button]("1"), Find.labelled[Button]("2"))
    assert(b2.x == b1.x + 90, s"'2' at x=${b2.x}, '1' at ${b1.x}")
