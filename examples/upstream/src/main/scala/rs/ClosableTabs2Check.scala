package rs

import fltk.*
import harness.Find

/** Checks [[ClosableTabs2]] from outside: tab 3 starts in front; after
  * clicking tab 5 and closing tab 3, tabs 1, 2, 4 and 5 are left with tab
  * 5 in front.
  */
object ClosableTabs2Check extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/closable_tabs2.rs")
  def run(): Unit = _root_.rs.ClosableTabs2.main(Array.empty)

  // the row of tab buttons (label + close button groups), and the contents
  // group next to it
  private def tabLabels: Pack = Find.all[Pack].head
  private def contents: GroupExt =
    tabLabels.parent.flatMap(_.child(1)).collect { case g: GroupExt => g }.getOrElse(throw AssertionError("no contents"))
  private def labelGroup(i: Int): GroupExt = tabLabels.child(i).get.asInstanceOf[GroupExt]
  /** The tabs shown in front: their label group drawn without a box. */
  private def foreground: Seq[Int] =
    (0 until tabLabels.childCount).filter(i => labelGroup(i).box == BoxType.NoBox && labelGroup(i).labelColor == Color.Selection)

  // Click "tab 5" (foreground), then the close button of "tab 3".
  override def selfTest(): Unit =
    assert(foreground == Seq(2) && contents.child(2).get.visible, s"foreground $foreground")
    assert((0 until 5).filter(contents.child(_).get.visible) == Seq(2), "other contents shown")
    Find.labelled[Button]("tab 5").doCallback()
    Find.labelled[Button]("tab 3").parent.flatMap(_.child(1)).get.doCallback()

  override def finalCheck(): Unit =
    assert(contents.childCount == 4 && tabLabels.childCount == 4, s"${contents.childCount} tabs")
    // The labels left are tabs 1, 2, 4 and 5; tab 5 (index 3 now) is in front.
    val labels = (0 until 4).map(i => labelGroup(i).child(0).get.label)
    assert(labels == Seq("tab 1", "tab 2", "tab 4", "tab 5"), labels.toString)
    assert(foreground == Seq(3), s"foreground $foreground")
    assert((0 until 4).filter(contents.child(_).get.visible) == Seq(3), "tab 5 contents hidden, or others shown")
