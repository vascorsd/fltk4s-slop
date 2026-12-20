package rs

import fltk.*
import harness.Find

/** Checks [[Calculator]] from outside, through its buttons: the display
  * and the number being typed stay in step (upstream: a crash, 24.5 and
  * "04"), 12 + 3 = gives 15, and the buttons have their keyboard shortcuts.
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
    def press(labels: String*): Unit = labels.foreach(l => Find.press(Find.labelled[Button](l)))
    // the shortcuts, checked as set: digits and operators as typed (x is *),
    // = on Enter, CE on Delete, the arrow on BackSpace. Not checked: pressing
    // them, as cfltk can't set event data (the key).
    val shortcuts = List("1" -> Shortcut('1'), "0" -> Shortcut('0'), "." -> Shortcut('.'), "+" -> Shortcut('+'),
      "/" -> Shortcut('/'), "x" -> Shortcut('*'), "=" -> (Shortcut.None + Key.Enter),
      "CE" -> (Shortcut.None + Key.Delete), "@<-" -> (Shortcut.None + Key.BackSpace))
    for (l, sc) <- shortcuts do
      val got = Find.labelled[Button](l).shortcut
      assert(got == sc, s"'$l' has shortcut ${got.code}, expected ${sc.code}")
    // Each step's messages go through the program's channel: its loop shows
    // the result after this timer returns, so each is checked a bit later.
    val steps: List[(String, () => Unit, String)] = List(
      ("CE =", () => press("CE", "="), "0.0"),
      ("12 + .5 =", () => press("1", "2", "+", ".", "5", "="), "12.5"),
      ("a digit after =", () => press("4"), "4"),
      ("C", () => press("C"), "0"),
      ("12 + 3 =", () => press("1", "2", "+", "3", "="), "15.0"))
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
