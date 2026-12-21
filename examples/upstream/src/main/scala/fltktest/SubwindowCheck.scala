package fltktest

import fltk.*
import harness.Find

/** Checks [[Subwindow]] from outside: the inner window sits in the outer
  * one with its own widgets (their coordinates relative to it); the menus
  * hold their items, the popup's second list replacing the item with the
  * same label ("is", Fl_Menu_add.cxx:186-200); the boxes turn red on Enter
  * and back on Leave; the windows take the focus event; resizing the outer
  * window resizes the inner one and scales what is inside it.
  */
object SubwindowCheck extends harness.Example:
  def source = harness.Source.fltk("test/subwindow.cxx")
  def run(): Unit = _root_.fltktest.Subwindow.main(Array.empty)

  override def selfTest(): Unit =
    val outer = _root_.fltktest.Subwindow.window.win
    val inner = _root_.fltktest.Subwindow.subwindow.win
    assert(outer.shown && inner.shown && outer.label == "outer" && outer.box == BoxType.UpBox)
    assert(inner.parent.contains(outer) && inner.label == "inner" && inner.box == BoxType.DownBox)
    assert((inner.x, inner.y, inner.w, inner.h) == (100, 100, 200, 200))
    def labels(g: GroupExt) = g.children.map(_.label).toList
    assert(labels(inner) == List("&inner", "enterexit", "menu&2", "input1:", "input2:"), labels(inner).toString)
    assert(labels(outer).take(5) == List("&outer", "enterexit", "input1:", "input2:", "menu&1") &&
      outer.childCount == 8, labels(outer).toString)

    // the menus
    val menus = Find.all[MenuButton].distinct // the subwindow is listed as a window and as a child
    def items(m: MenuButton) = m.items.flatMap(_.label).toList
    val List(menu1, menu2, popup) = menus.sortBy(_.label match { case "menu&1" => 0; case "menu&2" => 1; case _ => 2 }): @unchecked
    assert(items(menu1) == List("this", "is", "only", "a test") && items(menu2) == items(menu1), items(menu1).toString)
    assert(popup.popupType == MenuButtonType.Popup3)
    assert(items(popup) == List("This", "is", "a popup", "menu", "this", "only", "a test"), items(popup).toString)

    // the enter/exit boxes, in both windows
    val boxes = Find.all[Frame].distinct.filter(_.label == "enterexit")
    assert(boxes.size == 2 && boxes.forall(_.box == BoxType.BorderBox))
    for b <- boxes do
      assert(b.handleEvent(Event.Enter) && b.color == Color.Red, s"after Enter: ${b.color.code}")
      assert(b.handleEvent(Event.Leave) && b.color == Color.Background, s"after Leave: ${b.color.code}")
    assert(inner.handleEvent(Event.Focus) && outer.handleEvent(Event.Focus))

    // resizing: the inner window takes the extra space; what is right of it
    // moves, what is inside it scales
    val outerToggle = Find.labelled[ToggleButton]("&outer")
    val innerToggle = Find.labelled[ToggleButton]("&inner")
    def check(w: Int, h: Int): Unit =
      outer.resize(outer.x, outer.y, w, h)
      assert((inner.x, inner.y, inner.w, inner.h) == (100, 100, w - 200, h - 200), s"inner ${inner.w}x${inner.h}")
      assert(outerToggle.x == 310 + w - 400 && outerToggle.w == 80, s"outer toggle at ${outerToggle.x}")
      val k = (w - 200) / 200.0
      assert(innerToggle.x == (110 * k).round && innerToggle.w == (80 * k).round, s"inner toggle ${innerToggle.x} ${innerToggle.w}")
    check(600, 600)
    check(400, 400)
