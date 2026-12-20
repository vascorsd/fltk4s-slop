package fltkexamples

import java.io.ByteArrayOutputStream

import fltk.*
import harness.Find

/** Checks [[BrowserSimple]] from outside: the preselected items, and what
  * the callbacks print (captured from the console) after picking "Three" in
  * the Hold browser and adding "Ddd" to the Multi browser's selection.
  */
object BrowserSimpleCheck extends harness.Example:
  def source = harness.Source.fltk("examples/browser-simple.cxx")
  def run(): Unit = _root_.fltkexamples.BrowserSimple.main(Array.empty)

  /** The lines `f` prints to the console. */
  private def printed(f: => Unit): Vector[String] =
    val out = ByteArrayOutputStream()
    Console.withOut(out)(f)
    out.toString("UTF-8").split("\n", -1).toVector.dropRight(1) // after the last newline: nothing

  override def selfTest(): Unit =
    val hold  = Find.labelled[HoldBrowser]("Hold")
    val multi = Find.labelled[MultiBrowser]("Multi")
    assert(hold.size == 4 && hold.value == 1 && hold.selectedText.contains("One"), s"hold: ${hold.value}")
    assert(multi.size == 4 && multi.selectedItems == IndexedSeq(1, 2), s"multi: ${multi.selectedItems}")
    // pick "Three" in the hold browser: one selection only
    val holdOut = printed { hold.select(3); hold.doCallback() }
    assert(!hold.selected(1) && hold.value == 3, s"hold value ${hold.value}")
    assert(holdOut == Vector("[hold browser] item 3 picked: Three"), holdOut.mkString("|"))
    // add "Ddd" to the multi browser's selection
    val multiOut = printed { multi.select(4); multi.doCallback() }
    assert(multiOut == Vector(
      "[multi browser] item 1 selected: Aaa",
      "[multi browser] item 2 selected: Bbb",
      "[multi browser] item 4 selected: Ddd",
      ""), multiOut.mkString("|"))
