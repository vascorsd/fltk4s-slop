package fltkexamples

import fltk.*
import harness.Find

/** Checks [[TreeAsContainer]] from outside, through the tree's items: the
  * text items, then 20000 items each showing a group of five colored,
  * editable inputs with their row's data; by the end the tree has placed the
  * first row's widget in view and the last one's below it.
  */
object TreeAsContainerCheck extends harness.Example:
  def source = harness.Source.fltk("examples/tree-as-container.cxx")
  def run(): Unit = _root_.fltkexamples.TreeAsContainer.main(Array.empty)

  private val MaxRows = 20000

  private var tree: Tree           = null
  private var widgetItems: TreeItem = null

  /** The group an item shows. */
  private def group(item: TreeItem): Group = item.widget match
    case Some(g: Group) => g
    case other          => throw AssertionError(s"item '${item.label}' shows $other")

  /** The inputs of the group an item shows. */
  private def fields(item: TreeItem): IndexedSeq[Input] =
    val g = group(item)
    (0 until g.childCount).map(i => g.child(i) match
      case Some(f: Input) => f
      case other          => throw AssertionError(s"item '${item.label}' child $i is $other"))

  override def selfTest(): Unit =
    tree = Find.all[Tree].head
    val root = tree.root.get
    assert(root.children.map(_.label) == Seq("Foo", "FLTK Widgets"), s"top items ${root.children.map(_.label)}")
    widgetItems = root.child(1).get
    assert(widgetItems.childCount == MaxRows, s"${widgetItems.childCount} widget items")
    for t <- Seq(0, 1234, MaxRows - 1) do
      val item = widgetItems.child(t).get
      assert(item.label == t.toString, s"item $t is '${item.label}'")
      val f = fields(item)
      assert(f.map(_.value) == (0 until 5).map(c => s"$t-$c"), s"row $t: ${f.map(_.value)}")
      assert(f(2).color == Color(0xddffff00) && f(2).w == 70, s"row $t field 2")
    // the widgets are editable inputs
    val f5 = fields(widgetItems.child(5).get)
    assert(f5.forall(f => f.active && !f.readonly), "row 5 isn't editable")
    f5(3).value = "edited"
    assert(f5(3).value == "edited")

  // The tree places each item's widget next to its label when it draws
  // (they are all created at 0,0); by now it has been drawn.
  override def finalCheck(): Unit =
    // The tree places its item widgets when it draws. With 20000 rows the
    // first real draw may not have happened yet on a busy machine, so draw
    // the window offscreen once (Fl_Tree::draw does the placing) first.
    tree.topWindow.foreach { win =>
      val s = ImageSurface(win.w, win.h)
      try s.drawing(s.draw(win)) finally s.close()
    }
    val w0 = group(widgetItems.child(0).get)
    assert(w0.x > tree.x && w0.y > tree.y && w0.y < tree.y + tree.h, s"first row's widget at ${w0.x},${w0.y}")
    val wl = group(widgetItems.child(MaxRows - 1).get)
    assert(wl.y > tree.y + tree.h, s"last row's widget at ${wl.x},${wl.y}: should be below the visible area")
