package fltkexamples

import fltk.*
import harness.Find

/** Checks [[DraggableGroup]] from outside, with real mouse events: a right
  * drag moves a direct child, raised while it moves and kept inside its
  * group's borders; the left button, and children of children, aren't
  * dragged; a plain group drags its squares along; and a button's message
  * goes 2 s after the last click.
  */
object DraggableGroupCheck extends harness.Example:
  def source = harness.Source.fltk("examples/draggable-group.cxx")
  def run(): Unit = _root_.fltkexamples.DraggableGroup.main(Array.empty)
  override def minSmokeSeconds = 3.5

  private var status: Frame   = null
  private var button2: Button = null
  private var problems        = List.empty[String]

  private def message(b: Button) = s"button_cb: '${b.label}'.\n"

  override def selfTest(): Unit =
    def pos(w: Widget) = (w.x, w.y)
    def same(a: Widget, b: Option[Widget]) = b.exists(_.raw == a.raw)
    val area      = Find.labelled[Group]("Use the right mouse button (MB3)\nto drag objects")
    val List(dobj, dobj3) = Find.all[Group].filter(_.label == "DraggableGroup"): @unchecked
    val dobj2     = Find.labelled[Group]("Fl_Group")
    val dobj4     = dobj3.child(0).get.asInstanceOf[Group]
    val b1        = dobj.child(0).get
    val b3        = dobj2.child(0).get
    val b5        = dobj4.child(0).get
    val button1   = Find.labelled[Button]("Fl_Button inside DraggableGroup")
    button2 = Find.labelled[Button]("Fl_Button outside DraggableGroup")
    status = Find.labelled[Frame]("Messages ...")
    val bbx = BoxType.UpBox.dx
    val bby = BoxType.UpBox.dy

    // The mouse moves to (x, y) first: FLTK then knows the widget below it.
    def press(x: Int, y: Int, button: Int = 3) =
      Find.mouse(Event.Move, area, x, y)
      Find.mouse(Event.Push, area, x, y, button = button)
    def drag(x: Int, y: Int, button: Int = 3)    = Find.mouse(Event.Drag, area, x, y, button = button)
    def release(x: Int, y: Int, button: Int = 3) = Find.mouse(Event.Released, area, x, y, button = button)

    assert(dobj.find(b1) == 0 && dobj.childCount == 2)
    // right-press on the red square in dobj (5,5 into it): it's raised to the top
    press(30, 30)
    assert(dobj.find(b1) == 1, s"raised to ${dobj.find(b1)}")
    // drag it: it keeps the offset of the press
    drag(60, 70)
    assert(pos(b1) == (55, 65), s"b1 at ${pos(b1)}")
    // dragged too far: kept inside dobj's borders
    drag(1000, -50)
    assert(pos(b1) == (5 + 140 - 20 - bbx, 5 + bby), s"b1 clamped at ${pos(b1)}")
    drag(-1000, 1000)
    assert(pos(b1) == (5 + bbx, 5 + 140 - 20 - bby), s"b1 clamped at ${pos(b1)}")
    // release: the order is restored
    release(0, 0)
    assert(dobj.find(b1) == 0, s"b1 back at ${dobj.find(b1)}")
    // a drag without a press moves nothing
    val b1At = pos(b1)
    drag(b1.x + 30, b1.y - 30)
    assert(pos(b1) == b1At, s"b1 moved to ${pos(b1)} without a press")
    // the left button doesn't drag
    press(b1.x + 5, b1.y + 5, button = 1)
    drag(b1.x + 30, b1.y - 30, button = 1)
    release(b1.x + 30, b1.y - 30, button = 1)
    assert(pos(b1) == b1At && dobj.find(b1) == 0, s"a left drag moved b1 to ${pos(b1)}")
    // only direct children are dragged: b1 is dobj's, not the area's
    press(b1.x + 5, b1.y + 5)
    release(b1.x + 5, b1.y + 5)
    assert(same(dobj, b1.parent) && dobj.find(b1) == 0 && pos(dobj) == (5, 5), s"b1 in ${b1.parent.map(_.label)}, dobj at ${pos(dobj)}")
    // b3 belongs to the plain Fl_Group, which doesn't drag its children
    val (b3At, dobj2At) = (pos(b3), pos(dobj2))
    press(20, 300); drag(60, 330); release(60, 330)
    assert(pos(b3) == b3At && pos(dobj2) == dobj2At, s"b3 at ${pos(b3)}, dobj2 at ${pos(dobj2)}")
    // b5 belongs to the nested dobj4, not to dobj3
    press(260, 20); release(260, 20)
    assert(same(dobj4, b5.parent) && dobj4.find(b5) == 0 && pos(dobj4) == (250, 10), s"b5 in ${b5.parent.map(_.label)}")
    // drag the plain group in the area: its squares move with it
    press(10, 285)
    assert(area.find(dobj2) == area.childCount - 1, s"dobj2 raised to ${area.find(dobj2)}")
    drag(110, 185)
    assert(pos(dobj2) == (105, 180) && pos(b3) == (b3At._1 + 100, b3At._2 - 100), s"dobj2 at ${pos(dobj2)}, b3 at ${pos(b3)}")
    release(110, 185)
    assert(area.find(dobj2) == 1, s"dobj2 back at ${area.find(dobj2)}")
    // and back
    press(110, 185); drag(10, 285); release(10, 285)
    assert(pos(dobj2) == (5, 280) && pos(b3) == b3At, s"dobj2 at ${pos(dobj2)}, b3 at ${pos(b3)}")
    // move the red square back where it was
    press(b1.x + 1, b1.y + 1); drag(26, 26); release(26, 26)
    assert(pos(b1) == (25, 25), s"b1 at ${pos(b1)}")
    assert(same(area, button1.parent) && !same(area, button2.parent))

    // the buttons show a message, cleared 2 s after the last click
    button1.doCallback()
    assert(status.label == message(button1), s"status '${status.label}'")
    App.addTimeout(0.5) { _ =>
      button2.doCallback()
      if status.label != message(button2) then problems ::= s"status '${status.label}' after button 2"
    }
    App.addTimeout(2.2) { _ =>
      if status.label != message(button2) then problems ::= s"cleared 2 s after the first click, not the last: '${status.label}'"
    }
    App.addTimeout(2.7) { _ =>
      if status.label != "" then problems ::= s"not cleared 2 s after the last click: '${status.label}'"
      button2.doCallback() // the screenshot shows the message
    }

  override def finalCheck(): Unit =
    assert(problems.isEmpty, problems.reverse.mkString("; "))
    assert(status.label == message(button2), s"status '${status.label}'")
