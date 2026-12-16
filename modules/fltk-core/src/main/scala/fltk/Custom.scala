package fltk

/** Custom widgets, the Rust way (`widget_extends!`): FLTK classes can't be
  * subclassed from Scala, so a custom widget is a plain class that *wraps*
  * a widget (a [[CustomWidget]] for a blank one, a [[Group]] for a composite
  * one, or any widget) and gives it behaviour with the `draw`, `handle`,
  * `resizeCallback` and `setCallback` hooks:
  * {{{
  * final class Dial(x: Int, y: Int, w: Int, h: Int, label: String) extends WidgetWrapper[Group]:
  *   val widget = Group(x, y, w, h, label)
  *   private val value = Frame(x, y + 80, w, 40, "0")
  *   widget.end()
  *   widget.draw { g => Draw.pie(g.x, g.y, g.w, g.h, 0, 180); g.drawChildren() }
  *   export widget.{label as _, *} // the wrapped widget's API, as members
  *   def setValue(v: Int): Unit = { value.label = v.toString; widget.redraw() }
  * }}}
  * Where a widget is expected (`group.add(dial)`) the wrapper converts to the
  * wrapped widget. The C++ widget is owned by its parent group as usual; the
  * wrapper is just a Scala object holding state, reachable from the hooks.
  */
trait WidgetWrapper[+W <: Widget]:
  /** The wrapped widget. */
  def widget: W

object WidgetWrapper:
  /** A wrapper can be passed where its widget is expected. */
  given toWidget[W <: Widget]: Conversion[WidgetWrapper[W], W] = _.widget
