package rs

import fltk.*
import harness.Find

/** Checks [[ThreadsWindows]] from outside, with its real 1 s workers: the
  * buttons are disabled while a worker runs, two "+" report 2 and a later
  * "-" brings it to 1, each result shown in the message window, and the
  * buttons come back.
  */
object ThreadsWindowsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/threads_windows.rs")
  def run(): Unit = _root_.rs.ThreadsWindows.main(Array.empty)
  override def minSmokeSeconds = 3.3

  private var butInc: Button = null
  private var butDec: Button = null
  private var frame: Frame   = null
  private var problems       = List.empty[String]

  /** The message window's text, if it's shown. */
  private def message: Option[String] = Find.all[HelpView].headOption.flatMap(_.value)

  override def selfTest(): Unit =
    butInc = Find.labelled[Button]("+")
    butDec = Find.labelled[Button]("-")
    frame = Find.all[Frame].head
    butInc.doCallback()
    butInc.doCallback()
    App.addTimeout(0.3) { _ =>
      if butInc.active || butDec.active then problems ::= "buttons active while the workers run"
      if frame.label != "0" then problems ::= s"label '${frame.label}' before the workers finished"
    }
    // both workers have reported (after 1 s): "-" starts a third
    App.addTimeout(1.4) { _ =>
      if frame.label != "2" then problems ::= s"label '${frame.label}' after two +"
      if message != Some("Incremented") then problems ::= s"message $message after two +"
      butDec.doCallback()
    }

  override def finalCheck(): Unit =
    assert(problems.isEmpty, problems.reverse.mkString("; "))
    assert(frame.label == "1", s"label '${frame.label}'")
    assert(message == Some("Decremented"), s"message $message")
    assert(butInc.active && butDec.active, "buttons left inactive")
