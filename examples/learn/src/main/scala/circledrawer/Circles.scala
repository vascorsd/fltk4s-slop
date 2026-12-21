// The 7GUIs Circle Drawer, for the scala-native-fltk tutorial (docs/manual/tutorial-7guis.md).
// Written from the task's description (https://eugenkiss.github.io/7guis/tasks/). CC0-1.0: copy freely.

package circledrawer

/** A circle: its centre and diameter, in pixels from the canvas's corner. */
final case class Circle(x: Int, y: Int, diameter: Int):
  def distance(px: Int, py: Int): Double = math.hypot(px - x, py - y)
  def contains(px: Int, py: Int): Boolean = distance(px, py) <= diameter / 2.0

/** The circles and the history behind Undo and Redo, as plain data. Each
  * history entry is the whole list as it was: simple, and cheap enough for a
  * few hundred circles. No widgets here, so it can be tried on its own.
  */
final case class Circles(
    all: Vector[Circle] = Vector.empty,
    undos: List[Vector[Circle]] = Nil,
    redos: List[Vector[Circle]] = Nil,
):
  /** The circle under (x, y) whose centre is nearest, if any. */
  def at(x: Int, y: Int): Option[Int] =
    all.indices.filter(all(_).contains(x, y)).minByOption(all(_).distance(x, y))

  /** A new circle; one step of history. A change forgets what Redo would redo. */
  def add(c: Circle): Circles = Circles(all :+ c, all :: undos, Nil)

  /** Circle `i` with another diameter, and no history: a slider calls this on
    * every move, and only the last diameter counts (see [[commit]]).
    */
  def resize(i: Int, diameter: Int): Circles = copy(all = all.updated(i, all(i).copy(diameter = diameter)))

  /** Makes everything since `before` one step of history, if anything changed. */
  def commit(before: Vector[Circle]): Circles =
    if before == all then this else Circles(all, before :: undos, Nil)

  def canUndo: Boolean = undos.nonEmpty
  def canRedo: Boolean = redos.nonEmpty

  def undo: Circles = undos match
    case last :: older => Circles(last, older, all :: redos)
    case Nil           => this

  def redo: Circles = redos match
    case next :: later => Circles(next, all :: undos, later)
    case Nil           => this
