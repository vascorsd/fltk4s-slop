package harness

import scala.reflect.ClassTag

import fltk.*

/** Finds the widgets of a running program from outside, so the programs in
  * examples/learn need no test hooks: their checks look widgets up by type
  * and label, in the order FLTK holds them (windows, then children depth
  * first, i.e. creation order within a group).
  */
object Find:
  def widgets: List[Widget] = App.windows.flatMap(tree)

  private def tree(w: Widget): List[Widget] = w :: (w match
    case g: GroupExt => (0 until g.childCount).toList.flatMap(i => g.child(i).toList.flatMap(tree))
    case _           => Nil)

  /** Every widget of type `W`, in order. */
  def all[W <: Widget](using ct: ClassTag[W]): List[W] = widgets.collect { case w: W => w }

  /** The widget of type `W` with this label; throws if there's none. */
  def labelled[W <: Widget](label: String)(using ct: ClassTag[W]): W =
    all[W].find(_.label == label).getOrElse(
      throw AssertionError(s"no ${ct.runtimeClass.getSimpleName} labelled '$label' in ${widgets.map(_.label).filter(_.nonEmpty)}"))

  /** The only window shown. */
  def window: WindowExt = App.windows match
    case List(w) => w
    case ws      => throw AssertionError(s"${ws.size} windows shown")
