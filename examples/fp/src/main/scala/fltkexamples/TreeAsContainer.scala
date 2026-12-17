// Ported from FLTK `examples/tree-as-container.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-as-container.cxx
//   Copyright 2010,2012 Greg Ercolano. Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkexamples/TreeAsContainer.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkexamples

import cats.effect.{IO, Resource}

import fltk.effect.*
import fltk.ImageSurface

/** FLTK examples/tree-as-container.cxx: a Tree used as a container of FLTK
  * widgets: 20000 items, each showing a row of five colored Inputs (100,000
  * inputs in all), under a few plain text items. A static UI: the rows are
  * built in one GUI-thread step (100,000 separate resources would only be
  * slower) and deleted with the tree.
  */
object TreeAsContainer extends harness.FpExample:
  def name    = "fltkexamples/tree_as_container"
  def mirrors = Some("examples/upstream/src/main/scala/fltkexamples/TreeAsContainer.scala")

  private val MaxRows     = 20000
  private val MaxFields   = 5
  private val FieldWidth  = 70
  private val FieldHeight = 30

  /** A row: a group of five inputs (the C++ MyData). */
  final case class MyData(widget: fltk.Group, fields: IndexedSeq[fltk.Input]):
    def setData(col: Int, v: String): Unit =
      if col >= 0 && col < MaxFields then fields(col).value = v

  private val colors = Array(0xffffdd00, 0xffdddd00, 0xddffff00, 0xddffdd00, 0xddddff00)

  private def myData(x: Int, y: Int, w: Int, h: Int): MyData =
    val g = fltk.Group(x, y, w, h)
    val fields = (0 until MaxFields).map { t =>
      val f = fltk.Input(x + t * FieldWidth, y, FieldWidth, h)
      f.color = Color(colors(t))
      f
    }
    g.end()
    MyData(g, fields)

  final case class Ui(win: Widget[fltk.DoubleWindow], tree: Widget[fltk.Tree], rows: Vector[MyData])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win  <- gui.window(fltk.DoubleWindow(450, 400, "Tree As FLTK Widget Container"))
      // Create the tree
      tree <- win.child {
                val t = fltk.Tree(10, 10, 450 - 20, 400 - 20)
                t.showRoot = false // don't show root of tree
                // Add some regular text nodes
                t.add("Foo/Bar/001")
                t.add("Foo/Bar/002")
                t.add("Foo/Bla/Aaa")
                t.add("Foo/Bla/Bbb")
                t
              }
      // Add items to the 'Data' node
      rows <- Resource.eval(tree.exec { tree =>
                (0 until MaxRows).toVector.map { t =>
                  // Add item to tree
                  val item = tree.add(s"FLTK Widgets/$t").get
                  // Reconfigure item to be an FLTK widget (MyData)
                  tree.begin()
                  val data = try myData(0, 0, FieldWidth * MaxFields, FieldHeight) finally tree.end()
                  item.widget = Some(data.widget)
                  // Initialize widget data
                  for c <- 0 until MaxFields do data.setData(c, s"$t-$c")
                  data
                }
              })
      _    <- Resource.eval(win.exec(w => w.resizable(w)) >> win.show)
    yield Ui(win, tree, rows)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _ <- tree.exec { tree =>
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
           }
      // The tree places each item's widget next to its label when it draws
      // (they are all created at 0,0): draw the window offscreen once (the
      // core version checks this in finalCheck).
      _ <- tree.exec { tree =>
             tree.topWindow.foreach { win =>
               val s = ImageSurface(win.w, win.h)
               try s.drawing(s.draw(win)) finally s.close()
             }
             val w0 = rows(0).widget
             assert(w0.x > tree.x && w0.y > tree.y && w0.y < tree.y + tree.h, s"first row's widget at ${w0.x},${w0.y}")
             val wl = rows(MaxRows - 1).widget
             assert(wl.y > tree.y + tree.h, s"last row's widget at ${wl.x},${wl.y}: should be below the visible area")
           }
    yield ()
