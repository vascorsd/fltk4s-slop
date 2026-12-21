package learn.recipes

import fltk.*
import harness.Find

/** Search after a pause: three keystrokes in a row leave the list alone and
  * one timer pending; 0.3 s later one search has run, on the last text.
  */
object DebouncedSearch extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/DebouncedSearch.scala",
    "I want to search only when the user stops typing",
  )
  def run(): Unit = _root_.recipes.DebouncedSearch.main(Array.empty)

  override def minSmokeSeconds = 1.5
  private def list   = Find.all[Browser].head
  private def status = Find.all[Frame].head.label

  override def selfTest(): Unit =
    assert(list.size == 33 && status == "33 found (searches so far: 1)", s"at the start: ${list.size}, $status")
    val query = Find.all[Input].head
    for text <- List("b", "be", "ber") do Find.enter(query, text)
    assert(list.size == 33 && App.pendingTimeouts == 1, s"searched while typing: ${list.size}, ${App.pendingTimeouts} timers")

  override def finalCheck(): Unit =
    val found = (1 to list.size).flatMap(list.text).toList
    assert(found == List("blackberry", "blueberry", "cranberry", "raspberry", "strawberry"), s"found $found")
    assert(status == "5 found (searches so far: 2)" && App.pendingTimeouts == 0, s"$status, ${App.pendingTimeouts} timers")
