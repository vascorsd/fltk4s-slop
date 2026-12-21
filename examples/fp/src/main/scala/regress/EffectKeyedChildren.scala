// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.IO
import fs2.concurrent.SignallingRef
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.*
import harness.Check

/** `keyedChildren`: a Flex column with one button per key. Reordering keeps
  * each key's core widget and the focus, and lays the column out in the new
  * order; a removed key's button is deleted; a new key gets a new one;
  * duplicate keys fail; releasing deletes them all.
  */
object EffectKeyedChildren extends EffectRegression:
  def name = "regress/effect_keyed_children"

  def selfTest(gui: Gui, ui: Basic): IO[Unit] =
    val column = ui.group.child(fltk.Flex(0, 0, 60, 100).column())
    def button(column: Widget[fltk.Flex])(k: String) = column.child { val b = fltk.Button(); b.label = k; b }
    column.use { column =>
      SignallingRef[IO].of(List("a", "b", "c")).flatMap { keys =>
        // The column's children: label, y, and the core widget itself.
        def children = column.exec(_.children.toList.map(w => (w.label, w.y, w)))
        def show(ks: List[String]) = keys.set(ks)
        column.keyedChildren(keys)(button(column)).use { kids =>
          def applied(ks: List[String]) = kids.applied.waitUntil(_ == ks).timeout(3.seconds)
          for
            _   <- applied(List("a", "b", "c"))
            c1  <- children
            _   <- Check(c1.map(_._1) == List("a", "b", "c"), s"children ${c1.map(_._1)}")
            a    = c1.head._3
            b    = c1(1)._3
            _   <- gui.exec(a.takeFocus())
            // Reordered: the same widgets, in the new order, laid out again.
            _   <- show(List("c", "a", "b")) >> applied(List("c", "a", "b"))
            c2  <- children
            f   <- gui.exec(App.focus.contains(a))
            _   <- Check(c2.map(_._1) == List("c", "a", "b") && (c2(1)._3 eq a) && (c2(2)._3 eq b), s"reorder: $c2")
            _   <- Check(c2.map(_._2) == c2.map(_._2).sorted && c2.map(_._2).distinct.size == 3, s"layout: ${c2.map(_._2)}")
            _   <- Check(f, "the focus left the reordered button")
            // Removed and added.
            _   <- show(List("c", "a", "d")) >> applied(List("c", "a", "d"))
            c3  <- children
            bd  <- gui.exec(b.isDeleted)
            _   <- Check(c3.map(_._1) == List("c", "a", "d") && bd && (c3(1)._3 eq a), s"remove and add: $c3, b deleted $bd")
            // Duplicates fail.
            _   <- show(List("a", "a"))
            dup <- kids.failed.attempt.timeout(3.seconds)
            _   <- Check(dup.left.exists(_.isInstanceOf[IllegalArgumentException]), s"duplicate keys: $dup")
          yield c3.map(_._3)
        }.flatMap { last =>
          // Released: every child deleted.
          gui.exec(last.forall(_.isDeleted)).flatMap(gone => Check(gone, "release left children"))
        }
      }
    }
