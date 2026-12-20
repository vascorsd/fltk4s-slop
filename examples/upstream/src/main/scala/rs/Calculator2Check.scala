package rs

import fltk.*
import harness.Find

/** Checks [[Calculator2]] from outside, through its buttons and their
  * shortcuts: the display and the number being typed stay in step (upstream:
  * a crash, 24.5 and "04"), 9 / 4 typed on the keyboard gives 2.25, and the
  * hover hook recolors a digit button.
  */
object Calculator2Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/calculator2.rs")
  def run(): Unit = _root_.rs.Calculator2.main(Array.empty)
  override def minSmokeSeconds: Double = 1.5

  private var out: Frame    = null
  private var problems      = List.empty[String]
  private var stepsLeft     = -1

  override def selfTest(): Unit =
    out = Find.all[Frame].head // the display
    def press(labels: String*): Unit = labels.foreach(Find.labelled[Button](_).doCallback())
    // Each step's messages go through the program's channel: its loop shows
    // the result after this timer returns, so each is checked a bit later.
    val steps: List[(String, () => Unit, String)] = List(
      ("CE =", () => press("CE", "="), "0.0"),
      ("12 + .5 =", () => press("1", "2", "+", ".", "5", "="), "12.5"),
      ("a digit after =", () => press("4"), "4"),
      ("C", () => press("C"), "0"),
      // the shortcuts: digits and / as typed, = on Enter
      ("9 / 4 = typed", () => { Find.typeText("9/4"); Find.key(Key.Enter) }, "2.25"))
    def next(rest: List[(String, () => Unit, String)]): Unit =
      stepsLeft = rest.size
      rest match
        case (what, act, want) :: tail =>
          act()
          App.addTimeout(0.1) { _ =>
            if out.label != want then problems ::= s"$what shows '${out.label}', expected '$want'"
            next(tail)
          }
        case Nil => ()
    next(steps)

  override def finalCheck(): Unit =
    assert(problems.isEmpty, problems.reverse.mkString("; "))
    assert(stepsLeft == 0, s"$stepsLeft steps not run")
    assert(out.label == "2.25", s"display shows '${out.label}'")
    // The hover hook works: an Enter event recolors a digit button.
    val b = Find.labelled[Button]("5")
    b.handleEvent(Event.Enter)
    assert(b.color == Color.fromHex(0x2b2b2b), s"hover color ${b.color.toHexString}")
