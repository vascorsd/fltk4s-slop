package fltkexamples

import scala.util.Using

import fltk.*
import harness.Find

/** Checks [[HowtoBrowserWithIcons]] from outside: seven lines; picking an
  * icon in the choice puts that icon (none, 9x11, 14x14, 50x34) on lines 3
  * to 5 only. It starts with the small one.
  */
object HowtoBrowserWithIconsCheck extends harness.Example:
  def source = harness.Source.fltk("examples/howto-browser-with-icons.cxx")
  def run(): Unit = _root_.fltkexamples.HowtoBrowserWithIcons.main(Array.empty)

  override def selfTest(): Unit =
    val browser = Find.all[MultiBrowser].head
    val choice = Find.all[Choice].head
    assert(browser.size == 7 && (1 to 7).map(browser.text(_).getOrElse("")) ==
      Seq("One", "Two", "Three", "Four", "Five", "Six", "Seven"))
    assert(browser.textSize == 14)
    /** (w, h) of each line's icon, if any: copies, closed here. */
    def icons = (1 to 7).map(l => browser.icon(l).map(i => Using.resource(i)(i => (i.w, i.h))))
    def expect(size: Option[(Int, Int)]) =
      assert(icons == Seq(None, None, size, size, size, None, None), icons.toString)
    assert(choice.choice.contains("Small"))
    expect(Some((9, 11)))
    def pick(i: Int): Unit = { choice.value = i; choice.doCallback() }
    pick(3); expect(Some((50, 34)))
    pick(2); expect(Some((14, 14)))
    pick(0); expect(None)
    pick(1); expect(Some((9, 11)))
