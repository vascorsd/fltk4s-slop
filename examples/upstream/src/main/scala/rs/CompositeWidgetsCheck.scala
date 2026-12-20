package rs

import java.io.ByteArrayOutputStream

import fltk.*
import harness.Find

/** Checks [[CompositeWidgets]] from outside: the column lays the three
  * groups out, a click on one runs its callback (which prints its label),
  * and a group's close button hides it while the others fill the space.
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
    // a click on the group, away from its close button, runs its callback
    val g   = groups(1)
    val out = ByteArrayOutputStream()
    Console.withOut(out)(Find.mouse(Event.Push, g, g.x + 50, g.y + g.h / 2))
    Find.mouse(Event.Released, g, g.x + 50, g.y + g.h / 2)
    assert(out.toString("UTF-8") == "Button 2\n", s"clicked '$out'")
    // the inner close button hides its group
    val close = groups(2).child(0).getOrElse(throw AssertionError("no close button"))
    assert(close.label == "@1+", s"close button '${close.label}'")
    close.doCallback()
    assert(!groups(2).visible, "close button didn't hide its group")
    // and the two left share the column: (360 - 10) / 2
    assert(groups.take(2).forall(_.h == 175), s"heights after closing: ${groups.map(_.h)}")
