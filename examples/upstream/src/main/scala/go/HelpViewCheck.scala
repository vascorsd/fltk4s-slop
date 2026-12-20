package go

import fltk.*
import harness.Find

/** Checks [[HelpView]] from outside: Bottom scrolls down, Top back up, and
  * each says so.
  */
object HelpViewCheck extends harness.Example:
  def source = harness.Source.goFltk("examples/helpview/main.go")
  def run(): Unit = Find.keepingOutput(_root_.go.HelpView.main(Array.empty))

  override def selfTest(): Unit =
    val helpView = Find.all[fltk.HelpView].head
    assert(helpView.value.exists(_.endsWith("</ul>The end")))
    assert(helpView.topLine == 0)
    Find.labelled[Button]("Bottom").doCallback()
    val bottom = helpView.topLine
    assert(bottom > 0, s"scrolled to $bottom")
    Find.labelled[Button]("Top").doCallback()
    assert(helpView.topLine == 0)
    assert(helpView.find("The end").isDefined)
    assert(Find.printed == List("Scrolling to bottom", "Scrolling to top"), Find.printed)
