package rs

import fltk.*
import harness.Find

/** Checks [[Tabs]] from outside: the auto layout puts both tab groups under
  * the tab bar, the gallery column holds its nine widgets, tabs switch, and
  * resizing the window lays the tabs out again.
  */
object TabsCheck extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/tabs.rs")
  def run(): Unit = _root_.rs.Tabs.main(Array.empty)

  override def selfTest(): Unit =
    val tab           = Find.all[fltk.Tabs].head
    val List(grp1, col, grp2) = Find.all[fltk.Flex]: @unchecked
    val menu          = Find.labelled[fltk.MenuButton]("Menu")
    assert(grp1.label == "Tab1\t\t" && grp2.label == "Tab2\t\t", s"tabs '${grp1.label}', '${grp2.label}'")
    assert(tab.value.contains(grp1), "first tab not selected")
    assert(grp1.y == 30 && grp1.h == 420 && grp2.h == 420, s"tab groups at y=${grp1.y} h=${grp1.h}/${grp2.h}")
    assert(col.w == 160 && col.childCount == 9, s"column w=${col.w} children=${col.childCount}")
    assert(menu.size == 5, "menu items (4 + terminator)")
    tab.value = grp2
    assert(tab.value.contains(grp2) && grp2.visible && !grp1.visible, "switching tabs")
    // Resizing the window re-runs the auto layout.
    val win = Find.window
    win.resize(win.x, win.y, 600, 500)
    assert(grp2.h == 470 && grp2.w == 600, s"after resize ${grp2.w}x${grp2.h}")
