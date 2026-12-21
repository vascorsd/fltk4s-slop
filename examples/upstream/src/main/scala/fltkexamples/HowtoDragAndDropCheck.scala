package fltkexamples

import scala.collection.mutable.ListBuffer

import fltk.*

/** Checks [[HowtoDragAndDrop]] from outside: the two windows and boxes; the
  * receiver's handler for the drag-and-drop events (sent with
  * `handleEvent`: they carry no event data), which accepts a drop only after
  * the drag entered and shows each step in the label; and the drop itself,
  * through the FL_PASTE case's method (a check can't set `Fl::event_text()`):
  * the text becomes the label and, a moment later, a message. It never
  * pushes the sender, which would copy to the selection buffer and start a
  * real drag.
  */
object HowtoDragAndDropCheck extends harness.Example:
  def source = harness.Source.fltk("examples/howto-drag-and-drop.cxx")
  def run(): Unit = _root_.fltkexamples.HowtoDragAndDrop.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltkexamples.HowtoDragAndDrop as P
    val titles = App.windows.map(_.label).toSet
    assert(titles == Set("Sender", "Receiver"), titles.toString)
    val (s, r) = (P.sender.box, P.receiver.box)
    assert(s.color == Color(9) && s.label == "Drag\nfrom\nhere.." && s.box == BoxType.FlatBox, s.label)
    assert(r.color == Color(10) && r.label == "..to\nhere" && r.x == 100 && r.w == 100, r.label)

    // a drag that enters, moves and drops: accepted
    assert(r.handleEvent(Event.DndEnter) && r.label == "ENTER", r.label)
    assert(r.handleEvent(Event.DndDrag) && r.label == "drop\nhere", r.label)
    assert(r.handleEvent(Event.DndRelease) && r.label == "RELEASE", r.label)
    // one that leaves first: the label resets and the drop is rejected
    assert(r.handleEvent(Event.DndEnter))
    assert(r.handleEvent(Event.DndLeave) && r.label == "..to\nhere", r.label)
    assert(!r.handleEvent(Event.DndRelease) && r.label == "DND\nREJECTED!", r.label)

    // the drop: the label, then a message from a timer
    val shown = ListBuffer.empty[String]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w => shown += w.child(0).map(_.label).getOrElse(""); w.hide() }
    }
    try
      P.receiver.pasted("It works!")
      assert(r.label == "It works!" && shown.isEmpty, "the message came before the event was done")
      val deadline = System.nanoTime() + 2_000_000_000L
      while shown.isEmpty && System.nanoTime() < deadline do App.waitFor(0.05)
      assert(shown.toList == List("It works!"), shown.toString)
      // nothing dropped: no message
      P.receiver.pasted("")
      val until = System.nanoTime() + 200_000_000L
      while System.nanoTime() < until do App.waitFor(0.05)
      assert(shown.size == 1, shown.toString)
    finally closer.cancel()
    r.label = "..to\nhere" // as it starts, for the screenshot
