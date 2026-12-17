package regress

import fltk.*

/** Removing several entries by index must go from the last to the first:
  * every removal renumbers what follows, so a forward loop skips entries and
  * then runs past the end. Checked on the three index-addressed containers of
  * this area: browser lines (1-based), tree item children and a table's child
  * widgets (0-based). The binding's range checks turn the forward loop's
  * out-of-range indexes into no-ops, never crashes.
  */
object RemoveBackwards extends harness.Example:
  def source = harness.Source.regression(
    "removing children backwards by index",
    harness.Ref("MoonFLTK PR #10: memory corruption removing children", "https://github.com/stetre/moonfltk/pull/10"),
    harness.Ref("MoonFLTK groupclear removes backwards", harness.Project.MoonFltk.url("src/group.cc#L28-L43")),
    harness.Ref("FLTK Fl_Group::remove(int) shifts the rest down", harness.Project.Fltk.url("src/Fl_Group.cxx#L585-L607")),
  )

  private var b: Browser     = null
  private var tree: Tree     = null
  private var table: Table   = null

  def run(): Unit =
    val win = Window(100, 100, 600, 300, "remove backwards")
    b = Browser(10, 10, 180, 280)
    tree = Tree(200, 10, 180, 280)
    table = Table(390, 10, 200, 280)
    table.rows = 4
    table.cols = 1
    for r <- 0 until 4 do
      table.findCell(TableContext.Cell, r, 0).foreach((x, y, w, h) => Button(x, y, w, h, s"b$r"))
    table.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    // Browser: drop the odd lines.
    (1 to 8).foreach(i => b.addWithData(s"L$i", i))
    for line <- b.size to 1 by -1 if b.data(line).exists(_.asInstanceOf[Int] % 2 == 1) do b.remove(line)
    assert((1 to b.size).flatMap(b.text) == Seq("L2", "L4", "L6", "L8"), (1 to b.size).flatMap(b.text).toString)
    assert(b.dataCount == 4)
    // The forward loop gets it wrong (but doesn't crash):
    b.clear(); (1 to 8).foreach(i => b.add(s"L$i"))
    for line <- 1 to 8 if line % 2 == 1 do b.remove(line)
    assert((1 to b.size).flatMap(b.text) != Seq("L2", "L4", "L6", "L8"))

    // Tree: remove the children whose label ends with an even digit.
    (0 until 6).foreach(i => tree.add(s"P/c$i"))
    val p = tree.findItem("P").get
    for i <- p.childCount - 1 to 0 by -1 do
      val c = p.child(i).get
      if c.label.last.asDigit % 2 == 0 then assert(tree.remove(c))
    assert(p.children.map(_.label) == Seq("c1", "c3", "c5"), p.children.map(_.label).toString)

    // Table children: remove all but the first.
    assert(table.childCount == 4, s"${table.childCount} table children")
    for i <- table.childCount - 1 to 1 by -1 do table.child(i).foreach(_.delete())
    assert(table.childCount == 1 && table.child(0).map(_.label).contains("b0"))
