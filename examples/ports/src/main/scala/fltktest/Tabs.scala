// Ported from FLTK `test/tabs.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tabs.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/tabs.fl: an Fl_Tabs (left) beside an Fl_Wizard (right) with
  * the same five pages, buttons to page through the wizard, a button that
  * adds tabs and a choice of how the tabs handle more than fit. Tabs can be
  * closed (`when(FL_WHEN_CLOSED)`); "cancel" and "OK" exit the program.
  *
  * Deviation: the window is shown without the command line (the original
  * passes argv to `show`).
  */
object Tabs:
  var window: DoubleWindow = null
  var tabsGroup: fltk.Tabs = null
  var wizard: fltk.Wizard = null
  /** The tabs' and the wizard's five pages. */
  var tabPages: Vector[Group] = Vector.empty
  var wizardPages: Vector[Group] = Vector.empty
  /** First, previous, next and last page of the wizard. */
  var navButtons: Vector[Button] = Vector.empty
  var addTabButton: Button = null
  var overflowChoice: Choice = null
  /** The number of the next tab "add tab" makes. */
  var n = 6

  /** `cb_tab`: a tab closed by its close button removes itself. */
  def cbTab(o: Group): Unit =
    if App.callbackReason == CallbackReason.Closed then o.parent.foreach(_.remove(o))

  /** `when(FL_WHEN_CLOSED)` (FINDINGS §9: core has no constant for it). */
  val WhenClosed = CallbackTrigger(16)

  private def boxLabel(x: Int, y: Int, label: String): Frame =
    val b = Frame(x, y, 130, 35, label)
    b.labelType = LabelType.Engraved
    b.labelFont = Font.HelveticaBold
    b

  private def message(text: String): Unit = Dialog.message(text)

  /** The five pages, laid out from `x` (10 for the tabs, 330 for the
    * wizard, whose pages are 5 pixels wider and differ a little).
    */
  private def pages(x: Int, w: Int, wizard: Boolean): Vector[Group] =
    def page(label: String, tooltip: String, sel: Int)(body: => Unit): Group =
      val g = Group(x, 60, w, 235, label)
      g.tooltip = tooltip
      if sel >= 0 then g.selectionColor = Color(sel)
      if !wizard then
        g.when = WhenClosed
        g.setCallback(cbTab)
      body
      g.end()
      g
    // the tabs' coordinates moved to the wizard: its inputs 320 to the
    // right, its rows of buttons 330
    def dx(px: Int) = px + x - 10
    def bx(px: Int) = if wizard then px + 330 else px

    val p1 = page(if wizard then "Label1" else "Label&1",
      "this tab tests correct keyboard navigation between text input fields", 1) {
      Input(dx(70), 80, 240, 40, "input:").tooltip = "This is the first input field"
      Input(dx(70), 120, 240, 30, "input2:").tooltip = ""
      Input(dx(70), 150, 240, 80, "input3:")
    }
    val p2 = page(if wizard then "tab2" else "tab&2",
      "tab2 tests among other things the cooperation of modal windows and tabs", 2) {
      Button(bx(20), 85, 100, 30, "button1").setCallback(_ =>
        message("Test to see if this modal window prevents you from " +
          "changing the tabs. It should."))
      Input(if wizard then 455 else 130, 130, 175, 30, "input in box2")
      Button(if wizard then 350 else 25, 170, 280, 30, "This is stuff inside the Fl_Group \"tab2\"")
      Button(if wizard then 350 else 25, 200, 280, 30, "Test event blocking by modal window").setCallback(_ =>
        message("Make sure you cannot change the tabs while this modal window is up"))
    }
    val p3 = page(if wizard then "tab3" else "tab&3", "tab3 checks for correct keyboard navigation", 3) {
      Button(bx(20), 80, 60, 80, "button2")
      Button(bx(80), 80, 60, 80, "button")
      Button(bx(140), 80, 60, 80, "button")
    }
    val p4 = page(if wizard then "tab4" else "&tab4",
      "this tab shows the issue of indicating a selected tab if the tab layouts are very similar", 5) {
      Button(bx(20), 80, 60, 120, "button2")
      Button(bx(80), 80, 60, 120, "button")
      Button(bx(140), 80, 60, 120, "button")
    }
    if !wizard then p4.labelType = LabelType.Engraved
    p4.labelFont = Font.HelveticaItalic
    val p5 = Group(x, 60, w, 235, if wizard then "     tab5      " else "@fileprint  &print")
    p5.tooltip = "tab5 verifies if visibility requests are handled correctly"
    if wizard then p5.labelType = LabelType.Engraved
    // the wizard's tab5 is laid out a little wider apart
    val (b2, b, clock, sub) = if wizard then (350, 420, 510, (350, 395, 440)) else (20, 90, 185, (20, 65, 110))
    Button(b2, 80, 60, 80, "button2").tooltip = "button2 has a different tooltip than tab5"
    Button(b, 80, 60, 80, "button")
    val c = Clock(clock, 80, 120, 120,
      "Make sure this clock does not use processor time when this tab is hidden or window is iconized")
    c.box = BoxType.OShadowBox
    c.color = Color(238)
    c.selectionColor = Color(0)
    c.labelFont = Font.Times
    c.labelSize = 10
    c.align = Align.Bottom | Align.Wrap
    def subwindow(sx: Int, color: Int, label: String | Null): PlainWindow =
      val s = if label == null then PlainWindow(sx, 190, 40, 55) else PlainWindow(sx, 190, 40, 55, label)
      s.box = BoxType.ThinDownBox
      s.color = Color(color)
      if label == null then s.align = Align.Inside
      s.end()
      s
    subwindow(sub._1, 173, null)
    subwindow(sub._2, 167, "subwindows:")
    subwindow(sub._3, 239, null)
    p5.end()

    // FLUID's `hide`: every page but one starts hidden
    if wizard then { p1.hide(); p3.hide(); p4.hide(); p5.hide() }
    else { p2.hide(); p3.hide(); p4.hide(); p5.hide() }
    Vector(p1, p2, p3, p4, p5)

  def main(args: Array[String]): Unit =
    window = DoubleWindow(660, 400, "Comparison of Fl_Tab (left) vs. Fl_Wizard (right)")

    boxLabel(95, 0, "class Fl_Tabs")
    tabsGroup = fltk.Tabs(10, 35, 315, 260)
    tabsGroup.setCallback { o =>
      o.value match
        case Some(sel) => println(s"Callback called for tab \"${sel.label}\"")
        case None      => println("Callback called")
    }
    tabsGroup.tooltip = "the various index cards test different aspects of the Fl_Tabs widget"
    tabsGroup.selectionColor = Color(4)
    tabsGroup.labelColor = Color(7)
    // tabsGroup.handleOverflow(TabsOverflow.Pulldown)
    tabPages = pages(10, 315, wizard = false)
    tabsGroup.end()
    tabsGroup.resizable(tabPages(0))

    boxLabel(410, 0, "class Fl_Wizard")
    wizard = fltk.Wizard(330, 35, 320, 260)
    wizardPages = pages(330, 320, wizard = true)
    wizard.end()
    wizard.resizable(wizardPages(0))

    val nav = Group(410, 305, 130, 25)
    def navButton(x: Int, label: String, tooltip: String, key: Int)(cb: => Unit): Button =
      val b = Button(x, 305, 30, 25, label)
      b.setCallback(_ => cb)
      b.tooltip = tooltip
      b.shortcut = Shortcut(key)
      b
    navButtons = Vector(
      navButton(410, "@|<", "go to first page [Home]", 0xff50)(wizard.child(0).foreach(wizard.value = _)),
      navButton(440, "@<", "go to previous page [left arrow]", 0xff51)(wizard.prev()),
      navButton(480, "@>", "go to next page in wizard [right arrow]", 0xff53)(wizard.next()),
      navButton(510, "@>|", "go to last page [End]", 0xff57) {
        val last = wizard.childCount - 1
        wizard.child(last).foreach(wizard.value = _)
      })
    nav.end()

    addTabButton = Button(60, 309, 70, 25, "add tab")
    addTabButton.setCallback { _ =>
      val (x, y) = (tabsGroup.x, tabsGroup.y + 25)
      val (w, h) = (tabsGroup.w, tabsGroup.h - 25)
      // The original sets Fl_Group::current(NULL) first: it never ends the
      // group it makes, so the next one would go inside. Ending it does the same.
      val newTab = Group(x, y, w, h, s"tab$n")
      newTab.when = WhenClosed
      newTab.setCallback(cbTab)
      val box = Frame(x + 5, y + 5, w - 10, h - 10, s"Empty tab $n.")
      box.align = Align.Center | Align.Inside
      newTab.end()
      tabsGroup.add(newTab)
      n += 1
    }
    addTabButton.tooltip = "Add more tabs to check overflow handling."

    overflowChoice = Choice(212, 309, 95, 25, "overflow:")
    overflowChoice.tooltip = "Change how Fl_Tabs handles more tabs than fit into the tabs space."
    overflowChoice.downBox = BoxType.BorderBox
    overflowChoice.add("compress")(_ => tabsGroup.handleOverflow(TabsOverflow.Compress))
    overflowChoice.add("clip")(_ => tabsGroup.handleOverflow(TabsOverflow.Clip))
    overflowChoice.add("pulldown")(_ => tabsGroup.handleOverflow(TabsOverflow.Pulldown))
    overflowChoice.add("drag")(_ => tabsGroup.handleOverflow(TabsOverflow.Drag))
    overflowChoice.value = 0 // FLUID's static menu starts at its first item

    Input(60, 345, 250, 25, "input:")
    Button(490, 345, 70, 30, "cancel").setCallback(_ => scala.sys.exit(1))
    ReturnButton(570, 345, 70, 30, "OK").setCallback(_ => scala.sys.exit(0))

    window.end()
    window.resizable(tabsGroup)
    window.show()
    App.run()
