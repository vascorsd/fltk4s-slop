package fltktest

import fltk.*
import harness.Find

/** Checks [[Inactive]] from outside: "inactive" deactivates the group (its
  * children report inactive, the buttons outside it don't), "active"
  * activates it again. The menu has five items with the same label. The
  * window is left inactive, for the screenshot.
  */
object InactiveCheck extends harness.Example:
  def source = harness.Source.fltk("test/inactive.fl")
  def run(): Unit = _root_.fltktest.Inactive.main(Array.empty)

  override def selfTest(): Unit =
    val group  = Find.labelled[Group]("activate()/deactivate() called on this Fl_Group")
    val slider = Find.labelled[Slider]("Fl_Slider")
    val menu   = Find.labelled[MenuButton]("menu")
    // size() counts the terminating entry too.
    assert(menu.size == 6 && (0 until 5).forall(i => menu.at(i).flatMap(_.label).contains("item")), s"menu: ${menu.size} entries")
    assert(Find.all[Input].head.value == "Fl_Input" && slider.value == 0.5, "initial values")
    assert(group.active && slider.activeR, "starts active")
    Find.press(Find.labelled[Button]("inactive"))
    assert(!group.active && !slider.activeR && slider.active, "deactivated: the group is inactive, its children through it")
    assert(Find.labelled[Button]("active").activeR && !Find.labelled[Button]("active").value, "the buttons outside")
    Find.press(Find.labelled[Button]("active"))
    assert(group.active && slider.activeR, "activated again")
    Find.press(Find.labelled[Button]("inactive"))
