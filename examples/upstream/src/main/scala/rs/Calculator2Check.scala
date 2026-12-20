package rs

import fltk.*
import harness.Find

/** Checks [[Calculator2]] from outside, through its buttons: the display
  * and the number being typed stay in step (upstream: a crash, 24.5 and
  * "04"), 9 / 4 = gives 2.25, the buttons have their keyboard shortcuts, and
  * the hover hook recolors a digit button.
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
      ("9 / 4 =", () => press("9", "/", "4", "="), "2.25"))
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
