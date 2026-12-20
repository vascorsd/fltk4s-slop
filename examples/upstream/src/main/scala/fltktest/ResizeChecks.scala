package fltktest

import fltk.*
import harness.Find

/** What the checks of FLTK's resize examples share: finding their widgets
  * from outside, and recording the layout FLTK resizes them from.
  */
private[fltktest] object ResizeChecks:
  /** The group labelled `label`. */
  def group(label: String): Group = Find.labelled[Group](label)

  /** The child of `g` labelled `label`. */
  def child(g: GroupExt, label: String): Widget =
    g.children.find(_.label == label).getOrElse(
      throw AssertionError(s"no '$label' in ${ResizeRule.describe(g)}: ${g.children.map(_.label)}"))

  /** The children of `g` that are groups, in order. */
  def groups(g: GroupExt): Seq[Group] = g.children.collect { case c: Group => c }

  /** The group holding `w`. */
  def parentGroup(w: Widget): Group = w.parent match
    case Some(g: Group) => g
    case other          => throw AssertionError(s"${ResizeRule.describe(w)} is in $other")

  /** The layout FLTK resizes `win` from, recorded at the size the program
    * built it with (`built`): FLTK lays children out from where they were
    * on their group's first resize (`Fl_Group::bounds()`), so at that size
    * every widget is back where the program put it. `left` is the size the
    * program then gave the window, waited for first and restored after.
    * `resizables` gives each group's resizable as the program set it
    * ([[ResizeRule.snapshot]]).
    */
  def layoutAt(win: WindowExt, built: (Int, Int), left: (Int, Int), resizables: Map[Widget, Option[Widget]]): ResizeRule.Node =
    ResizeRule.resizeWindow(win, left._1, left._2)
    ResizeRule.resizeWindow(win, built._1, built._2)
    val layout = ResizeRule.snapshot(win, resizables)
    ResizeRule.resizeWindow(win, left._1, left._2)
    layout

  /** The resizables of the four-example layout of resize-example1 to 3c:
    * the window's is the outer group, the outer group's the bottom-right
    * example, the "Original Size" example has none, and each arrow group's
    * is its arrow. `inner` adds the examples' own (the "Original Size"
    * example still has none).
    */
  def fourExamples(win: WindowExt, inner: Map[Widget, Option[Widget]]): Map[Widget, Option[Widget]] =
    val outer  = groups(win).head
    val arrows = Seq("Initial\nwidth", "Resized\nwidth", "Initial\nheight", "Resized\nheight").map(Find.labelled[Frame](_))
    Map[Widget, Option[Widget]](win -> Some(outer), outer -> Some(group("Horizontally and Vertically Resized")))
      ++ arrows.map(a => parentGroup(a) -> Some(a)) ++ inner + (group("Original Size") -> None)

  /** The resizables of the two-example layout of resize-example4a to 5c:
    * the window's is the outer group, the outer group's the resized example
    * (labelled `resized`), and each arrow's group's is its arrow. `inner`
    * adds the examples' own.
    */
  def twoExamples(win: WindowExt, resized: String, inner: Map[Widget, Option[Widget]]): Map[Widget, Option[Widget]] =
    val outer  = groups(win).head
    val arrows = Seq("Initial\nwidth", "Resized\nwidth").map(Find.labelled[Frame](_))
    Map[Widget, Option[Widget]](win -> Some(outer), outer -> Some(group(resized)))
      ++ arrows.map(a => parentGroup(a) -> Some(a)) ++ inner
