// Ported from FLTK `test/tree.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tree.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import fltk.*

/** FLTK test/tree.fl: an Fl_Tree with widgets in some items, sorted and long
  * branches and 500 items, beside controls for nearly everything Fl_Tree and
  * Fl_Tree_Item can set: margins, icons, connectors, selection and callback
  * modes, fonts, colors, scrollbar sizes, and operations on the selected
  * items. The tree's callback and some buttons print to the terminal below.
  *
  * Deviations, all from what cfltk binds:
  *  - no "Load Database..." button: cfltk has no `Fl_Tree::load` (FINDINGS §9),
  *    and the button would read a file the user picks;
  *  - user icons have no deactivated copies (`Fl_Tree_Item::userdeicon` isn't
  *    in cfltk, §9), so a deactivated item's icon is drawn as is;
  *  - "Default" collapse icons only turn the [+]/[-] buttons on: cfltk can't
  *    set `openicon(0)`/`closeicon(0)` back to FLTK's own (§9), so after
  *    "Custom" the custom icons stay;
  *  - Fl_Tree's `open`, `close`, `select` and `deselect` of an item are bound
  *    by path only: the port passes the item's path from the root (see
  *    [[pathOf]]). `close` always runs the callback in cfltk (FINDINGS 7.3),
  *    so "Test Callback Flag" reports its two "OFF" close tests as failed;
  *  - "Show Pathname" can't tell a path too long for cfltk's buffer (-2)
  *    from an item not found (-1): it says -1 for both;
  *  - the window is shown without the command line (the original passes argv
  *    to `show`).
  */
object Tree:
  /** Global callback event counter. */
  var cbCounter = 0
  /** The tree's `user_data`, printed by its callback. */
  val TreeUserData = 1234L

  var window: DoubleWindow = null
  var tree: fltk.Tree = null
  var tty: Terminal = null

  var margintopSlider, marginleftSlider, marginbottomSlider, linespacingSlider: ValueSlider = null
  var usericonmarginleftSlider, labelmarginleftSlider, widgetmarginleftSlider: ValueSlider = null
  var openchildMarginbottomSlider, connectorwidthSlider: ValueSlider = null
  var collapseiconsChooser, connectorstyleChooser, selectmodeChooser: Choice = null
  var reselectmodeChooser, whenmodeChooser: Choice = null
  var usericonRadio, showrootRadio, visiblefocusCheckbox: CheckButton = null
  var labelandwidgetRadio, itemheightfromwidgetRadio, globalvisiblefocusCheckbox: CheckButton = null
  var showitemBox: Group = null
  var openallButton, insertaboveButton, rebuildtreeButton, showpathnameButton: Button = null
  var closeallButton, clearallButton, testcallbackflagButton, testrootshowselfButton: Button = null
  var add20kButton: Button = null
  var selectedLabelfontChoice: Choice = null
  var selectedLabelsizeSlider: ValueSlider = null
  var allLabelfgcolorButton, allLabelbgcolorButton: Button = null
  var deactivateItemsToggle, deactivateTreeToggle, boldToggle: LightButton = null
  var showselectedButton, clearselectedButton, swapselectedButton: Button = null
  var selectallButton, deselectallButton, nextselectedButton: Button = null
  var bbbselectToggle, bbbselect2Toggle, bbbchild02selectToggle: LightButton = null
  var rootselectToggle, rootselect2Toggle: LightButton = null
  var labelfontChoice, itemLabelfontChoice: Choice = null
  var labelsizeSlider, itemLabelsizeSlider: ValueSlider = null
  var labelcolorButton, colorButton, selectionColorButton: Button = null
  var itemLabelfgcolorButton, itemLabelbgcolorButton, xItemLabelbgcolorButton: Button = null
  var treeScrollbarSizeSlider, scrollbarSizeSlider: ValueSlider = null
  var testsuggsButton: Button = null
  var resizerBox: Frame = null

  /** Return an Fl_Tree_Reason as a text string name. */
  def reasonAsName(reason: TreeReason): String =
    if reason == TreeReason.None then "none"
    else if reason == TreeReason.Selected then "selected"
    else if reason == TreeReason.Deselected then "deselected"
    else if reason == TreeReason.Opened then "opened"
    else if reason == TreeReason.Closed then "closed"
    else if reason == TreeReason.Dragged then "dragged"
    else if reason == TreeReason.Reselected then "reselected"
    else "???"

  /** The path `Fl_Tree::find_item` finds `item` by: its labels from the root
    * down, the root's included (it matches whether or not the root is shown),
    * with '/' and '\' in labels escaped as `item_pathname` does. cfltk binds
    * Fl_Tree's open/close/select/deselect of an item by path only; FLTK's path
    * versions find the item and call the item versions, so this is the same
    * call while the labels along the path are unique (true of every item the
    * program passes: the root, and items it found by path).
    */
  def pathOf(item: TreeItem): String =
    def esc(s: String) = s.flatMap(c => if c == '/' || c == '\\' then s"\\$c" else c.toString)
    Iterator.iterate(Option(item))(_.flatMap(_.parent)).takeWhile(_.isDefined).flatten
      .map(i => esc(i.label)).toList.reverse.mkString("/")
  def openItem(item: TreeItem, doCallback: Boolean = true): Unit = tree.open(pathOf(item), doCallback)
  /** cfltk runs the callback whatever `doCallback` is (FINDINGS 7.3). */
  def closeItem(item: TreeItem, doCallback: Boolean = true): Unit = tree.close(pathOf(item))
  def selectItem(item: TreeItem, doCallback: Boolean = true): Unit = tree.select(pathOf(item), doCallback)
  def deselectItem(item: TreeItem, doCallback: Boolean = true): Unit = tree.deselect(pathOf(item), doCallback)

  /** Every item, as `for (item = tree->first(); item; item = tree->next(item))`. */
  def allItems: Iterator[TreeItem] = Iterator.iterate(tree.first)(_.flatMap(tree.next)).takeWhile(_.isDefined).flatten

  /** `Button_CB`: each push changes height so we can test 'Item h() from widget'.
    * Cycle through larger sizes until 50, then wrap to normal size.
    *
    * In the case of 'ccc button', it is the child widget, so change its size.
    * In the case of the 'D1' and 'D2' buttons, the parent's Fl_Group is the
    * child, so change the size of that instead.
    */
  def buttonCb(w: Widget): Unit =
    val cw: Widget = if w.label == "ccc button" then w else w.parent.get
    var height = cw.h
    height += 10
    if height > 50 then height = 20
    cw.resize(cw.x, cw.y, cw.w, height)
    tree.redraw() // adjusted height
    tty.append(s"'${w.label}' button pushed (height=$height)\n")

  private lazy val folderPixmap = Pixmap(Seq(
    "11 11 3 1",
    ".  c None",
    "x  c #d8d833",
    "@  c #808011",
    "...........",
    ".....@@@@..",
    "....@xxxx@.",
    "@@@@@xxxx@@",
    "@xxxxxxxxx@",
    "@xxxxxxxxx@",
    "@xxxxxxxxx@",
    "@xxxxxxxxx@",
    "@xxxxxxxxx@",
    "@xxxxxxxxx@",
    "@@@@@@@@@@@"))
  private lazy val documentPixmap = Pixmap(Seq(
    "11 11 3 1",
    ".  c None",
    "x  c #d8d8f8",
    "@  c #202060",
    ".@@@@@@@@@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@xxxxxxx@.",
    ".@@@@@@@@@."))

  /** Assign user icons to the items (without deactivated copies: see the deviations). */
  def assignUserIcons(): Unit =
    for item <- Iterator.iterate(tree.first)(_.flatMap(_.next)).takeWhile(_.isDefined).flatten do
      if usericonRadio.value then
        // Assign custom icons
        if item.hasChildren then item.setUserIcon(Some(folderPixmap))
        else item.setUserIcon(Some(documentPixmap))
      else
        // Don't assign custom icons
        item.setUserIcon(None)
    tree.redraw()

  // RebuildTree()'s widgets, made once at program startup
  var in: Input = null
  var but: Button = null
  var grp: Group = null

  /** Rebuild the 'example tree' from scratch. */
  def rebuildTree(): Unit =
    // REBUILD THE TREE TO MAKE CURRENT "DEFAULT" PREFS TAKE EFFECT
    tree.clear()
    tree.add("Aaa")
    tree.add("Bbb")
    tree.add("Ccc")
    tree.add("Ddd")
    tree.add("Bbb/child-01")
    tree.add("Bbb/child-01/111")
    tree.add("Bbb/child-01/222")
    tree.add("Bbb/child-01/333")
    tree.add("Bbb/child-02")
    tree.add("Bbb/child-03")
    tree.add("Bbb/child-04")

    // Assign an FLTK input widget to one of the items with a label() of its own (STR#2832)
    for i <- tree.findItem("Bbb/child-02") do
      if in == null then // only do this once at program startup
        tree.begin()
        in = Input(1, 1, 100, 1, "Fl_Input test") // we control w() only
        in.labelSize = 10
        in.textSize = 10
        in.align = Align.Right // show label to the right of the widget
        in.tooltip = "Fl_Input inside tree.\n" +
          "The widget's label 'Fl_Input test' should appear to the widget's right."
      in.show()
      i.widget = Some(in)
      tree.end()

    // Assign an FLTK widget to one of the items
    for i <- tree.findItem("Bbb/child-03") do
      if but == null then // only do this once at program startup
        tree.begin()
        but = Button(1, 1, 140, 1, "ccc button") // we control w() only
        but.labelSize = 10
        but.setCallback(buttonCb)
        but.tooltip = "Button inside tree.\n" +
          "If 'Item h() from widget' enabled, " +
          "pressing button enlarges it."
      but.show()
      i.widget = Some(but)
      tree.end()

    // Assign an FLTK group to one of the items with widgets
    val tipmsg = "A group of two buttons inside the tree.\n" +
      "If 'Item h() from widget' enabled, " +
      "pressing either button enlarges the group " +
      "and both buttons together."
    for i <- tree.findItem("Bbb/child-04") do
      if grp == null then // only do this once at program startup
        tree.begin()
        grp = Group(100, 100, 140, 18) // build group.. tree handles position
        grp.color = Color.White
        grp.begin()
        val abut = Button(grp.x + 0, grp.y + 2, 65, 15, "D1")
        abut.labelSize = 10
        abut.setCallback(buttonCb)
        abut.tooltip = tipmsg
        val bbut = Button(grp.x + 75, grp.y + 2, 65, 15, "D2")
        bbut.labelSize = 10
        bbut.setCallback(buttonCb)
        bbut.tooltip = tipmsg
        grp.end()
        grp.makeResizable(true)
        tree.end()
      grp.show()
      i.widget = Some(grp)

    // Add an 'Ascending' node, and create it sorted
    tree.sortOrder = TreeSort.None
    tree.add("Ascending").foreach(_.close())
    tree.sortOrder = TreeSort.Ascending
    for l <- List("Zzz", "Xxx", "Aaa", "Bbb", "Yyy", "Ccc") do tree.add(s"Ascending/$l")

    // Add a 'Descending' node, and create it sorted
    tree.sortOrder = TreeSort.None
    tree.add("Descending").foreach(_.close())
    tree.sortOrder = TreeSort.Descending
    for l <- List("Zzz", "Xxx", "Aaa", "Bbb", "Yyy", "Ccc") do tree.add(s"Descending/$l")

    // Add a long line to trigger horiz scrollbar
    tree.sortOrder = TreeSort.None
    tree.add("Long Line").foreach(_.close())
    tree.add("Long Line/The quick brown fox jumped over the lazy dog. 0123456789")
    tree.add("Long Line/Longer Line").foreach(_.close())
    tree.add("Long Line/Longer Line/The quick brown fox jumped over the lazy dog. ---------------- 0123456789")

    // Add 500 items in numerical order
    for t <- 0 until 500 do tree.add("500 Items/item %04d".format(t + 1))
    tree.close("500 Items") // close the 500 items by default

    assignUserIcons()

    tree.redraw()
    Group.current = None

  /** Prompt the user to change the specified color: the new color, or None
    * if they hit 'Cancel'.
    */
  def editColor(c: Color): Option[Color] =
    // Get the current color, and bring up a color chooser to edit it
    // (-1: the chooser's mode stays as it was, fl_color_chooser's default)
    Dialog.colorChooser("Choose Color", ColorMode(-1), c.toRgb).map((r, g, b) => Color.rgb(r, g, b))

  /** Updates the color chips with current colors from widget. */
  def updateColorChips(): Unit =
    colorButton.color = tree.color
    labelcolorButton.color = tree.labelColor
    selectionColorButton.color = tree.selectionColor

    itemLabelfgcolorButton.color = tree.itemLabelFgColor
    itemLabelbgcolorButton.color = tree.itemLabelBgColor

    allLabelfgcolorButton.color = tree.itemLabelFgColor // use default
    allLabelbgcolorButton.color = tree.itemLabelBgColor // use default

    window.redraw()

  /** Get the current 'margin bottom' size. */
  def getTreeMarginBottom: Int = tree.marginBottom
  /** Get the current 'widget margin left' size. */
  def getTreeWidgetMarginLeft: Int = tree.widgetMarginLeft

  /** Return the selected item's fg color. */
  def getSelectedItemFGColor: Color =
    allItems.find(_.isSelected).map(_.labelFgColor)
      .getOrElse(tree.itemLabelFgColor) // No items selected? Use default
  /** Return the selected item's bg color. */
  def getSelectedItemBGColor: Color =
    allItems.find(_.isSelected).map(_.labelBgColor)
      .getOrElse(tree.itemLabelBgColor) // No items selected? Use default

  /** The selected items, or every item if none is selected. */
  private def selectedOrAll(f: TreeItem => Unit): Unit =
    var count = 0
    for item <- allItems do
      if item.isSelected then { f(item); count += 1 }
    if count == 0 then allItems.foreach(f)

  val fontNames = List("Helvetica", "Helvetica Bold", "Helvetica Italic", "Helvetica Bold Italic",
    "Courier", "Courier Bold", "Courier Italic", "Courier Bold Italic", "Times", "Times Bold",
    "Times Italic", "Times Bold Italic", "Symbol", "Screen", "Screen bold", "Zapf Dingbats")

  private def choice(x: Int, y: Int, w: Int, label: String, tooltip: String, labelSize: Int, textSize: Int,
      items: List[String]): Choice =
    val c = Choice(x, y, w, 21, label)
    c.tooltip = tooltip
    c.downBox = BoxType.BorderBox
    c.labelSize = labelSize
    c.textSize = textSize
    for i <- items do c.addItem(i)
    for i <- items.indices do c.at(i).foreach(_.labelSize = 12)
    c.value = 0 // FLUID's static menu starts at its first item
    c

  private def slider(x: Int, y: Int, w: Int, label: String, tooltip: String, labelSize: Int, textSize: Int): ValueSlider =
    val s = ValueSlider(x, y, w, 16, label).withType(SliderType.Horizontal.code)
    s.tooltip = tooltip
    s.color = Color(46)
    s.selectionColor = Color(1)
    s.labelSize = labelSize
    s.align = Align.Left
    s.textSize = textSize
    s

  private def check(x: Int, y: Int, label: String, tooltip: String): CheckButton =
    val b = CheckButton(x, y, 20, 16, label)
    b.tooltip = tooltip
    b.downBox = BoxType.DownBox
    b.labelSize = 11
    b.align = Align(7)
    b

  private def button(x: Int, y: Int, w: Int, h: Int, label: String, tooltip: String, labelSize: Int): Button =
    val b = Button(x, y, w, h, label)
    b.tooltip = tooltip
    b.labelSize = labelSize
    b

  private def light(x: Int, y: Int, w: Int, label: String, tooltip: String): LightButton =
    val b = LightButton(x, y, w, 16, label)
    b.tooltip = tooltip
    b.selectionColor = Color(1)
    b.labelSize = 9
    b

  private def chip(x: Int, y: Int, label: String, tooltip: String, labelSize: Int): Button =
    val b = Button(x, y, 16, 16, label)
    b.tooltip = tooltip
    b.box = BoxType.DownBox
    b.labelSize = labelSize
    b.align = Align(7)
    b

  private def panel(x: Int, y: Int, w: Int, h: Int, label: String, tooltip: String): Group =
    val g = Group(x, y, w, h, label)
    g.tooltip = tooltip
    g.box = BoxType.GtkDownBox
    g.color = Color(47)
    g.labelSize = 12
    g

  private val isApple = System.getProperty("os.name", "").startsWith("Mac")
  private lazy val openPixmap = Pixmap(
    if isApple then Seq(
      "11 11 3 1",
      ".    c #fefefe",
      "#   c #444444",
      "@    c #000000",
      "###########",
      "#.........#",
      "#.........#",
      "#....@....#",
      "#....@....#",
      "#..@@@@@..#",
      "#....@....#",
      "#....@....#",
      "#.........#",
      "#.........#",
      "###########")
    else Seq(
      "11 11 2 1",
      ".  c None",
      "@  c #000000",
      "...........",
      "....@......",
      "....@@.....",
      "....@@@....",
      "....@@@@...",
      "....@@@@@..",
      "....@@@@...",
      "....@@@....",
      "....@@.....",
      "....@......",
      "..........."))
  private lazy val closePixmap = Pixmap(
    if isApple then Seq(
      "11 11 3 1",
      ".    c #fefefe",
      "#   c #444444",
      "@    c #000000",
      "###########",
      "#.........#",
      "#.........#",
      "#.........#",
      "#.........#",
      "#..@@@@@..#",
      "#.........#",
      "#.........#",
      "#.........#",
      "#.........#",
      "###########")
    else Seq(
      "11 11 2 1",
      ".  c None",
      "@  c #000000",
      "...........",
      "...........",
      "...........",
      "...........",
      ".@@@@@@@@@.",
      "..@@@@@@@..",
      "...@@@@@...",
      "....@@@....",
      ".....@.....",
      "...........",
      "..........."))

  val helpmsg: String =
    """CHILD WIDGET SIZING TESTS
    |=========================
    |   1) Start program
    |   2) Click the 'ccc button' and D1/D2 buttons.
    |      Their sizes should not change.
    |   3) Click the 'Item h() from widget' checkbox.
    |   4) Click the 'ccc button' and D1/D2 buttons.
    |      Their sizes should change, getting larger vertically.
    |      This validates that widget's size can affect the tree.
    |   5) Disable the checkbox, widgets should resize back to the
    |      size of the other items.
    |   6) Hit ^A to select all items
    |   7) Under 'Selected Items', drag the 'Label Size' slider around.
    |      All the item's height should change, as well as child widgets.
    |   8) Put Label Size' slider back to normal
    |
    |CHILD WIDGET + LABEL ITEM DRAWING TESTS
    |=======================================
    |   1) Start program
    |   2) Click 'Show label + widget'.
    |      The widgets should all show item labels to their left.
    |   3) Disable same, item labels should disappear,
    |      showing the widgets in their place.
    |
    |COLORS
    |======
    |   1) Start program
    |   2) Change 'Tree Fonts+Colors' -> color()
    |   3) Entire tree's background color will change, including items.
    |   4) Change the 'Tree Fonts + Colors -> item_labelbgcolor()'
    |   6) Click the '111' item to select it.
    |   7) Click 'Test Operations -> Insert Above'
    |      New items should appear above the selected item using the new color.
    |      This color will be different from the background color.
    |   8) Change the 'Tree Fonts+Colors' -> color()
    |      The entire tree's bg should change, except the new items.
    |   9) Click the Tree Fonts+Colors -> item_labelbgcolor() 'X' button.
    |      This resets item_labelbgcolor() to the default 'transparent' color (0xffffffff)
    |  10) Again, click the 'Insert Above' button.
    |      New items will be created in the background color, and changing the color()
    |      should affect the new items too.
    |
    |SCROLLING
    |=========
    |   1) Open '500 items' and 'Long Line' so that both scrollbars appear:
    |        * The 'focus box' for the selected item should not be clipped
    |          horizontally by the vertical scrollbar.
    |        * Resizing the window horizontally should resize the focus box
    |        * Scrolling vertically/horizontally should show reveal all
    |          edges of the tree. One *exception* is the widget label
    |          to the right of the 'ccc button'; labels aren't part
    |          of the widget, and therefore don't affect scroll tabs
    |   2) Scroll vertical scroller to the middle of the tree
    |   3) Left click and drag up/down to extend the selection:
    |        * Selection should autoscroll if you drag off the top/bottom
    |        * Selection should work *even* if you drag horizontally
    |          off the window edge; moving up/down outside the window
    |          should continue to autoscroll
    |   4) Click either of the the scrollbar tabs and drag:
    |        * Even if you drag off the scrollbar, the scrollbar
    |          tab should continue to move
    |        * Should continue to work if you drag off the window edge
    |          horizontally drag off the window.
    |   5) Click 'Bbb' and hit 'Add 20,000', then position the
    |      'ccc button' so it's partially obscured by a scrollbar tab:
    |        * Clicking the obscured button should work
    |        * Clicking on the tab over the button should not 'click through'
    |          to the button.
    |""".stripMargin

  var helpwin: DoubleWindow = null
  var helpdisp: TextDisplay = null
  var helpbuff: TextBuffer = null
  /** Item ids for "Add 20,000". */
  var add20kItemId = 501

  /** The callback-flag test of "Test Callback Flag". */
  def testCallbackFlag(): Unit =
    val rootOpt = tree.root
    tty.append("--- Checking docallback off\n")
    if rootOpt.isEmpty then return
    val root = rootOpt.get
    def t(ok: => Boolean, msg: String)(call: => Unit): Unit =
      cbCounter = 0; call
      if !ok then Dialog.alert(msg)

    //// "OFF" TEST

    // open/close: Make sure these methods don't trigger cb
    t(cbCounter == 0, "FAILED 'OFF' TEST\n close(item) triggered cb!")(closeItem(root, false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n open(item) triggered cb!")(openItem(root, false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n open_toggle(item) triggered cb!")(tree.openToggle(root, false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n open(path) triggered cb!")(tree.open("ROOT", false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n close(path) triggered cb!")(tree.close("ROOT")) // cfltk: always the callback
    openItem(root, false) // leave root open

    // select/deselect: Make sure these methods don't trigger cb
    t(cbCounter == 0, "FAILED 'OFF' TEST\n select(item) triggered cb!")(selectItem(root, false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n deselect(item) triggered cb!")(deselectItem(root, false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n select_toggle(item) triggered cb!")(tree.selectToggle(root, false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n deselect(path) triggered cb!")(tree.deselect("ROOT", false))
    t(cbCounter == 0, "FAILED 'OFF' TEST\n select(path) triggered cb!")(tree.select("ROOT", false))
    tree.deselect("ROOT", true) // leave deselected

    //// "ON" TEST

    // open/close: Make sure these methods don't trigger cb
    t(cbCounter != 0, "FAILED 'ON' TEST\n close(item) cb wasn't triggered!")(closeItem(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n open(item) cb wasn't triggered!")(openItem(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n open_toggle(item) cb wasn't triggered!")(tree.openToggle(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n open(item)[2] cb wasn't triggered!")(openItem(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n close(item)[2] cb wasn't triggered!")(closeItem(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n open(path) cb wasn't triggered!")(tree.open("ROOT", true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n close(path) cb wasn't triggered!")(tree.close("ROOT"))
    openItem(root, false) // leave root open

    // select/deselect: Make sure these methods don't trigger cb
    t(cbCounter != 0, "FAILED 'ON' TEST\n select(item) cb wasn't triggered!")(selectItem(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n deselect(item) cb wasn't triggered!")(deselectItem(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n select_toggle(item) cb wasn't triggered!")(tree.selectToggle(root, true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n deselect(path) cb wasn't triggered!")(tree.deselect("ROOT", true))
    t(cbCounter != 0, "FAILED 'ON' TEST\n select(path) cb wasn't triggered!")(tree.select("ROOT", true))
    tree.deselect("ROOT", true) // leave deselected

    //// "default" TEST (should be same as 'on'

    // open/close: Make sure these methods don't trigger cb
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST: close(item) cb wasn't triggered!")(closeItem(root))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST: open(item) cb wasn't triggered!")(openItem(root))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST: open_toggle(item) cb wasn't triggered!")(tree.openToggle(root, true))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST: open(path) cb wasn't triggered!")(tree.open("ROOT", true))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST: close(path) cb wasn't triggered!")(tree.close("ROOT"))
    openItem(root, false) // leave root open

    // select/deselect: Make sure these methods don't trigger cb
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST\n select(item) cb wasn't triggered!")(selectItem(root))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST\n deselect(item) cb wasn't triggered!")(deselectItem(root))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST\n select_toggle(item) cb wasn't triggered!")(tree.selectToggle(root, true))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST\n deselect(path) cb wasn't triggered!")(tree.deselect("ROOT", true))
    t(cbCounter != 0, "FAILED 'DEFAULT' TEST\n select(path) cb wasn't triggered!")(tree.select("ROOT", true))
    tree.deselect("ROOT", true) // leave deselected

    Dialog.alert("TEST COMPLETED\n If you didn't see any error dialogs, test PASSED.")

  def makeWindow(): DoubleWindow =
    window = DoubleWindow(1045, 730, "tree")

    tree = fltk.Tree(15, 22, 320, 539, "Tree")
    tree.setCallback { _ =>
      cbCounter += 1 // Increment callback counter whenever tree callback is invoked
      tree.callbackItem match
        case Some(item) =>
          tty.append(s"TREE CALLBACK: label='${item.label}' userdata=$TreeUserData " +
            s"reason=${reasonAsName(tree.callbackReason)}, changed=${if tree.changed then 1 else 0}")
          // More than one click? show click count
          //    Should only happen if reason==FL_TREE_REASON_RESELECTED.
          if App.eventClicks > 0 then tty.append(s", clicks=${App.eventClicks + 1}\n")
          else tty.append("\n")
        case None =>
          tty.append(s"TREE CALLBACK: reason=${reasonAsName(tree.callbackReason)}, " +
            s"changed=${if tree.changed then 1 else 0}, " +
            "item=(no item -- probably multiple items were changed at once)\n")
      tree.clearChanged()
    }
    tree.tooltip = "Test tree"
    tree.box = BoxType.DownBox
    tree.color = Color(55)
    tree.selectionColor = Color(15)
    tree.end()

    val controls = Group(350, 5, 681, 556)

    // ---- Tree Globals
    val globals = panel(350, 23, 330, 389, "Tree Globals", "These controls only affect the selected items. If no items are selected, all existing items in tree are modified.")
    def margin(y: Int, label: String, tooltip: String, max: Double, get: => Int)(set: Int => Unit): ValueSlider =
      val s = slider(505, y, 155, label, tooltip, 10, 9)
      s.setCallback { o => set(o.value.toInt); tree.redraw() }
      s.value = get
      s.minimum = 0.0; s.maximum = max
      s.step = 1.0
      s
    margintopSlider = margin(36, "margintop()", "Changes the top margin for the tree widget", 100, tree.marginTop)(tree.marginTop = _)
    marginleftSlider = margin(56, "marginleft()", "Changes the left margin for the tree widget", 200, tree.marginLeft)(tree.marginLeft = _)
    marginbottomSlider = margin(76, "marginbottom()",
      "Changes the bottom margin for the tree\nSets how far beyond bottom of tree you can scroll",
      275, getTreeMarginBottom)(tree.marginBottom = _)
    marginbottomSlider.doCallback()
    linespacingSlider = margin(96, "linespacing()", "Changes the spacing between items in the tree", 100, tree.lineSpacing)(tree.lineSpacing = _)
    usericonmarginleftSlider = margin(116, "usericonmarginleft()", "Changes the left margin for the user icons (if any)",
      100, tree.userIconMarginLeft)(tree.userIconMarginLeft = _)
    labelmarginleftSlider = margin(136, "labelmarginleft()", "Changes the left margin for the item label",
      100, tree.labelMarginLeft)(tree.labelMarginLeft = _)
    widgetmarginleftSlider = margin(156, "widgetmarginleft()",
      "Changes the margin to the left of child FLTK widget()\n\"Show label + widget\" must be 'on' for this to take effect, i.e.\nitem_draw_mode(FL_TREE_ITEM_DRAW_LABEL_AND_WIDGET)",
      100, getTreeWidgetMarginLeft)(tree.widgetMarginLeft = _)
    widgetmarginleftSlider.doCallback()
    openchildMarginbottomSlider = margin(176, "openchild_marginbottom()", "Changes the vertical space below an open child tree",
      100, tree.openChildMarginBottom)(tree.openChildMarginBottom = _)

    connectorwidthSlider = slider(505, 195, 155, "connectorwidth()", "Tests Fl_Tree::connectorwidth()", 11, 9)
    connectorwidthSlider.setCallback(o => tree.connectorWidth = o.value.toInt)
    connectorwidthSlider.value = tree.connectorWidth
    connectorwidthSlider.minimum = 1.0; connectorwidthSlider.maximum = 100.0
    connectorwidthSlider.step = 1.0
    connectorwidthSlider.color = Color(46); connectorwidthSlider.selectionColor = Color.Red

    collapseiconsChooser = choice(520, 221, 140, "Collapse icons",
      "Tests Fl_Tree::openicon(), Fl_Tree::closeicon() and Fl_Tree::showcollapse().", 12, 11,
      List("Default", "Custom", "Off"))
    collapseiconsChooser.setCallback { o =>
      o.value match
        case 0 =>
          tree.showCollapse = true
          // tree->openicon(0); tree->closeicon(0): not possible in cfltk (see the deviations)
        case 1 =>
          tree.showCollapse = true
          tree.openIcon = openPixmap
          tree.closeIcon = closePixmap
        case 2 =>
          tree.showCollapse = false
        case _ =>
    }

    connectorstyleChooser = choice(520, 245, 140, "Line style", "Tests Fl_Tree::connectorstyle() bit flags", 12, 11,
      List("None", "Dotted", "Solid"))
    connectorstyleChooser.setCallback { o =>
      o.value match
        case 0 => tree.connectorStyle = TreeConnectorStyle.None
        case 1 => tree.connectorStyle = TreeConnectorStyle.Dotted
        case 2 => tree.connectorStyle = TreeConnectorStyle.Solid
        case _ =>
    }
    tree.connectorStyle match
      case s if s == TreeConnectorStyle.None   => connectorstyleChooser.value = 0
      case s if s == TreeConnectorStyle.Dotted => connectorstyleChooser.value = 1
      case s if s == TreeConnectorStyle.Solid  => connectorstyleChooser.value = 2
      case _ =>

    selectmodeChooser = choice(520, 269, 140, "Selection Mode",
      "Tests Fl_Tree::selectmode()\nSets how Fl_Tree handles mouse selection of tree items.\n    NONE        -- Not selectable by keyboard/mouse\n    SINGLE      -- Only one item at a time selectable by keyboard/mouse\n    MULTI       -- Multiple items selectable\n    SINGLE+DRAG -- Lets user drag items to different position in tree",
      12, 11, List("None", "Single", "Multi", "Single + drag"))
    selectmodeChooser.setCallback { o => // Set selection mode
      tree.selectMode = o.value match
        case 0 => TreeSelect.None            // None
        case 1 => TreeSelect.Single          // Single
        case 2 => TreeSelect.Multi           // Multi
        case 3 => TreeSelect.SingleDraggable // Single draggable
        case _ => TreeSelect.Single          // Single
    }
    selectmodeChooser.value = 2
    selectmodeChooser.doCallback()

    reselectmodeChooser = choice(520, 293, 140, "Item Reselect Mode",
      "Tests Fl_Tree::item_reselect_mode().\nEnables 'reselect' events.\nThese happen when someone selects an item already selected\n(mouse drags or multi-clicks)",
      12, 11, List("Selectable Once", "Selectable Always"))
    reselectmodeChooser.setCallback { o => // Set reselection mode
      o.value match
        case 0 => tree.itemReselectMode = TreeItemReselectMode.Once
        case 1 => tree.itemReselectMode = TreeItemReselectMode.Always
        case _ =>
    }
    reselectmodeChooser.value = 1
    reselectmodeChooser.doCallback()

    whenmodeChooser = choice(520, 319, 140, "When", "Sets when() the tree's callback is invoked", 12, 11,
      List("Changed", "Released", "Never"))
    // As in the original, the first two cases don't match the items' labels (FINDINGS §12)
    whenmodeChooser.setCallback { o => // Set when mode
      tree.when = o.value match
        case 0 => CallbackTrigger.Release
        case 1 => CallbackTrigger.Changed
        case 2 => CallbackTrigger.Never
        case _ => CallbackTrigger.Release
    }
    whenmodeChooser.value = 1
    whenmodeChooser.doCallback()

    usericonRadio = check(485, 351, "Enable user icons?", "Tests Fl_Tree_Item::usericon()")
    usericonRadio.setCallback(_ => assignUserIcons())
    usericonRadio.value = true

    showrootRadio = check(485, 368, "Show root?", "Tests tree->showroot();")
    showrootRadio.setCallback(o => tree.showRoot = o.value)
    showrootRadio.value = tree.showRoot

    visiblefocusCheckbox = check(485, 385, "Visible focus?", "Toggles the tree's visible_focus() box")
    visiblefocusCheckbox.setCallback(o => tree.visibleFocus = o.value)
    visiblefocusCheckbox.value = tree.visibleFocus

    labelandwidgetRadio = check(645, 351, "Show label + widget",
      "Tests Fl_Tree::item_draw_mode(FL_TREE_ITEM_DRAW_LABEL_AND_WIDGET)\nEnables both label and widget() for display.\nWhen enabled, widget should appear to the right of the item's label.\nBy default, the widget() is shown in place of the item's label.")
    labelandwidgetRadio.setCallback { o =>
      val flags = tree.itemDrawMode
      tree.itemDrawMode =
        if o.value then TreeItemDrawMode(flags.code | TreeItemDrawMode.LabelAndWidget.code)
        else TreeItemDrawMode(flags.code & ~TreeItemDrawMode.LabelAndWidget.code)
      tree.redraw()
    }
    labelandwidgetRadio.value = false
    labelandwidgetRadio.doCallback()

    itemheightfromwidgetRadio = check(645, 368, "Item h() from widget",
      "Tests Fl_Tree::item_draw_mode(FL_TREE_ITEM_HEIGHT_FROM_WIDGET)\nIf enabled, item's height will track the widget()'s height.\nWhen enabled, click 'ccc button' or 'D1/D2' buttons to test.")
    itemheightfromwidgetRadio.setCallback { o =>
      val flags = tree.itemDrawMode
      tree.itemDrawMode =
        if o.value then TreeItemDrawMode(flags.code | TreeItemDrawMode.HeightFromWidget.code)
        else TreeItemDrawMode(flags.code & ~TreeItemDrawMode.HeightFromWidget.code)
      tree.redraw()
    }
    itemheightfromwidgetRadio.value = false
    itemheightfromwidgetRadio.doCallback()

    globalvisiblefocusCheckbox = check(645, 385, "Global visible focus?", "Toggles the global Fl::visible_focus()")
    globalvisiblefocusCheckbox.setCallback(o => App.visibleFocus = o.value)
    globalvisiblefocusCheckbox.value = App.visibleFocus
    globals.end()

    // ---- Test Operations
    val operations = panel(350, 435, 330, 125, "Test Operations",
      "These controls only affect the defaults for new items that are created. These test the Fl_Tree_Prefs methods.")
    showitemBox = Group(370, 460, 70, 82, "show_item()\n")
    showitemBox.box = BoxType.GtkDownBox
    showitemBox.labelSize = 11
    def selectedOrFirst = tree.firstSelectedItem.orElse(tree.first) // next_selected_item(), then show_item's NULL = first()
    button(385, 469, 40, 17, "Show",
      "Tests show_item() with no position specified.\nMakes the selected item visible IF it is off-screen.\nNo change made if it is not off-screen.", 11)
      .setCallback(_ => selectedOrFirst.foreach(i => if !tree.displayed(i) then tree.showItemTop(i)))
    button(385, 486, 40, 16, "Top",
      "Test show_item_top().\nScrolls selected item to the top of the display\n(only works if scrollbar showing)\nTo use:\n1) open '500 items'\n2) select item 0010\n3) Hit Top/Mid/Bot", 11)
      .setCallback(_ => selectedOrFirst.foreach(tree.showItemTop))
    button(385, 502, 40, 16, "Mid",
      "Tests show_item_middle().\nScrolls the selected item to the middle of the display\nTo use:\n  1) open '500 items'\n  2) select 'item 0010'\n  3) Hit Top/Mid/Bot", 11)
      .setCallback(_ => selectedOrFirst.foreach(tree.showItemMiddle))
    button(385, 518, 40, 16, "Bot",
      "Tests show_item_bottom().\nScrolls the selected item to the bottom of the display\nTo use:\n  1) open '500 items'\n  2) select 'item 0010'\n  3) Hit Top/Mid/Bot", 11)
      .setCallback(_ => selectedOrFirst.foreach(tree.showItemBottom))
    showitemBox.end()

    openallButton = button(470, 451, 95, 16, "Open All", "Opens all nodes that have children", 9)
    openallButton.setCallback { _ =>
      for item <- allItems do if item.hasChildren then item.open()
      tree.redraw()
    }
    // (the original's "Load Database..." button at 470, 471: see the deviations)
    insertaboveButton = button(470, 491, 95, 16, "Insert Above", "Inserts three items above the selected items", 9)
    insertaboveButton.setCallback { _ =>
      var item = tree.first
      while item.isDefined do
        val i = item.get
        if i.isSelected then
          tree.insertAbove(i, "AaaAaa")
          tree.insertAbove(i, "BbbBbb")
          tree.insertAbove(i, "CccCcc")
        item = i.next
      tree.redraw()
    }
    rebuildtreeButton = button(470, 511, 95, 16, "Rebuild Tree", "Rebuilds the tree with defaults", 9)
    rebuildtreeButton.setCallback(_ => rebuildTree())
    showpathnameButton = button(470, 531, 95, 16, "Show Pathname",
      "Tests Fl_Tree::item_pathname()\nShow the pathname for the selected item.", 9)
    showpathnameButton.setCallback { _ =>
      tree.firstSelectedItem match
        case None => Dialog.message("No item was selected")
        case Some(item) =>
          tree.itemPathname(item) match
            case Some(pathname) => Dialog.message(s"Pathname for '${item.label}' is: \"$pathname\"")
            case None           => Dialog.message("item_pathname() returned -1 (NOT FOUND)")
    }
    closeallButton = button(570, 451, 95, 16, "Close All", "Closes all nodes that have children\n(doesn't affect 'root')", 9)
    closeallButton.setCallback { _ =>
      for item <- allItems do if !item.isRoot && item.hasChildren then item.close()
      tree.redraw()
    }
    clearallButton = button(570, 471, 95, 16, "Clear All", "Tests Fl_Tree::clear().\nClears all items", 9)
    clearallButton.setCallback { _ => tree.clear(); tree.redraw() }
    testcallbackflagButton = button(570, 491, 95, 16, "Test Callback Flag",
      "Test the 'docallback' argument can disable callbacks.", 9)
    testcallbackflagButton.setCallback(_ => testCallbackFlag())
    testrootshowselfButton = button(570, 511, 95, 16, "Root Show Self",
      "Test the root->'show_self() method to show the entire tree on stdout", 9)
    testrootshowselfButton.setCallback { _ =>
      tty.append("--- Show Tree\n")
      tree.root.foreach(_.showSelf())
    }
    add20kButton = button(570, 531, 95, 16, "Add 20,000", "Adds 20,000 items to the selected item's parent", 9)
    add20kButton.setCallback { _ =>
      allItems.find(_.isSelected).foreach { item =>
        val parent = item.parent.orElse(tree.root).get
        for i <- 0 until 20000 do tree.addToParent(parent, s"Item #${add20kItemId + i}")
        add20kItemId += 20000
      }
      tree.redraw()
    }
    operations.end()

    // ---- Selected Items
    val selectedItems = panel(696, 23, 335, 246, "Selected Items",
      "These controls only affect the selected items. If no items are selected, all existing items in tree are modified.")
    selectedLabelfontChoice = choice(863, 31, 140, "Fl_Tree_Item::labelfont()",
      "Tests Fl_Tree_Item::labelfont();\nChanges the font for the selected items's labels.\nIf none selected, all are changed.",
      11, 11, fontNames)
    selectedLabelfontChoice.setCallback { o =>
      // Find first item in tree
      if tree.first.isDefined then
        val v = Font(o.value) // Get font value
        selectedOrAll(_.labelFont = v)
        tree.redraw()
    }
    selectedLabelfontChoice.value = tree.itemLabelFont.code // get tree's current font, assign to chooser

    selectedLabelsizeSlider = slider(863, 55, 140, "Fl_Tree_Item::labelsize()",
      "Tests Fl_Tree_Item::labelsize();\nChanges the font size of the selected items's labels.\nIf none selected, all are changed.", 11, 12)
    selectedLabelsizeSlider.setCallback { o =>
      val size = o.value.toInt
      selectedOrAll(_.labelSize = size)
      tree.redraw()
    }
    selectedLabelsizeSlider.value = tree.itemLabelSize
    selectedLabelsizeSlider.minimum = 5.0; selectedLabelsizeSlider.maximum = 200.0
    selectedLabelsizeSlider.step = 1.0
    selectedLabelsizeSlider.color = Color(46); selectedLabelsizeSlider.selectionColor = Color.Red

    allLabelfgcolorButton = chip(863, 81, "Fl_Tree_Item::labelfgcolor()",
      "Sets the Fl_Tree_Item::labelfgcolor() for the selected items. If none selected, all are changed.", 11)
    allLabelfgcolorButton.setCallback { o =>
      // Get first item's color, and let user edit it (return if they hit 'Cancel')
      for v <- editColor(getSelectedItemFGColor) do
        o.color = v // update modified color to button
        selectedOrAll(_.labelFgColor = v)
        tree.redraw()
    }
    allLabelfgcolorButton.color = getSelectedItemFGColor

    allLabelbgcolorButton = chip(863, 99, "Fl_Tree_Item::labelbgcolor()",
      "Sets the Fl_Tree_Item::labelbgcolor() for the selected items. If none selected, all are changed.", 11)
    allLabelbgcolorButton.setCallback { o =>
      for v <- editColor(getSelectedItemBGColor) do
        o.color = v
        selectedOrAll(_.labelBgColor = v)
        tree.redraw()
    }
    allLabelbgcolorButton.color = getSelectedItemBGColor

    deactivateItemsToggle = light(758, 134, 100, " Deactivate Items",
      "Toggle the deactivation state of the selected items.\nIf none are selected, all are set.")
    deactivateItemsToggle.setCallback { o =>
      val onoff = !o.value
      selectedOrAll(_.activate(onoff))
      tree.redraw()
    }
    deactivateTreeToggle = light(758, 154, 100, " Deactivate Tree", "Deactivates the entire tree widget")
    deactivateTreeToggle.setCallback(o => if o.value then tree.deactivate() else tree.activate())
    boldToggle = light(758, 174, 100, " Bold Font", "Toggles bold font for selected items\nIf nothing selected, all are changed")
    boldToggle.setCallback { o =>
      val face = if o.value then Font.HelveticaBold else Font.Helvetica
      selectedOrAll(_.labelFont = face)
      tree.redraw()
    }
    showselectedButton = button(864, 134, 95, 16, "Show Selected", "Clears the selected items", 9)
    showselectedButton.setCallback { _ =>
      tty.append("--- SELECTED ITEMS\n")
      for item <- tree.selectedItems do tty.append(s"\t${item.label}\n")
    }
    clearselectedButton = button(864, 154, 95, 16, "Remove Selected", "Removes the selected items", 9)
    clearselectedButton.setCallback { _ =>
      var item = tree.first
      var stop = false
      while !stop && item.isDefined do
        val i = item.get
        if i.isSelected then
          if !tree.remove(i) then stop = true
          else item = tree.first
        else item = i.next
      tree.redraw()
    }
    swapselectedButton = button(864, 174, 95, 16, "Swap Selected",
      "Tests the Fl_Tree_Item::swap_children() method\nSwaps two selected items (items must be siblings)", 9)
    swapselectedButton.setCallback { _ =>
      val selected = Iterator.iterate(tree.first)(_.flatMap(_.next)).takeWhile(_.isDefined).flatten.filter(_.isSelected).take(3).toList
      selected match
        case _ :: _ :: _ :: _ => Dialog.alert("Too many items selected. (must select only two)")
        case List(a, b) =>
          val pa = a.parent
          val pb = b.parent
          if pa != pb then Dialog.alert("The two selected items must be siblings")
          else
            pa.foreach(_.swapChildren(a, b))
            tree.redraw()
        case _ => Dialog.alert("Too few items selected. (you must select two)")
    }
    selectallButton = button(714, 199, 95, 16, "Select All", "Selects all items in the tree", 9)
    selectallButton.setCallback { _ => tree.selectAll(None, false); tree.redraw() }
    deselectallButton = button(714, 219, 95, 16, "Deselect All", "Deselects all items in the tree", 9)
    deselectallButton.setCallback { _ => tree.deselectAll(None, false); tree.redraw() }
    nextselectedButton = button(713, 239, 95, 16, "next_selected()", "Tests the Fl_Tree::next_selected() function", 9)
    nextselectedButton.setCallback { _ =>
      tty.append("--- TEST next_selected():\n")
      tty.append("    // Walk down the tree (forwards)\n")
      for i <- Iterator.iterate(tree.firstSelectedItem)(_.flatMap(tree.nextSelectedItem(_, Key.Down))).takeWhile(_.isDefined).flatten do
        tty.append(s"    Selected item: ${i.label}\n")
      tty.append("    // Walk up the tree (backwards)\n")
      for i <- Iterator.iterate(tree.lastSelectedItem)(_.flatMap(tree.nextSelectedItem(_, Key.Up))).takeWhile(_.isDefined).flatten do
        tty.append(s"    Selected item: ${i.label}\n")
    }
    bbbselectToggle = light(814, 199, 95, " Select Bbb", "Toggle selection of just the /Bbb item\n(Not children)")
    bbbselectToggle.setCallback { o => // Toggle select of just the Bbb item (not children)
      tree.findItem("/Bbb") match
        case None => Dialog.alert("FAIL: Couldn't find item '/Bbb'???")
        case Some(bbb) =>
          if o.value then selectItem(bbb) // select /Bbb
          else deselectItem(bbb)          // deselect /Bbb
    }
    bbbselect2Toggle = light(814, 219, 95, " Select Bbb+", "Toggle selection of the /Bbb item and its children")
    bbbselect2Toggle.setCallback { o => // Toggle select of just the Bbb item and its immediate children
      tree.findItem("/Bbb") match
        case None => Dialog.alert("FAIL: Couldn't find item '/Bbb'???")
        case Some(bbb) =>
          if o.value then tree.selectAll(Some(bbb), true) // select /Bbb and its children
          else tree.deselectAll(Some(bbb), true)          // deselect /Bbb and its children
    }
    bbbchild02selectToggle = light(814, 239, 95, " Toggle child-02",
      "Toggle the single item \"/Bbb/child-02\" using the item's \"pathname\".")
    bbbchild02selectToggle.setCallback { o => // Toggle select of just the /Bbb/child-02 item
      val pathname = "/Bbb/child-02"
      val found = if o.value then tree.select(pathname, true) else tree.deselect(pathname, true)
      if !found then Dialog.alert(s"FAIL: Couldn't find item '$pathname'")
    }
    rootselectToggle = light(914, 199, 100, "Select ROOT", "Toggle selection of the ROOT item")
    rootselectToggle.setCallback { o => // Toggle select of ROOT item and its children
      tree.findItem("/ROOT") match
        case None => Dialog.alert("FAIL: Couldn't find item '/ROOT'???")
        case Some(item) =>
          if o.value then selectItem(item) // select /ROOT and its children
          else deselectItem(item)          // deselect /ROOT and its children
    }
    rootselect2Toggle = light(914, 219, 100, "Select ROOT+", "Toggle selection of the ROOT item and all children")
    rootselect2Toggle.setCallback { o => // Toggle select of ROOT item and its children
      tree.findItem("/ROOT") match
        case None => Dialog.alert("FAIL: Couldn't find item '/ROOT'???")
        case Some(item) =>
          if o.value then tree.selectAll(Some(item), true) // select /ROOT and its children
          else tree.deselectAll(Some(item), true)          // deselect /ROOT and its children
    }
    selectedItems.end()

    // ---- Tree Fonts + Colors
    val fontsColors = panel(695, 298, 335, 186, "Tree Fonts + Colors",
      "These controls only affect the selected items. If no items are selected, all existing items in tree are modified.")
    labelfontChoice = choice(848, 314, 140, "labelfont()",
      "Sets the default font used for new items created. Does NOT affect existing items.", 12, 12, fontNames)
    labelfontChoice.setCallback { o => tree.labelFont = Font(o.value); window.redraw() }
    labelfontChoice.value = tree.labelFont.code // get tree's current font, assign to chooser

    labelsizeSlider = slider(848, 338, 140, "labelsize()",
      "Sets the font size for the  tree's label().\nThis is also the font size that will be used to draw the items IF their size hasn't been set with Fl_Tree_Item::labelsize() or Fl_Tree::item_labelsize()",
      12, 12)
    labelsizeSlider.setCallback { o => tree.labelSize = o.value.toInt; window.redraw() }
    labelsizeSlider.value = tree.labelSize
    labelsizeSlider.minimum = 1.0; labelsizeSlider.maximum = 50.0
    labelsizeSlider.step = 1.0
    labelsizeSlider.color = Color(46); labelsizeSlider.selectionColor = Color.Red

    itemLabelfontChoice = choice(848, 358, 140, "Item_labelfont()",
      "Sets the default font used for new items created.\n.Also affects any items whose font has NOT specifically been set with item->labelfont().",
      12, 12, fontNames)
    itemLabelfontChoice.setCallback { o => tree.itemLabelFont = Font(o.value); tree.redraw() }
    itemLabelfontChoice.value = tree.itemLabelFont.code

    itemLabelsizeSlider = slider(848, 383, 140, "item_labelsize()",
      "Sets the default font size used for new items created.\n.Also affects any items whose font size has NOT specifically been set with item->labelsize().",
      12, 12)
    itemLabelsizeSlider.setCallback { o => tree.itemLabelSize = o.value.toInt; tree.redraw() }
    itemLabelsizeSlider.value = tree.itemLabelSize
    itemLabelsizeSlider.minimum = 1.0; itemLabelsizeSlider.maximum = 50.0
    itemLabelsizeSlider.step = 1.0
    itemLabelsizeSlider.color = Color(46); itemLabelsizeSlider.selectionColor = Color.Red

    labelcolorButton = chip(813, 414, "labelcolor()",
      "Changes Fl_Tree::labelcolor().\nThis affects the text color of the widget's label.", 11)
    labelcolorButton.setCallback { o =>
      for v <- editColor(tree.labelColor) do
        o.color = v // update modified color to button
        tree.labelColor = v
        window.redraw() // affects window (tree's label is outside tree's area)
    }
    labelcolorButton.color = tree.labelColor

    colorButton = chip(813, 433, "color()",
      "Changes Fl_Tree::color().\nThis affects the background color of the widget. It also affects the bg color of newly created  items *if*  Fl_Tree::item_labelbgcolor() hasn't been changed.", 11)
    colorButton.setCallback { o =>
      for v <- editColor(tree.color) do
        o.color = v // update modified color to button
        tree.color = v
        updateColorChips()
        tree.redraw()
    }
    colorButton.color = tree.color

    selectionColorButton = chip(813, 452, "selection_color()",
      "Sets the Fl_Tree::selection_color().\nThis affects the item's colors when they're selected.", 11)
    selectionColorButton.setCallback { o =>
      for v <- editColor(tree.selectionColor) do
        o.color = v // update modified color to button
        tree.selectionColor = v
        tree.redraw()
    }
    selectionColorButton.color = tree.selectionColor

    itemLabelfgcolorButton = chip(973, 414, "item_labelfgcolor()", "Sets the default label fg color for newly created  items.", 12)
    itemLabelfgcolorButton.setCallback { o =>
      for v <- editColor(tree.itemLabelFgColor) do
        tree.itemLabelFgColor = v // apply modified color to tree
        o.color = v               // update modified color to button
        tree.redraw()
    }
    itemLabelfgcolorButton.color = tree.itemLabelFgColor

    itemLabelbgcolorButton = chip(973, 433, "item_labelbgcolor()",
      "Sets the default label bg color for newly created items. When set, this overrides the default behavior of using Fl_Tree::color().", 12)
    itemLabelbgcolorButton.setCallback { o =>
      for v <- editColor(tree.itemLabelBgColor) do
        tree.itemLabelBgColor = v // apply modified color to tree
        o.color = v               // update modified color to button
        tree.redraw()
    }
    itemLabelbgcolorButton.color = tree.itemLabelBgColor

    xItemLabelbgcolorButton = button(993, 433, 16, 16, "X", "Make the bgcolor 'transparent' (0xffffffff)", 10)
    xItemLabelbgcolorButton.align = Align.Inside
    xItemLabelbgcolorButton.setCallback { _ =>
      tree.itemLabelBgColor = Color(0xffffffff)
      updateColorChips()
      tree.redraw()
    }
    fontsColors.end()

    treeScrollbarSizeSlider = slider(835, 499, 180, "Fl_Tree::scrollbar_size()",
      "Tests Fl_Tree::scrollbar_size() effects on tree clipping.\nThe value is normally 0, which causes Fl_Tree to use the global Fl::scrollbar_size() instead.",
      11, 9)
    treeScrollbarSizeSlider.setCallback { o => tree.scrollbarSize = o.value.toInt; tree.redraw() }
    treeScrollbarSizeSlider.value = tree.scrollbarSize
    treeScrollbarSizeSlider.minimum = 0.0; treeScrollbarSizeSlider.maximum = 30.0
    treeScrollbarSizeSlider.step = 1.0
    treeScrollbarSizeSlider.color = Color(46); treeScrollbarSizeSlider.selectionColor = Color.Red

    scrollbarSizeSlider = slider(835, 519, 180, "Fl::scrollbar_size()", "Tests Fl::scrollbar_size() effects on tree clipping", 11, 9)
    scrollbarSizeSlider.setCallback { o => App.scrollbarSize = o.value.toInt; tree.redraw() }
    scrollbarSizeSlider.value = App.scrollbarSize
    scrollbarSizeSlider.minimum = 5.0; scrollbarSizeSlider.maximum = 30.0
    scrollbarSizeSlider.step = 1.0
    scrollbarSizeSlider.color = Color(46); scrollbarSizeSlider.selectionColor = Color.Red

    testsuggsButton = button(935, 545, 95, 16, "Test Suggestions", "Suggestions on how to do tests", 9)
    testsuggsButton.setCallback { _ =>
      if helpwin == null then
        Group.current = None // ensure we don't become child of other win
        helpwin = DoubleWindow(600, 600, "Test Suggestions")
        helpdisp = TextDisplay(0, 0, helpwin.w, helpwin.h)
        helpbuff = TextBuffer()
        helpdisp.buffer = Some(helpbuff)
        helpdisp.textFont = Font.Courier
        helpdisp.textSize = 12
        helpbuff.text = helpmsg
        helpwin.end()
      helpwin.resizable(helpdisp)
      helpwin.show()
    }
    controls.makeResizable(false)
    controls.end()

    resizerBox = Frame(0, 263, 15, 14)
    tty = Terminal(16, 571, 1014, 149)
    window.end()

    // Initialize Tree
    tree.setRootLabel("ROOT")
    tree.itemReselectMode = TreeItemReselectMode.Always
    rebuildTree()

    // FLTK stuff
    Tooltip.fontSize = 10 // small font for tooltips

    window.resizable(tree)
    window.sizeRange(window.w, window.h, 0, 0)

    if tree.when == CallbackTrigger.Changed then whenmodeChooser.value = 0
    else if tree.when == CallbackTrigger.Release then whenmodeChooser.value = 1
    else if tree.when == CallbackTrigger.Never then whenmodeChooser.value = 2
    window

  def main(args: Array[String]): Unit =
    makeWindow()
    window.show()
    App.run()
