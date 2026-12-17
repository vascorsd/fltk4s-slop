// Ported from FLTK `examples/tree-custom-sort.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-custom-sort.cxx
//   Copyright 2013 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/TreeCustomSort.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.{Check, Loop}

/** FLTK examples/tree-custom-sort.cxx: a tree of 200 random numbers that the
  * "Fwd" and "Rev" buttons sort numerically, by swapping the root's children
  * in place (FLTK's `swap_children`).
  *
  * The sort is a pure function: from the numbers in the tree's order to the
  * swaps that sort them (the original's bubble sort); a [[Loop]] step reads
  * the numbers, then applies the swaps. The random numbers are generated in
  * `IO` (`std.Random`, seeded with the time like the original's `srand`).
  */
object TreeCustomSort extends harness.FpExample:
  def name    = "fltkexamples/tree_custom_sort"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/TreeCustomSort.scala")

  /** The swaps (of positions) a bubble sort makes on `xs`, forward (dir 1) or
    * reverse (dir -1), as the original does them.
    */
  def bubbleSwaps(xs: Vector[Long], dir: Int): Vector[(Int, Int)] =
    val a     = xs.toArray
    val swaps = Vector.newBuilder[(Int, Int)]
    for ax <- a.indices; bx <- ax + 1 until a.length do
      if (dir == 1 && a(ax) > a(bx)) || (dir == -1 && a(ax) < a(bx)) then
        val t = a(ax); a(ax) = a(bx); a(bx) = t
        swaps += ((ax, bx))
    swaps.result()

  final case class Ui(win: Widget[fltk.DoubleWindow], tree: Widget[fltk.Tree], fwd: Button, rev: Button, loop: Loop[Unit])

  def ui(gui: Gui): Resource[IO, Ui] =
    def sort(tree: Widget[fltk.Tree])(u: Unit, dir: Int): IO[Unit] =
      tree.exec { t =>
        val i = t.root.get
        bubbleSwaps(i.children.map(_.label.toLong).toVector, dir).foreach((a, b) => i.swapChildren(i.child(a).get, i.child(b).get))
        t.redraw()
      }
    for
      // Randomize the random number generator
      rand    <- Resource.eval(IO.realTime.flatMap(t => cats.effect.std.Random.scalaUtilRandomSeedLong[IO](t.toMillis)))
      numbers <- Resource.eval(rand.nextDouble.map(d => (d * 1000000).toLong.toString).replicateA(200))
      _       <- Resource.eval(gui.setScheme(Scheme.Gtk))
      // Create window with tree
      win     <- gui.window(fltk.DoubleWindow(250, 600, "Numeric Sort Tree"))
      tree    <- win.child {
                   val t = fltk.Tree(10, 10, 250 - 20, 600 - 60)
                   t.showRoot = false
                   numbers.foreach(t.add) // Add 200 random numbers to the tree
                   t
                 }
      // Add some sort buttons
      fwd     <- win.button(10, 600 - 40, 80, 20, "Fwd")
      rev     <- win.button(20 + 80, 600 - 40, 80, 20, "Rev")
      _       <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show)
      fwds    <- fwd.subscribeCallbacks(_ => 1)
      revs    <- rev.subscribeCallbacks(_ => -1)
      loop    <- Loop((), fwds.merge(revs))(sort(tree))
    yield Ui(win, tree, fwd, rev, loop)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.loop.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def numbers = tree.exec(_.root.get.children.map(_.label.toLong))
    for
      before <- numbers
      // add() doesn't duplicate an existing label, so a repeated number makes it fewer than 200
      _      <- Check(before.size > 190 && before.forall(n => n >= 0 && n <= 1000000), s"${before.size} items")
      _      <- loop.after(fwd.click)
      n      <- numbers
      _      <- Check(n == before.sorted, s"Fwd: ${n.take(5)}...")
      _      <- loop.after(rev.click)
      n      <- numbers
      _      <- Check(n == before.sorted.reverse, s"Rev: ${n.take(5)}...")
      // the item objects move (labels are unique): the last one goes to the top
      last   <- tree.exec { t => val root = t.root.get; root.child(root.childCount - 1).get.label }
      _      <- loop.after(fwd.click)
      first  <- tree.exec(_.root.get.child(0).get.label)
      _      <- Check(first == last, "Fwd didn't move the smallest item to the top")
    yield ()
