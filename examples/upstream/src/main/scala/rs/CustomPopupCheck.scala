package rs

import java.io.ByteArrayOutputStream

import fltk.*
import harness.Find

/** Checks [[CustomPopup]] from outside: a right click opens the popup of
  * 25 px buttons; picking one prints it, closing it without a pick (what Esc
  * does) prints an empty line, not the last pick.
  */
object CustomPopupCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/custom_popup.rs")
  def run(): Unit = _root_.rs.CustomPopup.main(Array.empty)

  override def selfTest(): Unit =
    val frame = Find.labelled[Frame]("Right click me!")
    val (cx, cy) = (frame.x + frame.w / 2, frame.y + frame.h / 2)
    /** What a right click on the frame prints: the popup runs its nested
      * loop (and the timers set before) inside the click's handler.
      */
    def rightClick(): String =
      val out = ByteArrayOutputStream()
      Console.withOut(out)(Find.mouse(Event.Push, frame, cx, cy, button = 3))
      Find.mouse(Event.Released, frame, cx, cy, button = 3)
      out.toString("UTF-8")

    var heights = Seq.empty[Int]
    // pick the 3rd item from a timer while the nested loop runs
    def item(label: String) = Find.all[Button].find(_.label == label)
    App.addTimeout(0.05) { _ =>
      heights = Seq("1st item", "2nd item").flatMap(item).map(_.h)
      item("BorderFrame").foreach(_.doCallback())
    }
    val v = rightClick()
    assert(v == "BorderFrame\n", s"popup printed '$v'")
    assert(App.windows.size == 1, "popup still shown")
    assert(heights == Seq(25, 25), s"button heights $heights")
    // closing it without a pick (what Esc does) returns nothing, not the last pick
    App.addTimeout(0.05)(_ => item("1st item").flatMap(_.topWindow).foreach(_.hide()))
    val none = rightClick()
    assert(none == "\n", s"dismissed popup printed '$none'")
