// Ported from FLTK `examples/tree-as-container.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-as-container.cxx
//   Copyright 2010,2012 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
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
object TreeAsContainer:
  private val MaxRows     = 20000
  private val MaxFields   = 5
  private val FieldWidth  = 70
  private val FieldHeight = 30

  final class MyData(x: Int, y: Int, w: Int, h: Int) extends WidgetWrapper[Group]:
    val widget = Group(x, y, w, h)
    private val colors = Array(0xffffdd00, 0xffdddd00, 0xddffff00, 0xddffdd00, 0xddddff00)
    private val fields: IndexedSeq[Input] = (0 until MaxFields).map { t =>
      val f = Input(x + t * FieldWidth, y, FieldWidth, h)
      f.color = Color(colors(t))
      f
    }
    widget.end()

    def setData(col: Int, v: String): Unit =
      if col >= 0 && col < MaxFields then fields(col).value = v

  def main(args: Array[String]): Unit =
    val win = DoubleWindow(450, 400, "Tree As FLTK Widget Container")
    win.begin()
    // Create the tree
    val tree = Tree(10, 10, win.w - 20, win.h - 20)
    tree.showRoot = false // don't show root of tree
    // Add some regular text nodes
    tree.add("Foo/Bar/001")
    tree.add("Foo/Bar/002")
    tree.add("Foo/Bla/Aaa")
    tree.add("Foo/Bla/Bbb")
    // Add items to the 'Data' node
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
    win.end()
    win.resizable(win)
    win.show()
    App.run()
