package fltktest

import fltk.*
import harness.Find

/** Checks [[Navigation]] from outside: the inputs don't overlap, are in
  * reading order and keep the original's size rules, and the light button
  * toggles `Fl::OPTION_ARROW_FOCUS`.
  */
object NavigationCheck extends harness.Example:
  def source = harness.Source.fltk("test/navigation.cxx")
  def run(): Unit = _root_.fltktest.Navigation.main(Array.empty)

  override def selfTest(): Unit =
    val Grid   = _root_.fltktest.Navigation.GRID
    val kids   = Find.window.children
    val inputs = kids.collect { case i: Input => i }
    assert(inputs.size > 20 && kids.size == inputs.size + 1, s"${inputs.size} inputs")
    // no two widgets overlap, and they are in reading order (top to bottom, left to right)
    for a <- kids; b <- kids if a ne b do
      assert(!(a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y), s"overlap: $a $b")
    val order = kids.map(k => (k.y, k.x))
    assert(order == order.sorted, "children aren't in reading order")
    assert(inputs.forall(i => i.w >= Grid && i.h >= Grid && i.w >= i.h))
    // the light button toggles the option
    val arrowFocus = Find.labelled[LightButton](" Arrow Focus")
    val before     = App.option(AppOption.ArrowFocus)
    assert(arrowFocus.value == before, "the light button doesn't show the option's default")
    arrowFocus.value = !before
    arrowFocus.doCallback()
    assert(App.option(AppOption.ArrowFocus) == !before)
    arrowFocus.value = before
    arrowFocus.doCallback()
    assert(App.option(AppOption.ArrowFocus) == before)
