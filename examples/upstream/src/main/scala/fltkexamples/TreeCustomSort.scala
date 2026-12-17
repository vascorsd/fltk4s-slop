// Ported from FLTK `examples/tree-custom-sort.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-custom-sort.cxx
//   Copyright 2013 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/tree-custom-sort.cxx: a tree of 200 random numbers that the
  * "Fwd" and "Rev" buttons sort numerically, by swapping the root's children
  * in place (a bubble sort over `swap_children`).
  *
  * `srand(time)`/`rand()` become a `scala.util.Random` seeded with the time;
  * FLTK's `swap_children(int, int)` is the item version here (cfltk has that
  * one), given the same two children.
  */
object TreeCustomSort extends harness.Example:
  def source = harness.Source.fltk("examples/tree-custom-sort.cxx")

  private var gTree: Tree = null
  private var fwd: Button = null
  private var rev: Button = null

  // Resort the tree
  private def mySortCallback(dir: Int): Unit = // forward or reverse
    val i = gTree.root.get
    // Bubble sort
    for ax <- 0 until i.childCount do
      for bx <- ax + 1 until i.childCount do
        val a = i.child(ax).get.label.toLong
        val b = i.child(bx).get.label.toLong
        dir match
          case 1  => if a > b then i.swapChildren(i.child(ax).get, i.child(bx).get) // fwd
          case -1 => if a < b then i.swapChildren(i.child(ax).get, i.child(bx).get) // rev
          case _  => ()
    gTree.redraw()

  def run(): Unit =
    // Randomize the random number generator
    val rand = scala.util.Random(System.currentTimeMillis())

    // Create window with tree
    App.setScheme(Scheme.Gtk)
    val win = DoubleWindow(250, 600, "Numeric Sort Tree")
    win.begin()
    gTree = Tree(10, 10, win.w - 20, win.h - 60)
    gTree.showRoot = false

    // Add 200 random numbers to the tree
    for _ <- 0 until 200 do
      gTree.add((rand.nextDouble() * 1000000).toLong.toString)

    // Add some sort buttons
    fwd = Button(10, win.h - 40, 80, 20, "Fwd"); fwd.setCallback(_ => mySortCallback(1))
    rev = Button(20 + 80, win.h - 40, 80, 20, "Rev"); rev.setCallback(_ => mySortCallback(-1))
    win.end()
    win.resizable(win)
    win.show()
    App.run()

  override def selfTest(): Unit =
    def numbers = gTree.root.get.children.map(_.label.toLong)
    val before = numbers
    // add() doesn't duplicate an existing label, so a repeated number makes it fewer than 200
    assert(before.size > 190 && before.forall(n => n >= 0 && n <= 1000000), s"${before.size} items")
    fwd.doCallback()
    assert(numbers == before.sorted, s"Fwd: ${numbers.take(5)}...")
    rev.doCallback()
    assert(numbers == before.sorted.reverse, s"Rev: ${numbers.take(5)}...")
    // the item objects move (labels are unique): the last one goes to the top
    val root = gTree.root.get
    val last = root.child(root.childCount - 1).get
    fwd.doCallback()
    assert(root.child(0).get.label == last.label, "Fwd didn't move the smallest item to the top")
