package fltkexamples

import fltk.*
import harness.Find

/** Checks [[DraggableGroup]] from outside: the nested draggable groups,
  * the plain group and the buttons are where the program puts them, and a
  * button's message goes 2 s after the last click.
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

    // the nesting: dobj (b1, b2), the plain dobj2 (b3) and dobj3 (the nested
    // dobj4, with b5) in the area; button 1 in the area, button 2 outside it
    assert(dobj.find(b1) == 0 && dobj.childCount == 2, s"b1 at ${dobj.find(b1)} of ${dobj.childCount}")
    assert(same(dobj, b1.parent) && same(dobj2, b3.parent) && same(dobj4, b5.parent) && same(dobj3, dobj4.parent),
      "children in the wrong groups")
    assert(Seq(dobj, dobj2, dobj3).forall(g => same(area, g.parent)), "groups not in the area")
    assert(same(area, button1.parent) && !same(area, button2.parent))
    assert(pos(dobj) == (5, 5) && pos(b1) == (25, 25) && pos(dobj2) == (5, 280) && pos(b3) == (15, 290) &&
      pos(dobj4) == (250, 10) && pos(b5) == (255, 15), s"dobj ${pos(dobj)}, b1 ${pos(b1)}, dobj2 ${pos(dobj2)}, b3 ${pos(b3)}")
    // Not checked: right drags moving a direct child (raised while it moves,
    // kept inside its group's borders, its order restored on release), the
    // left button and children of children not being dragged, and a plain
    // group dragging its squares along. The handler reads the mouse button
    // and position, and cfltk can't set event data.

    // the buttons show a message, cleared 2 s after the last click
    Find.press(button1)
    assert(status.label == message(button1), s"status '${status.label}'")
    App.addTimeout(0.5) { _ =>
      Find.press(button2)
      if status.label != message(button2) then problems ::= s"status '${status.label}' after button 2"
    }
    App.addTimeout(2.2) { _ =>
      if status.label != message(button2) then problems ::= s"cleared 2 s after the first click, not the last: '${status.label}'"
    }
    App.addTimeout(2.7) { _ =>
      if status.label != "" then problems ::= s"not cleared 2 s after the last click: '${status.label}'"
      Find.press(button2) // the screenshot shows the message
    }

  override def finalCheck(): Unit =
    assert(problems.isEmpty, problems.reverse.mkString("; "))
    assert(status.label == message(button2), s"status '${status.label}'")
