package cfltk

import scala.scalanative.unsafe.*

import fltk.sys.*

/** Finds the widgets of a running cfltk port from outside with the raw C API,
  * for the checks of these ports. Not harness.Find: it goes through
  * fltk-core, whose `App.init` takes FLTK's lock on the GUI thread, and these
  * programs take it themselves; held twice, it isn't released by `Fl::wait`
  * (which releases it once), and worker threads never get in
  * (docs/FINDINGS.md 1.2). Widgets are listed as Find lists them: windows,
  * then their children depth first.
  */
private[cfltk] object RawFind:
  def widgets: List[Ptr[Fl_Widget]] =
    Iterator.iterate(fl.Fl_first_window())(fl.Fl_next_window).takeWhile(_ != null).toList
      .flatMap(w => tree(w.asInstanceOf[Ptr[Fl_Widget]]))

  private def tree(w: Ptr[Fl_Widget]): List[Ptr[Fl_Widget]] =
    val g = widget.Fl_Widget_as_group(w).asInstanceOf[Ptr[Fl_Group]]
    w :: (if g == null then Nil else (0 until group.Fl_Group_children(g)).toList.flatMap(i => tree(group.Fl_Group_child(g, i))))

  def label(w: Ptr[Fl_Widget]): String =
    val l = widget.Fl_Widget_label(w)
    if l == null then "" else fromCString(l)

  /** The widget labelled `l`; throws if there's none. */
  def labelled(l: String): Ptr[Fl_Widget] =
    widgets.find(label(_) == l).getOrElse(throw AssertionError(s"no widget labelled '$l' in ${widgets.map(label).filter(_.nonEmpty)}"))

  /** The only window shown. */
  def window: Ptr[Fl_Window] =
    val w = fl.Fl_first_window()
    assert(w != null && fl.Fl_next_window(w) == null, "not exactly one window shown")
    w.asInstanceOf[Ptr[Fl_Window]]
