package rs

import fltk.*
import harness.Find

/** Checks [[CustomChoice]] from outside: the arrow button opens the popup;
  * closing it without a pick keeps the choice, picking the 3rd entry shows it.
  */
object CustomChoiceCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/custom_choice.rs")
  def run(): Unit = _root_.rs.CustomChoice.main(Array.empty)

  override def selfTest(): Unit =
    val frame  = Find.all[Frame].head
    val button = Find.labelled[Button]("@2>")
    assert(frame.label == "choice2", s"initial '${frame.label}'")
    // the popup's buttons, while it's open (its nested loop runs the timers)
    def popupButton(label: String): Option[Button] = Find.all[Button].find(_.label == label)
    // open the popup and pick the 3rd entry from a timer while its loop runs
    def pick(): Unit =
      App.addTimeout(0.05)(_ => popupButton("choice3").foreach(_.doCallback()))
      button.doCallback()
    // closing the popup without a pick (it closes itself when it loses
    // focus) keeps the current choice
    var shown = false
    App.addTimeout(0.05) { _ =>
      val popup = popupButton("choice1").flatMap(_.topWindow)
      shown = popup.isDefined
      popup.foreach(_.hide())
    }
    button.doCallback()
    assert(shown, "popup not shown")
    assert(frame.label == "choice2", s"after dismissing: '${frame.label}'")
    pick()
    // If something else took focus before the timer fired (another app, a
    // loaded machine), the popup closed without a pick: try once more.
    if frame.label != "choice3" then pick()
    assert(frame.label == "choice3", s"after picking: '${frame.label}'")
    assert(App.windows.size == 1, s"${App.windows.size} windows shown")
