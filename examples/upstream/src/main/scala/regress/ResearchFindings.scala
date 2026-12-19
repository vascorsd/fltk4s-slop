package regress

import fltk.*

/** Bugs reported by the research of 2026-12-18 (docs/research/), each checked:
  *
  *  1. `Group.clear()` inside a child's callback deleted the child at once,
  *     while FLTK and cfltk were still inside its `handle` (cfltk's
  *     `Widget_Derived::handle` reads `inner_handler` from `this` after
  *     `T::handle` returns: use after free). It now defers like `delete()`:
  *     the handles die at once, the C++ objects at the next loop.
  *  2. `Tabs.value = tab` threw when `tab` was already selected: FLTK returns
  *     0 for "no change", which was read as "not a child".
  *  3. `Window.setCursorImage` passed any image to cfltk, which casts it to
  *     `Fl_RGB_Image*` (cfl_window.cpp:212-216). It now converts first.
  */
object ResearchFindings extends harness.Example:
  def source = harness.Source.regression(
    "Group.clear() in a child's callback is deferred; Tabs.value of the selected tab doesn't throw",
    harness.Ref("cfltk Widget_Derived::handle", "https://github.com/MoAlyousef/cfltk/blob/f14494e87eb772bdb9eb6cc1881e949218f41f6e/include/cfltk/cfl_widget.hpp"),
    harness.Ref("Fl_Tabs::value(Fl_Widget*) returns 0 when unchanged", harness.Project.Fltk.url("src/Fl_Tabs.cxx")),
    harness.Ref("docs/research/moalyousef-ecosystem.md", "docs/research/moalyousef-ecosystem.md"),
  )

  private var win: Window = null
  private var group: Group = null
  private var buttons: List[Button] = Nil
  private var liveBefore, liveInCallback = -1

  def run(): Unit =
    win = Window(300, 200, "research findings")
    group = Group(0, 0, 300, 100)
    buttons = List.tabulate(3)(i => Button(10 + 90 * i, 10, 80, 30, s"b$i"))
    group.end()
    buttons.head.setCallback { _ =>
      liveBefore = Widget.liveCount
      group.clear()
      liveInCallback = Widget.liveCount
    }
    val tabs = Tabs(0, 100, 300, 100)
    val t1 = Group(0, 125, 300, 75, "one"); t1.end()
    val t2 = Group(0, 125, 300, 75, "two"); t2.end()
    tabs.end()
    win.end()
    win.show()
    tabs.value = t2
    tabs.value = t2 // already selected: must not throw
    assert(tabs.value.contains(t2), "tabs value")
    val stranger = Group.unparented(Button(0, 0, 10, 10))
    try { tabs.value = stranger; throw AssertionError("a non-child was accepted") }
    catch case _: IllegalArgumentException => ()
    stranger.delete()
    App.run()

  override def selfTest(): Unit =
    // A non-RGB cursor image is converted first: cfltk casts it to
    // Fl_RGB_Image* and FLTK would read a pixmap's fields as RGB data.
    scala.util.Using.resource(XpmImage.load(harness.Assets("compressed.xpm"))) { pxm =>
      assert(!pxm.isInstanceOf[RgbImage], "the test needs a non-RGB image")
      win.setCursorImage(pxm, pxm.w / 2, pxm.h / 2)
    }
    win.setCursor(fltk.Cursor.Default)
    buttons.head.doCallback()
    assert(buttons.forall(_.isDeleted), "handles not dead after clear()")
    assert(group.childCount == 0, s"${group.childCount} children left")
    assert(liveInCallback == liveBefore, s"C++ objects deleted inside the callback ($liveBefore -> $liveInCallback)")
    App.addTimeout(0.05)(_ => assert(Widget.liveCount == liveBefore - 3, s"not deleted later: ${Widget.liveCount}"))

  override def finalCheck(): Unit =
    assert(Widget.liveCount <= liveBefore - 3, s"deferred deletion never ran: ${Widget.liveCount} vs $liveBefore")
