package fltktest

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[Tabs]] from outside: the window, the tabs' and the wizard's
  * pages with their labels, colors, tooltips and contents, which page each
  * shows first; the tabs' callback printing the selected tab; the wizard's
  * four buttons and their shortcuts; the four buttons showing a message;
  * "add tab" (each new tab closable, with its box, numbered from 6); the
  * overflow choice changing how the crowded tabs are drawn; resizing (the
  * tabs take the extra space). cfltk can't give a callback FLTK's "closed"
  * reason, so only the other side is checked: a tab's callback without it
  * keeps the tab. "cancel" and "OK" exit the program, so they're only looked at.
  */
object TabsCheck extends harness.Example:
  def source = harness.Source.fltk("test/tabs.fl")
  def run(): Unit = Find.keepingOutput(_root_.fltktest.Tabs.main(Array.empty))

  override def selfTest(): Unit =
    import _root_.fltktest.Tabs as P
    val win   = P.window
    val tabs  = P.tabsGroup
    val wiz   = P.wizard
    def turns(n: Int): Unit = for _ <- 1 to n do App.waitFor(0.02)
    def same(a: Option[Widget], b: Widget) = a.exists(_.widgetPtr == b.widgetPtr)
    def geom(w: Widget) = (w.x, w.y, w.w, w.h)
    def kids[W <: Widget](g: GroupExt)(using ct: scala.reflect.ClassTag[W]): List[W] =
      g.children.toList.collect { case w: W => w }

    // dialogs answered by a timer, as in AskCheck
    val answers = mutable.Queue.empty[WindowExt => Unit]
    val seen = mutable.ListBuffer.empty[List[String]]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.children.toList.map(_.label)
        if answers.isEmpty then w.hide() // not expected: the checks below fail
        else answers.dequeue()(w)
      }
    }
    def press(label: String)(w: WindowExt): Unit = Find.labelled[Widget](label).doCallback()
    def answering(as: (WindowExt => Unit)*)(body: => Unit): List[List[String]] =
      seen.clear(); answers.enqueueAll(as)
      body
      assert(answers.isEmpty, s"${answers.size} dialogs didn't come up")
      assert(App.modal.isEmpty, "a dialog is left")
      assert(seen.size == as.size, s"${seen.size} dialogs for ${as.size} answers: $seen")
      seen.toList

    try
      // the window, resizing with the tabs; the two engraved headings
      assert(win.w == 660 && win.h == 400 && win.label == "Comparison of Fl_Tab (left) vs. Fl_Wizard (right)", "line 54")
      for (l, x) <- List("class Fl_Tabs" -> 95, "class Fl_Wizard" -> 410) do
        val f = Find.labelled[Frame](l)
        assert(geom(f) == (x, 0, 130, 35) && f.labelType == LabelType.Engraved && f.labelFont == Font.HelveticaBold, s"line 57: $l")

      // the tabs: five pages, the first shown; four closable
      assert(geom(tabs) == (10, 35, 315, 260) && tabs.selectionColor == Color(4) && tabs.labelColor == Color(7), "line 60")
      assert(tabs.tooltip == "the various index cards test different aspects of the Fl_Tabs widget", "line 61")
      val pages = kids[Group](tabs)
      assert(pages.map(_.label) == List("Label&1", "tab&2", "tab&3", "&tab4", "@fileprint  &print"), s"line 63: ${pages.map(_.label)}")
      assert(pages.size == tabs.childCount && pages.forall(geom(_) == (10, 60, 315, 235)), "line 64")
      assert(pages.map(_.selectionColor.code).take(4) == List(1, 2, 3, 5), "line 65")
      assert(pages.map(_.when.code) == List(16, 16, 16, 16, CallbackTrigger.Release.code), s"line 66: ${pages.map(_.when)}")
      assert(pages.map(_.visible) == List(true, false, false, false, false) && same(tabs.value, pages(0)), "line 67")
      assert(pages(3).labelType == LabelType.Engraved && pages(3).labelFont == Font.HelveticaItalic, "line 68")
      assert(pages.take(3).forall(p => p.labelType == LabelType.Normal && p.labelFont == Font.Helvetica), "line 69")
      assert(pages.map(_.tooltip) == List(
        "this tab tests correct keyboard navigation between text input fields",
        "tab2 tests among other things the cooperation of modal windows and tabs",
        "tab3 checks for correct keyboard navigation",
        "this tab shows the issue of indicating a selected tab if the tab layouts are very similar",
        "tab5 verifies if visibility requests are handled correctly"), "line 75")
      // their contents
      val in1 = kids[Input](pages(0))
      assert(in1.map(i => (i.label, geom(i))) == List(("input:", (70, 80, 240, 40)), ("input2:", (70, 120, 240, 30)),
        ("input3:", (70, 150, 240, 80))), s"line 79: ${in1.map(geom)}")
      assert(in1.map(_.tooltip) == List("This is the first input field", "", ""), "line 80")
      assert(pages(1).children.map(c => (c.label, geom(c))).toList == List(("button1", (20, 85, 100, 30)),
        ("input in box2", (130, 130, 175, 30)), ("This is stuff inside the Fl_Group \"tab2\"", (25, 170, 280, 30)),
        ("Test event blocking by modal window", (25, 200, 280, 30))), "line 83")
      assert(kids[Button](pages(2)).map(b => (b.label, geom(b))) == List(("button2", (20, 80, 60, 80)),
        ("button", (80, 80, 60, 80)), ("button", (140, 80, 60, 80))), "line 85")
      assert(kids[Button](pages(3)).map(b => (b.label, geom(b))) == List(("button2", (20, 80, 60, 120)),
        ("button", (80, 80, 60, 120)), ("button", (140, 80, 60, 120))), "line 87")
      def page5(p: Group, bx: (Int, Int), cx: Int, sx: List[Int]): Unit =
        val bs = kids[Button](p)
        assert(bs.map(b => (b.label, b.x)) == List(("button2", bx._1), ("button", bx._2)), s"line 90: ${bs.map(_.x)}")
        assert(bs.map(_.tooltip) == List("button2 has a different tooltip than tab5", ""), "line 91")
        val c = kids[Clock](p).head
        assert(geom(c) == (cx, 80, 120, 120) && c.box == BoxType.OShadowBox && c.color == Color(238), "line 93")
        assert(c.selectionColor == Color(0) && c.labelFont == Font.Times && c.labelSize == 10, "line 94")
        assert(c.align == (Align.Bottom | Align.Wrap) && c.label.startsWith("Make sure this clock does not use"), "line 95")
        val subs = kids[PlainWindow](p)
        assert(subs.map(geom) == sx.map((_, 190, 40, 55)) && subs.forall(_.box == BoxType.ThinDownBox), s"line 97: ${subs.map(geom)}")
        assert(subs.map(_.color.code) == List(173, 167, 239) && subs.map(_.label) == List("", "subwindows:", ""), "line 98")
        assert(subs.map(_.align) == List(Align.Inside, Align.Top, Align.Inside), s"line 99: ${subs.map(_.align)}")
      page5(pages(4), (20, 90), 185, List(20, 65, 110))

      // the wizard: the same pages, moved right, starting at the second
      assert(geom(wiz) == (330, 35, 320, 260), "line 103")
      val wpages = kids[Group](wiz)
      assert(wpages.map(_.label) == List("Label1", "tab2", "tab3", "tab4", "     tab5      "), "line 105")
      assert(wpages.forall(geom(_) == (330, 60, 320, 235)) && wpages.forall(_.when == CallbackTrigger.Release), "line 106")
      assert(wpages.map(_.visible) == List(false, true, false, false, false) && same(wiz.value, wpages(1)), "line 107")
      assert(wpages(3).labelFont == Font.HelveticaItalic && wpages(3).labelType == LabelType.Normal, "line 108")
      assert(wpages(4).labelType == LabelType.Engraved && wpages.map(_.tooltip) == pages.map(_.tooltip), "line 109")
      assert(kids[Input](wpages(0)).map(geom) == in1.map(i => (i.x + 320, i.y, i.w, i.h)), "line 110")
      assert(wpages(1).children.map(c => (c.x, c.y)).toList == List((350, 85), (455, 130), (350, 170), (350, 200)), "line 111")
      assert(kids[Button](wpages(2)).map(_.x) == List(350, 410, 470) && kids[Button](wpages(3)).map(_.x) == List(350, 410, 470), "line 112")
      page5(wpages(4), (350, 420), 510, List(350, 395, 440))

      // the tabs' callback prints the tab shown
      tabs.doCallback()
      tabs.value = pages(3)
      tabs.doCallback()
      assert(Find.printed.takeRight(2) == List("Callback called for tab \"Label&1\"", "Callback called for tab \"&tab4\""),
        s"line 120: ${Find.printed}")
      assert(pages.map(_.visible) == List(false, false, false, true, false), "line 121")
      // a page's callback removes it only when FLTK says it was closed
      pages.take(4).foreach(_.doCallback())
      assert(tabs.childCount == 5 && pages.forall(_.parent.exists(_.widgetPtr == tabs.widgetPtr)), "line 124")
      tabs.value = pages(0)

      // the wizard's buttons, with their keys (Home, Left, Right, End)
      val nav = P.navButtons
      assert(nav.map(b => (b.label, geom(b))) == Vector(("@|<", (410, 305, 30, 25)), ("@<", (440, 305, 30, 25)),
        ("@>", (480, 305, 30, 25)), ("@>|", (510, 305, 30, 25))), "line 130")
      assert(nav.map(_.shortcut.code) == Vector(0xff50, 0xff51, 0xff53, 0xff57), "line 131")
      assert(nav.map(_.tooltip) == Vector("go to first page [Home]", "go to previous page [left arrow]",
        "go to next page in wizard [right arrow]", "go to last page [End]"), "line 133")
      def page: Int = wpages.indexWhere(p => same(wiz.value, p))
      // last, previous twice, first, next twice, previous, last, next (stays), first, previous (stays)
      val walk = List(3, 1, 1, 0, 2, 2, 1, 3, 2, 0, 1).map { i => Find.press(nav(i)); page }
      assert(walk == List(4, 3, 2, 0, 1, 2, 1, 4, 4, 0, 0), s"line 137: $walk")
      assert(wpages.map(_.visible) == List(true, false, false, false, false), "line 138")
      // tab5's subwindows, shown on the way, are in FLTK's list of shown windows
      val subs = kids[PlainWindow](wpages(4))
      assert(subs.forall(s => s.shown && !s.visibleR && App.windows.exists(_.widgetPtr == s.widgetPtr)), "line 141")

      // the buttons showing a message, in both
      val m1 = "Test to see if this modal window prevents you from changing the tabs. It should."
      val m2 = "Make sure you cannot change the tabs while this modal window is up"
      val shown = answering(press("Close"), press("Close"), press("Close"), press("Close")) {
        for p <- List(pages(1), wpages(1)); l <- List("button1", "Test event blocking by modal window") do
          p.children.find(_.label == l).get.doCallback()
      }
      assert(shown.map(_.filter(t => t == m1 || t == m2)) == List(List(m1), List(m2), List(m1), List(m2)), s"line 150: $shown")

      // "add tab": closable tabs numbered from 6, each with a box saying so,
      // the space below the tabs' labels
      val before = win.childCount
      val add = P.addTabButton
      assert(geom(add) == (60, 309, 70, 25) && add.tooltip == "Add more tabs to check overflow handling.", "line 156")
      Find.press(add); Find.press(add)
      assert(win.childCount == before && tabs.childCount == 7, "line 158")
      // what is made next goes in no group: the original sets
      // Fl_Group::current(NULL), as the new tab is never ended
      val probe = Frame(0, 0, 10, 10)
      try assert(probe.parent.isEmpty, s"line 162: ${probe.parent.map(_.label)}") finally probe.delete()
      val added = kids[Group](tabs).drop(5)
      assert(added.map(_.label) == List("tab6", "tab7") && added.forall(geom(_) == (10, 60, 315, 235)), "line 164")
      // (made visible, as FLTK makes widgets; the tabs hide all but the first
      // visible one when asked which they show, as drawing does)
      assert(added.forall(_.when.code == 16) && same(tabs.value, pages(0)) && added.forall(!_.visible), "line 167")
      val boxes = added.map(g => kids[Frame](g))
      assert(boxes.map(_.map(f => (f.label, geom(f), f.align))) == List(
        List(("Empty tab 6.", (15, 65, 305, 225), Align.Center | Align.Inside)),
        List(("Empty tab 7.", (15, 65, 305, 225), Align.Center | Align.Inside))), "line 171")
      added(0).doCallback()
      assert(tabs.childCount == 7, "line 173")
      tabs.value = added(1)
      tabs.doCallback()
      assert(Find.printed.last == "Callback called for tab \"tab7\"" && added(1).visible && !pages(0).visible, "line 176")

      // the overflow choice: once the tabs don't fit, each way draws them
      // differently. With the last-but-five tab shown, pulldown and drag
      // scroll it into view (FLTK does so when drawing); with the first,
      // drag looks like clip. Back to compress draws what it did first.
      val ov = P.overflowChoice
      assert(geom(ov) == (212, 309, 95, 25) && ov.label == "overflow:" && ov.downBox == BoxType.BorderBox, "line 183")
      assert(ov.tooltip == "Change how Fl_Tabs handles more tabs than fit into the tabs space.", "line 184")
      assert((0 until ov.size - 1).map(i => ov.at(i).flatMap(_.label)) == Vector("compress", "clip", "pulldown", "drag").map(Some(_)), "line 185")
      assert(ov.value == 0, "line 186")
      for _ <- 1 to 6 do Find.press(add)
      assert(tabs.childCount == 13 && P.n == 14 && same(tabs.value, added(1)), "line 188")
      def bar(mode: String): Option[Vector[Byte]] =
        Find.pickMenuItem(ov, mode)
        tabs.redraw()
        turns(4)
        Draw.captureWindowPart(win, tabs.x, tabs.y, tabs.w, 25).map { img =>
          try img.toRgbData.toVector finally img.close()
        }
      val drawn = List("compress", "clip", "pulldown", "drag", "compress").map(bar)
      assert(ov.value == 0, "line 197")
      tabs.value = pages(0)
      val first = List("clip", "drag").map(bar)
      if (drawn ++ first).forall(_.isDefined) then
        val d = drawn.map(_.get)
        assert(d.take(4).distinct.size == 4, "line 202: two ways look the same")
        assert(d(4) == d(0) && first(1).get != d(3), "line 203")
        // drag, with the first tab shown, is clip moved right a pixel: FLTK
        // keeps 2 pixels (BORDER) left of the first tab, the box gives 1
        val (c, g) = (first(0).get, first(1).get)
        val bpp = c.size / (tabs.w * 25)
        def px(v: Vector[Byte], x: Int, y: Int) = v.slice((y * tabs.w + x) * bpp, (y * tabs.w + x) * bpp + 3)
        assert(c != g && (0 until 25).forall(y => (5 until 250).forall(x => px(c, x, y) == px(g, x + 1, y))), "line 209")
      else assert(!scala.scalanative.meta.LinktimeInfo.isMac, "line 210")
      Find.pickMenuItem(ov, "compress")

      // the rest: the input, and the two buttons that exit (not pressed)
      val in = kids[Input](win).find(_.label == "input:").get
      assert(geom(in) == (60, 345, 250, 25), "line 215")
      val cancel = Find.labelled[Button]("cancel")
      val ok = Find.labelled[ReturnButton]("OK")
      assert(geom(cancel) == (490, 345, 70, 30) && geom(ok) == (570, 345, 70, 30), "line 218")

      // resizing: the tabs take the extra space; what is beside them grows as
      // tall, what is below as wide (the input's edges, inside the tabs'
      // width, scale: 10 + 50 * 415 / 315 = 75 and 10 + 300 * 415 / 315 = 405);
      // the rest moves
      win.resize(win.x, win.y, 760, 500)
      turns(2)
      assert(geom(tabs) == (10, 35, 415, 360) && kids[Group](tabs).forall(geom(_) == (10, 60, 415, 335)), s"line 226: ${geom(tabs)}")
      assert(geom(wiz) == (430, 35, 320, 360) && geom(ok) == (670, 445, 70, 30) && geom(in) == (75, 445, 330, 25), s"line 227: ${geom(wiz)} ${geom(ok)} ${geom(in)}")
      win.resize(win.x, win.y, 660, 400)
      turns(2)
      assert(geom(tabs) == (10, 35, 315, 260) && geom(wiz) == (330, 35, 320, 260), "line 230")
    finally closer.cancel()
