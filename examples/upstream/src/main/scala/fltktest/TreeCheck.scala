package fltktest

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[Tree]] from outside: the layout and what the controls show at
  * startup; the tree built by RebuildTree (sorted branches, closed ones, the
  * widgets in items, user icons); the tree's callback lines; "Test Callback
  * Flag" (cfltk's `close` always runs the callback, so its two "OFF" close
  * tests fail, FINDINGS 7.3); every button, toggle, choice and slider of the
  * four panels, the color dialogs (answered by a timer), show_item's
  * positions, "Add 20,000", the help window and resizing; then puts the
  * startup state back for the screenshot.
  */
object TreeCheck extends harness.Example:
  def source = harness.Source.fltk("test/tree.fl")
  def run(): Unit = _root_.fltktest.Tree.main(Array.empty)
  override def minSmokeSeconds: Double = 10

  override def selfTest(): Unit =
    import _root_.fltktest.Tree as T
    def geom(w: Widget) = (w.x, w.y, w.w, w.h)
    def turns(n: Int): Unit = for _ <- 1 to n do App.waitFor(0.02)
    val t = T.tree

    // dialogs answered by a timer, as in AskCheck
    val answers = mutable.Queue.empty[WindowExt => Unit]
    val seen = mutable.ListBuffer.empty[(String, List[String])]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.label -> w.children.toList.map(_.label)
        if answers.isEmpty then w.hide() // not expected: the checks below fail
        else answers.dequeue()(w)
      }
    }
    def answering(as: (WindowExt => Unit)*)(body: => Unit): List[(String, List[String])] =
      seen.clear(); answers.enqueueAll(as)
      body
      assert(answers.isEmpty, s"${answers.size} dialogs didn't come up")
      assert(App.modal.isEmpty, "a dialog is left")
      assert(seen.size == as.size, s"${seen.size} dialogs for ${as.size} answers: $seen")
      seen.toList
    /** fl_message and fl_alert end when their window is hidden. */
    val close: WindowExt => Unit = _.hide()
    def says(d: (String, List[String]), text: String) = d._2.contains(text)
    /** The color chooser: checks the color it starts with, sets another, presses OK. */
    var chooserStart = (-1, -1, -1)
    def chooseColor(r: Int, g: Int, b: Int)(w: WindowExt): Unit =
      w.children.collectFirst { case cc: ColorChooser => cc }.foreach { cc =>
        chooserStart = cc.rgbColor
        cc.setRgb(r, g, b)
      }
      w.children.find(_.label == "OK").get.doCallback()
    val cancel: WindowExt => Unit = w => w.children.find(_.label == "Cancel").get.doCallback()

    // the terminal: the lines printed since the last look (then cleared: it
    // keeps a limited history)
    def newLines(): List[String] =
      val l = T.tty.text().linesIterator.map(_.trim).filter(_.nonEmpty).toList
      T.tty.clearScreenHome(false); T.tty.clearHistory()
      l
    def lines(expected: List[String], what: String): Unit =
      val l = newLines()
      assert(l == expected, s"$what: $l")
    def cb(label: String, reason: String, changed: Int) =
      s"TREE CALLBACK: label='$label' userdata=1234 reason=$reason, changed=$changed"

    def item(p: String) = t.findItem(p).getOrElse(throw AssertionError(s"no item '$p'"))
    def labels(i: TreeItem) = i.children.map(_.label).toList
    def top = labels(t.root.get)
    def selected = t.selectedItems.map(_.label).toList
    def only(paths: String*): Unit = { t.deselectAll(None, false); paths.foreach(t.select(_, false)) }
    def pick(c: Choice, label: String): Unit = { Find.pickMenuItem(c, label); c.doCallback() }
    def items(c: Choice) = (0 until c.size - 1).flatMap(i => c.at(i).flatMap(_.label)).toList
    def slide(s: ValueSlider, v: Double): Unit = { s.value = v; s.doCallback() }
    def panel(l: String) = Find.labelled[Group](l)
    /** A pixel of an image, as RGBA (pixmaps convert to RGBA). */
    def rgba(img: Image, x: Int, y: Int) =
      val d = img.toRgbData
      val k = (y * img.dataW + x) * 4
      (d(k) & 0xff, d(k + 1) & 0xff, d(k + 2) & 0xff, d(k + 3) & 0xff)
    val defaultTop = List("Aaa", "Bbb", "Ccc", "Ddd", "Ascending", "Descending", "Long Line", "500 Items")

    try
      turns(5)
      // ---- the window
      val win = T.window
      assert(win.label == "tree" && (win.w, win.h) == (1045, 730), "line 90")
      assert(geom(t) == (15, 22, 320, 539) && t.label == "Tree" && t.tooltip == "Test tree", "line 91")
      assert(t.box == BoxType.DownBox && t.color == Color(55) && t.selectionColor == Color(15), "line 92")
      assert(geom(T.tty) == (16, 571, 1014, 149) && geom(T.resizerBox) == (0, 263, 15, 14), "line 93")
      assert(T.resizerBox.label.isEmpty && T.resizerBox.box == BoxType.NoBox, "line 94")
      for (l, g) <- List("Tree Globals" -> (350, 23, 330, 389), "Test Operations" -> (350, 435, 330, 125),
          "Selected Items" -> (696, 23, 335, 246), "Tree Fonts + Colors" -> (695, 298, 335, 186)) do
        val p = panel(l)
        assert(geom(p) == g && p.box == BoxType.GtkDownBox && p.color == Color(47) && p.labelSize == 12, s"line 98 $l")
        assert(p.parent.exists(c => geom(c) == (350, 5, 681, 556)), s"line 99 $l")
      assert(panel("Tree Globals").tooltip == panel("Selected Items").tooltip, "line 100")
      assert(panel("Test Operations").tooltip.startsWith("These controls only affect the defaults"), "line 101")
      assert(!Find.all[Button].exists(_.label == "Load Database..."), "line 102: left out (no Fl_Tree::load in cfltk)")
      val m = T.margintopSlider
      assert(geom(m) == (505, 36, 155, 16) && m.typeCode == SliderType.Horizontal.code && m.color == Color(46), "line 104")
      assert(m.selectionColor == Color(1) && m.labelSize == 10 && m.textSize == 9 && m.align == Align.Left, "line 105")
      assert((m.minimum, m.maximum, m.step) == (0.0, 100.0, 1.0), "line 106")
      assert((T.marginleftSlider.maximum, T.marginbottomSlider.maximum, T.connectorwidthSlider.minimum) == (200.0, 275.0, 1.0), "line 107")
      assert(geom(T.connectorwidthSlider) == (505, 195, 155, 16) && T.connectorwidthSlider.labelSize == 11, "line 108")
      assert(geom(T.whenmodeChooser) == (520, 319, 140, 21) && T.whenmodeChooser.downBox == BoxType.BorderBox, "line 109")
      assert(T.whenmodeChooser.labelSize == 12 && T.whenmodeChooser.textSize == 11, "line 110")
      assert(items(T.whenmodeChooser) == List("Changed", "Released", "Never"), "line 111")
      assert((0 until 3).forall(i => T.whenmodeChooser.at(i).exists(_.labelSize == 12)), "line 112")
      assert(items(T.collapseiconsChooser) == List("Default", "Custom", "Off"), "line 113")
      assert(items(T.connectorstyleChooser) == List("None", "Dotted", "Solid"), "line 114")
      assert(items(T.selectmodeChooser) == List("None", "Single", "Multi", "Single + drag"), "line 115")
      assert(items(T.reselectmodeChooser) == List("Selectable Once", "Selectable Always"), "line 116")
      for c <- List(T.selectedLabelfontChoice, T.labelfontChoice, T.itemLabelfontChoice) do
        assert(items(c) == T.fontNames && T.fontNames.size == 16, s"line 118 ${c.label}")
      assert(T.selectedLabelfontChoice.textSize == 11 && T.labelfontChoice.textSize == 12, "line 119")
      assert(geom(T.usericonRadio) == (485, 351, 20, 16) && T.usericonRadio.align == Align(7), "line 120")
      assert(T.usericonRadio.downBox == BoxType.DownBox && T.usericonRadio.labelSize == 11, "line 121")
      assert(geom(T.showitemBox) == (370, 460, 70, 82) && T.showitemBox.label == "show_item()\n", "line 122")
      assert(T.showitemBox.children.map(_.label).toList == List("Show", "Top", "Mid", "Bot"), "line 123")
      assert(geom(T.deactivateItemsToggle) == (758, 134, 100, 16) && T.deactivateItemsToggle.selectionColor == Color(1), "line 124")
      assert(T.deactivateItemsToggle.labelSize == 9 && T.deactivateItemsToggle.label == " Deactivate Items", "line 125")
      assert(geom(T.allLabelfgcolorButton) == (863, 81, 16, 16) && T.allLabelfgcolorButton.box == BoxType.DownBox, "line 126")
      assert(geom(T.xItemLabelbgcolorButton) == (993, 433, 16, 16) && T.xItemLabelbgcolorButton.align == Align.Inside, "line 127")
      assert(T.itemLabelfgcolorButton.labelSize == 12 && T.labelcolorButton.labelSize == 11, "line 128")
      assert(geom(T.testsuggsButton) == (935, 545, 95, 16) && T.testsuggsButton.labelSize == 9, "line 129")
      assert(geom(T.scrollbarSizeSlider) == (835, 519, 180, 16) && T.scrollbarSizeSlider.minimum == 5.0, "line 130")
      assert(Tooltip.fontSize == 10, "line 131")

      // ---- startup: the tree RebuildTree made, and the controls showing its state
      assert(newLines() == List(cb("500 Items", "closed", 0)), "line 134: close(\"500 Items\") runs the callback")
      assert(t.root.exists(_.label == "ROOT") && top == defaultTop, s"line 135 $top")
      assert(labels(item("Ascending")) == List("Aaa", "Bbb", "Ccc", "Xxx", "Yyy", "Zzz"), "line 136")
      assert(labels(item("Descending")) == List("Zzz", "Yyy", "Xxx", "Ccc", "Bbb", "Aaa"), "line 137")
      assert(List("Ascending", "Descending", "Long Line", "Long Line/Longer Line", "500 Items").forall(item(_).isClose), "line 138")
      assert(item("Bbb").isOpen && labels(item("Bbb/child-01")) == List("111", "222", "333"), "line 139")
      val five = item("500 Items")
      assert(five.childCount == 500 && labels(five).head == "item 0001" && labels(five).last == "item 0500", "line 141")
      assert(labels(item("Long Line/Longer Line")) == List("The quick brown fox jumped over the lazy dog. ---------------- 0123456789"), "line 142")
      assert(item("Bbb/child-02").widget.exists(_ == T.in) && T.in.label == "Fl_Input test", "line 143")
      assert(T.in.align == Align.Right && T.in.labelSize == 10 && T.in.textSize == 10, "line 144")
      assert(item("Bbb/child-03").widget.exists(_ == T.but) && T.but.label == "ccc button" && T.but.labelSize == 10, "line 145")
      assert(item("Bbb/child-04").widget.exists(_ == T.grp) && T.grp.color == Color.White, "line 146")
      assert(T.grp.children.map(_.label).toList == List("D1", "D2") && T.grp.children.forall(_.w == 65), "line 147")
      assert(t.items.forall(_.userIcon.exists(i => (i.w, i.h) == (11, 11))), "line 148: every item has a user icon")
      // the XPMs' pixel (5, 1): the folder's '@' #808011, the document's 'x' #d8d8f8
      assert(item("Bbb").userIcon.map(rgba(_, 5, 1)).contains((0x80, 0x80, 0x11, 255)), "line 150: a folder")
      assert(item("Aaa").userIcon.map(rgba(_, 5, 1)).contains((0xd8, 0xd8, 0xf8, 255)), "line 151: a document")
      assert(t.itemReselectMode == TreeItemReselectMode.Always && t.selectMode == TreeSelect.Multi, "line 152")
      assert(T.selectmodeChooser.value == 2 && T.reselectmodeChooser.value == 1, "line 153")
      assert(t.when == CallbackTrigger.Changed && T.whenmodeChooser.value == 0, "line 154")
      assert(t.itemDrawMode == TreeItemDrawMode.Default && t.openIcon.isEmpty && t.showCollapse, "line 155")
      assert(T.connectorstyleChooser.value == t.connectorStyle.code && T.collapseiconsChooser.value == 0, "line 156")
      for (s, v) <- List(T.margintopSlider -> t.marginTop, T.marginleftSlider -> t.marginLeft,
          T.marginbottomSlider -> t.marginBottom, T.linespacingSlider -> t.lineSpacing,
          T.usericonmarginleftSlider -> t.userIconMarginLeft, T.labelmarginleftSlider -> t.labelMarginLeft,
          T.widgetmarginleftSlider -> t.widgetMarginLeft, T.openchildMarginbottomSlider -> t.openChildMarginBottom,
          T.connectorwidthSlider -> t.connectorWidth, T.selectedLabelsizeSlider -> t.itemLabelSize,
          T.labelsizeSlider -> t.labelSize, T.itemLabelsizeSlider -> t.itemLabelSize,
          T.treeScrollbarSizeSlider -> t.scrollbarSize, T.scrollbarSizeSlider -> App.scrollbarSize) do
        assert(s.value == v, s"line 164 ${s.label}: ${s.value} != $v")
      assert(T.usericonRadio.value && T.showrootRadio.value == t.showRoot && T.visiblefocusCheckbox.value == t.visibleFocus, "line 165")
      assert(!T.labelandwidgetRadio.value && !T.itemheightfromwidgetRadio.value, "line 166")
      assert(T.globalvisiblefocusCheckbox.value == App.visibleFocus, "line 167")
      assert(T.selectedLabelfontChoice.value == t.itemLabelFont.code && T.labelfontChoice.value == t.labelFont.code, "line 168")
      assert(T.colorButton.color == t.color && T.labelcolorButton.color == t.labelColor, "line 169")
      assert(T.selectionColorButton.color == Color(15) && T.itemLabelfgcolorButton.color == t.itemLabelFgColor, "line 170")
      assert(t.itemLabelBgColor == Color(0xffffffff) && T.itemLabelbgcolorButton.color == Color(0xffffffff), "line 171")
      assert(T.allLabelfgcolorButton.color == t.itemLabelFgColor && T.allLabelbgcolorButton.color == Color(0xffffffff), "line 172")
      val start = (t.labelColor, t.itemLabelFgColor, t.labelFont, t.labelSize, t.itemLabelFont, t.itemLabelSize,
        t.marginTop, t.marginLeft, t.marginBottom, t.lineSpacing, t.userIconMarginLeft, t.labelMarginLeft,
        t.widgetMarginLeft, t.openChildMarginBottom, t.connectorWidth, t.connectorStyle, App.scrollbarSize)

      // ---- the tree's callback
      t.select("Bbb/child-01/111", true)
      t.select("Bbb/child-01/111", true)
      t.deselect("Bbb/child-01/111", true)
      t.close("Bbb")
      t.open("Bbb", true)
      assert(newLines() == List(cb("111", "selected", 1), cb("111", "reselected", 0), cb("111", "deselected", 1),
        cb("Bbb", "closed", 0), cb("Bbb", "opened", 0)), "line 184")
      assert(!t.changed, "line 185: the callback clears changed()")

      // ---- Test Callback Flag
      val flag = answering(close, close, close)(Find.press(T.testcallbackflagButton))
      assert(says(flag(0), "FAILED 'OFF' TEST\n close(item) triggered cb!"), s"line 189 $flag")
      assert(says(flag(1), "FAILED 'OFF' TEST\n close(path) triggered cb!"), s"line 190 $flag")
      assert(says(flag(2), "TEST COMPLETED\n If you didn't see any error dialogs, test PASSED."), s"line 191 $flag")
      val flagLines = newLines()
      def root(reason: String) = cb("ROOT", reason, if reason.contains("select") then 1 else 0)
      val (sel, desel, opened, closed) = ("selected", "deselected", "opened", "closed")
      val expectFlag = List(closed, closed, desel) ++                                  // OFF: cfltk's close, and "leave deselected"
        List(closed, opened, closed, opened, closed, opened, closed, sel, desel, sel, desel, sel, desel) ++ // ON
        List(closed, opened, closed, opened, closed, sel, desel, sel, desel, sel, desel) // DEFAULT
      assert(flagLines == "--- Checking docallback off" :: expectFlag.map(root), s"line 198 $flagLines")
      assert(t.root.exists(r => r.isOpen && !r.isSelected), "line 199")

      // ---- Show Pathname
      only()
      assert(says(answering(close)(Find.press(T.showpathnameButton)).head, "No item was selected"), "line 203")
      only("Bbb/child-01/111")
      val path = answering(close)(Find.press(T.showpathnameButton)).head
      assert(says(path, "Pathname for '111' is: \"ROOT/Bbb/child-01/111\""), s"line 206 $path")

      // ---- show_item(): Show, Top, Mid, Bot
      t.open("500 Items", false)
      val i50 = item("500 Items/item 0050")
      only("500 Items/item 0050")
      turns(3)
      assert(!t.displayed(i50), "line 213")
      Find.press(Find.labelled[Button]("Top")); turns(3)
      assert(i50.y == t.y && t.displayed(i50), s"line 215 ${i50.y}")
      Find.press(Find.labelled[Button]("Bot")); turns(3)
      val botY = i50.y
      assert(botY > t.y + t.h / 2 && botY + i50.h <= t.y + t.h && t.displayed(i50), s"line 218 $botY")
      Find.press(Find.labelled[Button]("Mid")); turns(3)
      val tih = botY - t.y + i50.h // show_item_bottom: offset _tih - h()
      assert(i50.y - t.y == tih / 2 - i50.h / 2, s"line 221 ${i50.y}")
      val v = t.vposition
      Find.press(Find.labelled[Button]("Show")); turns(3)
      assert(t.vposition == v, "line 224: Show leaves a displayed item")
      t.vposition = 0; turns(3)
      Find.press(Find.labelled[Button]("Show")); turns(3)
      assert(i50.y == t.y, "line 227: Show scrolls a hidden item to the top")
      only()
      Find.press(Find.labelled[Button]("Top")); turns(3)
      assert(t.root.exists(_.y == t.y), "line 230: no selection: the first item, the root")

      // ---- Open All, Close All, Insert Above, Rebuild Tree
      Find.press(T.closeallButton)
      assert(t.items.filter(_.hasChildren).forall(i => i.isRoot || i.isClose) && t.root.exists(_.isOpen), "line 234")
      Find.press(T.openallButton)
      assert(t.items.filter(_.hasChildren).forall(_.isOpen), "line 236")
      only("Bbb/child-01/111", "Aaa")
      Find.press(T.insertaboveButton)
      assert(labels(item("Bbb/child-01")) == List("AaaAaa", "BbbBbb", "CccCcc", "111", "222", "333"), "line 239")
      assert(top.take(4) == List("AaaAaa", "BbbBbb", "CccCcc", "Aaa"), s"line 240 $top")
      newLines()
      Find.press(T.rebuildtreeButton)
      assert(top == defaultTop && labels(item("Bbb/child-01")) == List("111", "222", "333"), "line 243")
      assert(item("Bbb/child-02").widget.exists(_ == T.in) && item("Bbb/child-03").widget.exists(_ == T.but), "line 244: the same widgets")
      assert(item("Bbb/child-04").widget.exists(_ == T.grp) && item("500 Items").isClose, "line 245")
      lines(List(cb("500 Items", "closed", 1)), "line 246: changed() is still set by only()'s selecting without a callback")

      // ---- Selected Items: selecting
      only()
      Find.press(T.bbbselectToggle)
      assert(selected == List("Bbb") && newLines() == List(cb("Bbb", "selected", 1)), "line 251")
      Find.press(T.showselectedButton)
      lines(List("--- SELECTED ITEMS", "Bbb"), "line 253")
      Find.press(T.bbbselect2Toggle)
      val bbbAll = List("Bbb", "child-01", "111", "222", "333", "child-02", "child-03", "child-04")
      assert(selected == bbbAll && newLines() == bbbAll.tail.map(cb(_, "selected", 1)), "line 256")
      Find.press(T.nextselectedButton)
      assert(newLines() == List("--- TEST next_selected():", "// Walk down the tree (forwards)") ++
        bbbAll.map("Selected item: " + _) ++ List("// Walk up the tree (backwards)") ++
        bbbAll.reverse.map("Selected item: " + _), "line 260")
      Find.press(T.bbbselect2Toggle)
      assert(selected.isEmpty && newLines() == bbbAll.map(cb(_, "deselected", 1)), "line 262")
      Find.press(T.bbbselectToggle) // off: Bbb is already deselected
      assert(newLines().isEmpty, "line 264")
      Find.press(T.bbbchild02selectToggle)
      assert(selected == List("child-02") && newLines() == List(cb("child-02", "selected", 1)), "line 266")
      Find.press(T.bbbchild02selectToggle)
      assert(selected.isEmpty && newLines() == List(cb("child-02", "deselected", 1)), "line 268")
      Find.press(T.rootselectToggle)
      assert(selected == List("ROOT") && newLines() == List(cb("ROOT", "selected", 1)), "line 270")
      // (more lines than the terminal keeps: counted by the program's counter)
      T.cbCounter = 0
      Find.press(T.rootselect2Toggle)
      assert(t.items.forall(_.isSelected) && T.cbCounter == t.items.size - 1, s"line 274 ${T.cbCounter}")
      T.cbCounter = 0
      Find.press(T.rootselect2Toggle)
      assert(selected.isEmpty && T.cbCounter == t.items.size, s"line 277 ${T.cbCounter}")
      newLines()
      Find.press(T.rootselectToggle) // off: already deselected
      Find.press(T.selectallButton)
      assert(t.items.forall(_.isSelected), "line 281")
      Find.press(T.deselectallButton)
      assert(selected.isEmpty && newLines().isEmpty, "line 283: Select All and Deselect All run no callback")

      // ---- Swap Selected
      only("Aaa")
      assert(says(answering(close)(Find.press(T.swapselectedButton)).head, "Too few items selected. (you must select two)"), "line 287")
      only("Aaa", "Ccc", "Ddd")
      assert(says(answering(close)(Find.press(T.swapselectedButton)).head, "Too many items selected. (must select only two)"), "line 289")
      only("Aaa", "Bbb/child-01/111")
      assert(says(answering(close)(Find.press(T.swapselectedButton)).head, "The two selected items must be siblings"), "line 291")
      only("Aaa", "Ccc")
      answering()(Find.press(T.swapselectedButton))
      assert(top.take(4) == List("Ccc", "Bbb", "Aaa", "Ddd"), s"line 294 $top")

      // ---- Remove Selected
      only("Ddd", "Bbb/child-01")
      Find.press(T.clearselectedButton)
      assert(!top.contains("Ddd") && labels(item("Bbb")) == List("child-02", "child-03", "child-04"), "line 299")
      assert(t.findItem("Bbb/child-01/111").isEmpty, "line 300")

      // ---- Deactivate Items, Deactivate Tree, Bold Font
      only()
      Find.press(T.deactivateItemsToggle)
      assert(t.items.forall(!_.isActive), "line 305: none selected: all")
      Find.press(T.deactivateItemsToggle)
      assert(t.items.forall(_.isActive), "line 307")
      only("Aaa")
      Find.press(T.deactivateItemsToggle)
      assert(t.items.filterNot(_.isActive).map(_.label).toList == List("Aaa"), "line 310")
      Find.press(T.deactivateItemsToggle)
      Find.press(T.deactivateTreeToggle)
      assert(!t.active, "line 313")
      Find.press(T.deactivateTreeToggle)
      assert(t.active, "line 315")
      Find.press(T.boldToggle)
      assert(item("Aaa").labelFont == Font.HelveticaBold && item("Ccc").labelFont == Font.Helvetica, "line 317")
      Find.press(T.boldToggle)
      assert(item("Aaa").labelFont == Font.Helvetica, "line 319")

      // ---- the selected items' font and size
      only()
      pick(T.selectedLabelfontChoice, "Courier")
      assert(t.items.forall(_.labelFont == Font.Courier), "line 324")
      only("Aaa")
      pick(T.selectedLabelfontChoice, "Times Bold")
      assert(item("Aaa").labelFont == Font.TimesBold && item("Ccc").labelFont == Font.Courier, "line 327")
      slide(T.selectedLabelsizeSlider, 20)
      assert(item("Aaa").labelSize == 20 && item("Ccc").labelSize == 14, "line 329")
      only()
      slide(T.selectedLabelsizeSlider, 14)
      assert(t.items.forall(_.labelSize == 14), "line 332")

      // ---- the selected items' colors, through the color chooser
      only("Aaa")
      val fg = answering(chooseColor(10, 20, 30))(Find.press(T.allLabelfgcolorButton))
      assert(fg.head._1 == "Choose Color" && chooserStart == t.itemLabelFgColor.toRgb, s"line 337 $fg $chooserStart")
      val c1 = Color.rgb(10, 20, 30)
      assert(item("Aaa").labelFgColor == c1 && T.allLabelfgcolorButton.color == c1, "line 339")
      assert(item("Ccc").labelFgColor == t.itemLabelFgColor, "line 340")
      answering(chooseColor(1, 2, 3))(Find.press(T.allLabelfgcolorButton))
      assert(chooserStart == (10, 20, 30), "line 342: starts at the selected item's color")
      answering(cancel)(Find.press(T.allLabelfgcolorButton))
      assert(item("Aaa").labelFgColor == Color.rgb(1, 2, 3), "line 344: Cancel changes nothing")
      only()
      answering(chooseColor(40, 50, 60))(Find.press(T.allLabelbgcolorButton))
      assert(chooserStart == (255, 255, 255), s"line 347: transparent 0xffffffff reads as white $chooserStart")
      assert(t.items.forall(_.labelBgColor == Color.rgb(40, 50, 60)), "line 348")

      // ---- Tree Fonts + Colors
      answering(chooseColor(200, 0, 0))(Find.press(T.labelcolorButton))
      assert(t.labelColor == Color.rgb(200, 0, 0) && T.labelcolorButton.color == t.labelColor, "line 352")
      answering(chooseColor(0, 0, 200))(Find.press(T.colorButton))
      assert(chooserStart == Color(55).toRgb && t.color == Color.rgb(0, 0, 200), "line 354")
      assert(T.colorButton.color == t.color && T.allLabelbgcolorButton.color == t.itemLabelBgColor, "line 355: the chips updated")
      answering(chooseColor(0, 200, 0))(Find.press(T.selectionColorButton))
      assert(t.selectionColor == Color.rgb(0, 200, 0) && T.selectionColorButton.color == t.selectionColor, "line 357")
      answering(chooseColor(5, 6, 7))(Find.press(T.itemLabelfgcolorButton))
      assert(t.itemLabelFgColor == Color.rgb(5, 6, 7) && T.itemLabelfgcolorButton.color == t.itemLabelFgColor, "line 359")
      answering(chooseColor(8, 9, 10))(Find.press(T.itemLabelbgcolorButton))
      assert(t.itemLabelBgColor == Color.rgb(8, 9, 10) && T.itemLabelbgcolorButton.color == t.itemLabelBgColor, "line 361")
      answering(cancel)(Find.press(T.colorButton))
      assert(t.color == Color.rgb(0, 0, 200), "line 363")
      Find.press(T.xItemLabelbgcolorButton)
      assert(t.itemLabelBgColor == Color(0xffffffff) && T.itemLabelbgcolorButton.color == Color(0xffffffff), "line 365")
      assert(T.allLabelfgcolorButton.color == t.itemLabelFgColor, "line 366: X updates the chips")
      pick(T.labelfontChoice, "Times")
      assert(t.labelFont == Font.Times, "line 368")
      slide(T.labelsizeSlider, 20)
      assert(t.labelSize == 20, "line 370")
      pick(T.itemLabelfontChoice, "Courier Bold")
      assert(t.itemLabelFont == Font.CourierBold, "line 372")
      slide(T.itemLabelsizeSlider, 16)
      assert(t.itemLabelSize == 16, "line 374")
      slide(T.treeScrollbarSizeSlider, 20)
      assert(t.scrollbarSize == 20, "line 376")
      slide(T.scrollbarSizeSlider, 25)
      assert(App.scrollbarSize == 25, "line 378")

      // ---- Tree Globals
      for (s, get) <- List[(ValueSlider, () => Int)](T.margintopSlider -> (() => t.marginTop),
          T.marginleftSlider -> (() => t.marginLeft), T.marginbottomSlider -> (() => t.marginBottom),
          T.linespacingSlider -> (() => t.lineSpacing), T.usericonmarginleftSlider -> (() => t.userIconMarginLeft),
          T.labelmarginleftSlider -> (() => t.labelMarginLeft), T.widgetmarginleftSlider -> (() => t.widgetMarginLeft),
          T.openchildMarginbottomSlider -> (() => t.openChildMarginBottom), T.connectorwidthSlider -> (() => t.connectorWidth)) do
        slide(s, 7)
        assert(get() == 7, s"line 387 ${s.label}")
      pick(T.collapseiconsChooser, "Off")
      assert(!t.showCollapse, "line 389")
      pick(T.collapseiconsChooser, "Custom")
      assert(t.showCollapse && t.openIcon.exists(i => (i.w, i.h) == (11, 11)) && t.closeIcon.exists(i => (i.w, i.h) == (11, 11)), "line 391")
      // pixel (5, 3): black in the open icon (its '+' or its triangle), not in the close icon
      assert(t.openIcon.map(rgba(_, 5, 3)).contains((0, 0, 0, 255)), "line 393")
      assert(t.closeIcon.exists(i => rgba(i, 5, 3) != (0, 0, 0, 255)), "line 394")
      pick(T.collapseiconsChooser, "Off")
      pick(T.collapseiconsChooser, "Default")
      assert(t.showCollapse, "line 397")
      for (l, s) <- List("None" -> TreeConnectorStyle.None, "Dotted" -> TreeConnectorStyle.Dotted, "Solid" -> TreeConnectorStyle.Solid) do
        pick(T.connectorstyleChooser, l)
        assert(t.connectorStyle == s, s"line 400 $l")
      for (l, s) <- List("None" -> TreeSelect.None, "Single" -> TreeSelect.Single,
          "Single + drag" -> TreeSelect.SingleDraggable, "Multi" -> TreeSelect.Multi) do
        pick(T.selectmodeChooser, l)
        assert(t.selectMode == s, s"line 404 $l")
      pick(T.reselectmodeChooser, "Selectable Once")
      assert(t.itemReselectMode == TreeItemReselectMode.Once, "line 406")
      pick(T.reselectmodeChooser, "Selectable Always")
      assert(t.itemReselectMode == TreeItemReselectMode.Always, "line 408")
      // the original's "When" items and callback don't match (FINDINGS §12)
      pick(T.whenmodeChooser, "Changed")
      assert(t.when == CallbackTrigger.Release, "line 411")
      pick(T.whenmodeChooser, "Never")
      assert(t.when == CallbackTrigger.Never, "line 413")
      pick(T.whenmodeChooser, "Released")
      assert(t.when == CallbackTrigger.Changed, "line 415")
      Find.press(T.usericonRadio)
      assert(t.items.forall(_.userIcon.isEmpty), "line 417")
      Find.press(T.usericonRadio)
      assert(t.items.forall(_.userIcon.isDefined), "line 419")
      Find.press(T.showrootRadio)
      assert(!t.showRoot, "line 421")
      Find.press(T.showrootRadio)
      assert(t.showRoot, "line 423")
      Find.press(T.visiblefocusCheckbox)
      assert(!t.visibleFocus, "line 425")
      Find.press(T.visiblefocusCheckbox)
      assert(t.visibleFocus, "line 427")
      Find.press(T.globalvisiblefocusCheckbox)
      assert(!App.visibleFocus, "line 429")
      Find.press(T.globalvisiblefocusCheckbox)
      assert(App.visibleFocus, "line 431")
      Find.press(T.labelandwidgetRadio)
      assert(t.itemDrawMode == TreeItemDrawMode.LabelAndWidget, "line 433")
      Find.press(T.itemheightfromwidgetRadio)
      assert(t.itemDrawMode.code == 3, "line 435")
      Find.press(T.labelandwidgetRadio)
      assert(t.itemDrawMode == TreeItemDrawMode.HeightFromWidget, "line 437")

      // ---- the buttons in the tree: taller with "Item h() from widget"
      Find.press(T.rebuildtreeButton); turns(3); newLines()
      def taller(h: Int) = if h + 10 > 50 then 20 else h + 10
      val h0 = T.but.h
      Find.press(T.but); turns(3)
      assert(T.but.h == taller(h0) && item("Bbb/child-03").h == T.but.h, s"line 444 ${T.but.h}")
      lines(List(s"'ccc button' button pushed (height=${taller(h0)})"), "line 445")
      val d1 = T.grp.children.collectFirst { case b: Button if b.label == "D1" => b }.get
      val g0 = T.grp.h
      Find.press(d1); turns(3)
      assert(T.grp.h == taller(g0) && d1.h > 15 && T.grp.children.forall(_.h == d1.h), s"line 449: the group grows (${T.grp.h}) and its buttons")
      lines(List(s"'D1' button pushed (height=${taller(g0)})"), "line 450")
      Find.press(T.itemheightfromwidgetRadio); turns(3)
      val hi = item("Bbb/child-03").h // the items' own height (their label size, 16 here)
      assert(t.itemDrawMode == TreeItemDrawMode.Default && T.but.h == hi && hi != taller(h0), s"line 453: back to the item's height ${T.but.h}")
      Find.press(T.but); turns(3)
      assert(T.but.h == hi, "line 455: the tree sets it back")
      lines(List(s"'ccc button' button pushed (height=${taller(hi)})"), "line 456")

      // ---- Add 20,000, Clear All, Root Show Self
      only("500 Items/item 0010")
      val five2 = item("500 Items")
      Find.press(T.add20kButton)
      assert(five2.childCount == 20500 && labels(five2)(500) == "Item #501" && labels(five2).last == "Item #20500", "line 462")
      assert(T.add20kItemId == 20501, "line 463")
      only()
      Find.press(T.add20kButton)
      assert(five2.childCount == 20500 && T.add20kItemId == 20501, "line 466: nothing selected: nothing added")
      Find.press(T.clearallButton)
      assert(t.root.isEmpty && t.items.isEmpty, "line 468")
      t.doCallback()
      val noItem = newLines()
      assert(noItem.size == 1 && noItem.head.startsWith("TREE CALLBACK: reason=") &&
        noItem.head.endsWith("item=(no item -- probably multiple items were changed at once)"), s"line 472 $noItem")
      Find.press(T.rebuildtreeButton)
      assert(top == defaultTop, "line 474")
      Find.press(T.testrootshowselfButton)
      lines(List(cb("500 Items", "closed", 0), "--- Show Tree"), "line 476")

      // ---- Test Suggestions
      Find.press(T.testsuggsButton)
      val help = T.helpwin
      assert(help != null && help.shown && help.label == "Test Suggestions" && (help.w, help.h) == (600, 600), "line 481")
      assert(help.parent.isEmpty && T.helpbuff.text == T.helpmsg && T.helpmsg.endsWith("to the button.\n"), "line 482")
      assert(T.helpmsg.linesIterator.size == 68 && geom(T.helpdisp) == (0, 0, 600, 600), "line 483")
      assert(T.helpdisp.textFont == Font.Courier && T.helpdisp.textSize == 12, "line 484")
      help.hide()
      Find.press(T.testsuggsButton)
      assert(T.helpwin eq help, "line 487: the same window again")
      help.hide()

      // ---- resizing: the tree grows; the controls move and don't
      win.resize(win.x, win.y, 1145, 830); turns(3)
      assert(geom(t) == (15, 22, 420, 639) && geom(T.tty) == (16, 671, 1114, 149), s"line 492 ${geom(t)} ${geom(T.tty)}")
      assert(geom(panel("Tree Globals").parent.get) == (450, 5, 681, 656), "line 493")
      assert(geom(panel("Tree Globals")) == (450, 23, 330, 389) && geom(T.testsuggsButton) == (1035, 545, 95, 16), "line 494")
      assert(geom(T.resizerBox) == (0, 307, 15, 17), s"line 495 ${geom(T.resizerBox)}")
      win.resize(win.x, win.y, 1045, 730); turns(3)
      assert(geom(t) == (15, 22, 320, 539) && geom(T.tty) == (16, 571, 1014, 149), "line 497")

      // ---- back to the startup state, for the screenshot
      val (lc, ifg, lf, ls, ilf, ils, mt, ml, mb, lsp, uim, lml, wml, ocm, cw, cs, sbs) = start
      t.labelColor = lc; t.color = Color(55); t.selectionColor = Color(15); t.itemLabelFgColor = ifg
      t.labelFont = lf; t.labelSize = ls; t.itemLabelFont = ilf; t.itemLabelSize = ils
      for (s, v) <- List(T.margintopSlider -> mt, T.marginleftSlider -> ml, T.marginbottomSlider -> mb,
          T.linespacingSlider -> lsp, T.usericonmarginleftSlider -> uim, T.labelmarginleftSlider -> lml,
          T.widgetmarginleftSlider -> wml, T.openchildMarginbottomSlider -> ocm, T.connectorwidthSlider -> cw,
          T.labelsizeSlider -> ls, T.itemLabelsizeSlider -> ils, T.treeScrollbarSizeSlider -> 0, T.scrollbarSizeSlider -> sbs) do
        slide(s, v)
      T.labelfontChoice.value = lf.code; T.itemLabelfontChoice.value = ilf.code; T.selectedLabelfontChoice.value = ilf.code
      T.connectorstyleChooser.value = cs.code; T.connectorstyleChooser.doCallback()
      T.collapseiconsChooser.value = 0 // its custom icons stay (cfltk can't set openicon(0))
      T.whenmodeChooser.value = 0
      T.updateColorChips()
      T.tty.clearScreenHome(false); T.tty.clearHistory()
      Find.press(T.rebuildtreeButton)
      t.vposition = 0; t.hposition = 0
      turns(5)
      assert(top == defaultTop && t.color == Color(55) && App.scrollbarSize == sbs && T.tty.text().trim == cb("500 Items", "closed", 0), "line 517")
    finally closer.cancel()
