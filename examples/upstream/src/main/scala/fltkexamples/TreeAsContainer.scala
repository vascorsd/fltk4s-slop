// Ported from FLTK `examples/tree-as-container.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-as-container.cxx
//   Copyright 2010,2012 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import fltk.*

/** FLTK examples/tree-as-container.cxx: a Tree used as a container of FLTK
  * widgets: 20000 items, each showing a row of five colored Inputs (100,000
  * inputs in all), under a few plain text items.
  *
  * The C++ MyData subclasses Fl_Group; here it is a wrapper around one.
  */
object TreeAsContainer extends harness.Example:
  def source = harness.Source.fltk("examples/tree-as-container.cxx")

  private val MaxRows     = 20000
  private val MaxFields   = 5
  private val FieldWidth  = 70
  private val FieldHeight = 30

  final class MyData(x: Int, y: Int, w: Int, h: Int) extends WidgetWrapper[Group]:
    val widget = Group(x, y, w, h)
    private val colors = Array(0xffffdd00, 0xffdddd00, 0xddffff00, 0xddffdd00, 0xddddff00)
    val fields: IndexedSeq[Input] = (0 until MaxFields).map { t =>
      val f = Input(x + t * FieldWidth, y, FieldWidth, h)
      f.color = Color(colors(t))
      f
    }
    widget.end()

    def setData(col: Int, v: String): Unit =
      if col >= 0 && col < MaxFields then fields(col).value = v

  private var tree: Tree = null
  private var rows       = Vector.empty[MyData] // the wrappers, for selfTest

  def run(): Unit =
    val win = DoubleWindow(450, 400, "Tree As FLTK Widget Container")
    win.begin()
    // Create the tree
    tree = Tree(10, 10, win.w - 20, win.h - 20)
    tree.showRoot = false // don't show root of tree
    // Add some regular text nodes
    tree.add("Foo/Bar/001")
    tree.add("Foo/Bar/002")
    tree.add("Foo/Bla/Aaa")
    tree.add("Foo/Bla/Bbb")
    // Add items to the 'Data' node
    val b = Vector.newBuilder[MyData]
    for t <- 0 until MaxRows do
      // Add item to tree
      val item = tree.add(s"FLTK Widgets/$t").get
      // Reconfigure item to be an FLTK widget (MyData)
      tree.begin()
      val data = MyData(0, 0, FieldWidth * MaxFields, FieldHeight)
      item.widget = Some(data.widget)
      // Initialize widget data
      for c <- 0 until MaxFields do data.setData(c, s"$t-$c")
      tree.end()
      b += data
    rows = b.result()
    win.end()
    win.resizable(win)
    win.show()
    App.run()

  override def selfTest(): Unit =
    val root = tree.root.get
    assert(root.children.map(_.label) == Seq("Foo", "FLTK Widgets"), s"top items ${root.children.map(_.label)}")
    val widgets = root.child(1).get
    assert(widgets.childCount == MaxRows, s"${widgets.childCount} widget items")
    for t <- Seq(0, 1234, MaxRows - 1) do
      val item = widgets.child(t).get
      assert(item.label == t.toString, s"item $t is '${item.label}'")
      val g = item.widget.getOrElse(throw AssertionError(s"item $t has no widget"))
      assert(g.raw == rows(t).widget.raw, s"item $t shows another widget")
      val f = rows(t).fields
      assert(f.map(_.value) == (0 until MaxFields).map(c => s"$t-$c"), s"row $t: ${f.map(_.value)}")
      assert(f(2).color == Color(0xddffff00) && f(2).w == FieldWidth, s"row $t field 2")
    // the widgets are editable inputs
    rows(5).setData(3, "edited")
    assert(rows(5).fields(3).value == "edited")
    rows(5).setData(9, "ignored") // out of range: nothing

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
    val w0 = rows(0).widget
    assert(w0.x > tree.x && w0.y > tree.y && w0.y < tree.y + tree.h, s"first row's widget at ${w0.x},${w0.y}")
    val wl = rows(MaxRows - 1).widget
    assert(wl.y > tree.y + tree.h, s"last row's widget at ${wl.x},${wl.y}: should be below the visible area")
