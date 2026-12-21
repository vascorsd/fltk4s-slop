package fltk.effect

import cats.effect.{IO, Outcome, Ref, Resource}
import cats.syntax.all.*
import fs2.concurrent.{Signal, SignallingRef}

/** The children a group keeps by key, made by [[keyedChildren]]. */
final class KeyedChildren[K] private[effect] (shown: SignallingRef[IO, List[K]], outcome: IO[Outcome[IO, Throwable, Unit]]):
  /** The keys whose children the group has now, in order: the last list
    * applied. Wait for a change with `applied.waitUntil(_ == keys)`.
    */
  def applied: Signal[IO, List[K]] = shown

  /** Fails with the error if updating the children fails (a key list with a
    * duplicate, a child whose resource fails); never completes otherwise.
    */
  def failed: IO[Nothing] = outcome.flatMap {
    case Outcome.Errored(e) => IO.raiseError(e)
    case _                  => IO.never
  }

extension [G <: fltk.GroupExt](g: Widget[G])
  /** Keeps one child of this group per key, in the order of `keys`, as the
    * keys change: a new key's child is acquired with `item(key)` (typically
    * `g.child(...)`), a gone key's child is released (deleted), and a key
    * that stays keeps its widget, moved into place if the order changed. So
    * a kept child keeps its focus, selection, scroll position and undo,
    * which rebuilding the children would lose. A `Flex` is laid out once
    * per change.
    *
    * The group should hold only these children: they are placed at indices
    * 0, 1, 2... Keys must be distinct. Releasing the resource releases every
    * child.
    */
  def keyedChildren[K](keys: Signal[IO, List[K]])(
      item: K => Resource[IO, Widget[? <: fltk.Widget]]
  ): Resource[IO, KeyedChildren[K]] =
    type Child = (Widget[? <: fltk.Widget], IO[Unit])
    for
      shown <- Resource.eval(SignallingRef[IO].of(List.empty[K]))
      kids  <- Resource.make(Ref[IO].of(Map.empty[K, Child]))(
                 _.get.flatMap(_.values.toList.traverse_((_, release) => release)))
      // One change at a time, uncancelable, so a child acquired is always
      // recorded, and so released.
      apply  = (ks: List[K]) => IO.uncancelable { _ =>
                 for
                   _     <- IO.raiseUnless(ks.distinct.size == ks.size)(
                              IllegalArgumentException(s"keyedChildren: duplicate keys in $ks"))
                   now   <- kids.get
                   gone   = now.keySet -- ks
                   _     <- gone.toList.traverse_(k => now(k)._2)
                   _     <- kids.set(now -- gone)
                   added <- ks.filterNot(now.contains).traverse(k => item(k).allocated.flatMap(c => kids.update(_ + (k -> c))))
                   all   <- kids.get
                   _     <- g.exec { group =>
                              // Moves each child to its index; FLTK's insert moves a child
                              // already in the group (Fl_Group::insert).
                              for (k, i) <- ks.zipWithIndex do group.insert(all(k)._1.core, i)
                              group match
                                case f: fltk.Flex => f.layout()
                                case other        => other.redraw()
                            }
                   _     <- shown.set(ks)
                 yield ()
               }
      fiber <- keys.discrete.changes(using cats.Eq.fromUniversalEquals).evalMap(apply).compile.drain.background
    yield KeyedChildren(shown, fiber)
