// Ported from FLTK `test/wizard.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/wizard.cxx
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/wizard.cxx: an Fl_Wizard with three labelled panels and
  * "Prev Panel" / "Next Panel" buttons that wrap around at either end.
  */
object Wizard:
  /** Panel: an engraved group showing its label in the middle. */
  def panel(x: Int, y: Int, w: Int, h: Int, c: Color, t: String): Group =
    val p = Group(x, y, w, h, t)
    p.align = Align.Inside | Align.Center
    p.box = BoxType.EngravedBox
    p.labelColor = c
    p.labelSize = 20
    p.end()
    p

  /** The Wizard subclass: three panels, wrapping next/prev. */
  final class PanelWizard(x: Int, y: Int, w: Int, h: Int):
    val wizard = fltk.Wizard(x, y, w, h)
    val p1     = panel(x, y, w, h, Color.Red, "Panel 1")
    val p2     = panel(x, y, w, h, Color.Magenta, "Panel 2")
    val p3     = panel(x, y, w, h, Color.Blue, "Panel 3")
    wizard.value = p1
    private def is(p: Group) = wizard.value.exists(_.widgetPtr == p.widgetPtr)
    def nextPanel(): Unit = if is(p3) then wizard.value = p1 else wizard.next()
    def prevPanel(): Unit = if is(p1) then wizard.value = p3 else wizard.prev()

  def main(args: Array[String]): Unit =
    val window = PlainWindow(300, 165, "Fl_Wizard test")
    val wizard = PanelWizard(5, 5, 290, 100)
    wizard.wizard.end()
    val buttons = Group(5, 110, 290, 50)
    buttons.box = BoxType.EngravedBox
    val prevButton = Button(15, 120, 110, 30, "@< Prev Panel")
    prevButton.setCallback(_ => wizard.prevPanel())
    prevButton.align = Align.Inside | Align.Center | Align.Left
    val nextButton = Button(175, 120, 110, 30, "Next Panel @>")
    nextButton.align = Align.Inside | Align.Center | Align.Right
    nextButton.setCallback(_ => wizard.nextPanel())
    buttons.end()
    window.end()
    window.show()
    App.run()
