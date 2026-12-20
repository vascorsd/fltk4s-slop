package rs

import java.io.ByteArrayOutputStream

import fltk.*
import harness.Find

/** Checks [[CompositeWidgets]] from outside: the column lays the three
  * groups out, a group's callback prints its label, and a group's close
  * button hides it while the others fill the space.
  */
object CompositeWidgetsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/composite_widgets.rs")
  def run(): Unit = _root_.rs.CompositeWidgets.main(Array.empty)

  override def selfTest(): Unit =
    val groups = Find.all[Group]
    assert(groups.map(_.label) == Seq("Button 1", "Button 2", "Button 3"), s"groups ${groups.map(_.label)}")
    // the flex column laid them out: 20 margin, 10 pad, equal heights
    val ys = groups.map(_.y)
    assert(ys.head == 20 && groups.forall(_.w == 460), s"layout: y $ys, w ${groups.map(_.w)}")
    // the group's callback prints its label. Not checked: that a push on the
    // group, away from its close button, runs it (the Push handler asks
    // whether the mouse is inside the button): cfltk can't set event data.
    val out = ByteArrayOutputStream()
    Console.withOut(out)(groups(1).doCallback())
    assert(out.toString("UTF-8") == "Button 2\n", s"callback printed '$out'")
    // the inner close button hides its group
    val close = groups(2).child(0).collect { case b: Button => b }.getOrElse(throw AssertionError("no close button"))
    assert(close.label == "@1+", s"close button '${close.label}'")
    Find.press(close)
    assert(!groups(2).visible, "close button didn't hide its group")
    // and the two left share the column: (360 - 10) / 2
    assert(groups.take(2).forall(_.h == 175), s"heights after closing: ${groups.map(_.h)}")
