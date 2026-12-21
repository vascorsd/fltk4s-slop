// Paint, step 7 of the scala-native-fltk tutorial (docs/manual/tutorial-paint.md). CC0-1.0: copy freely.

package paint.step7

/** A value with its past and its future, for Undo and Redo. Immutable
  * values make this cheap: keeping the old one is keeping a reference.
  */
final case class History[A](now: A, past: List[A] = Nil, future: List[A] = Nil):
  /** A new present. The future is forgotten: there is nothing left to redo. */
  def set(next: A): History[A] = if next == now then this else History(next, now :: past, Nil)
  def canUndo: Boolean = past.nonEmpty
  def canRedo: Boolean = future.nonEmpty
  def undo: History[A] = past match
    case before :: older => History(before, older, now :: future)
    case Nil             => this
  def redo: History[A] = future match
    case after :: later => History(after, now :: past, later)
    case Nil            => this
