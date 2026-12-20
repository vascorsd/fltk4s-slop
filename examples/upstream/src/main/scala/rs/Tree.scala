// Ported from fltk-rs `fltk/examples/tree.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tree.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/tree.rs: a tree whose keyboard focus follows the mouse,
  * and a multi-selection tree with a button listing the selected items.
  *
  * Deviations: the focus walk is a method (`followMouse`) so the self-test can
  * run it with a known mouse position; the first tree's callback prints only
  * for `TreeReason.Selected`, which upstream meant `set_callback_reason` to do.
  */
object Tree extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/tree.rs")

  private enum State:
    case MovingUp, MovingDown, Undefined

  private def verifyOpenTillRoot(opt: Option[TreeItem]): Boolean =
    var par    = opt
    var result = Option.empty[Boolean]
    while result.isEmpty do
      par.get.parent match
        case Some(p) => if p.isClose then result = Some(false) else par = Some(p)
        case None    => result = Some(true)
    result.get

  final class TreeMouseFocus(x: Int, y: Int, width: Int, height: Int, title: String):
    val tWidget = fltk.Tree(x, y, width, height, title)
    // Must be reset when items are removed (see remove): an item handle would
    // throw instead of touching freed memory, but the focus logic needs one.
    var previousFocus: Option[TreeItem] = None

    // Kept from upstream, but it filters nothing: FLTK sets the reason itself
    // before each callback (Fl_Tree::do_callback_for_item), so the callback
    // checks it.
    tWidget.setCallbackReason(TreeReason.Selected)
    tWidget.setCallback(t => if t.callbackReason == TreeReason.Selected then println("clicked an item"))
    tWidget.handle { (_, e) =>
      if e != Event.Move then false
      else
        val (_, mouseY) = App.eventCoords
        followMouse(mouseY)
        true
    }

    /** The focus walk for a mouse move to `mouseY`, from `previousFocus`. */
    def followMouse(mouseY: Int): Unit =
      val t      = tWidget
      var state  = State.Undefined
      var done   = false
      var update = true
      while !done do
        previousFocus match
          case Some(item) =>
            val itemY = item.y
            state match
              case State.MovingUp =>
                if verifyOpenTillRoot(previousFocus) then
                  if mouseY < itemY then previousFocus = item.prev else done = true
                else previousFocus = item.prev
              case State.MovingDown =>
                if verifyOpenTillRoot(previousFocus) then
                  if mouseY > itemY + item.h then previousFocus = item.next else done = true
                else previousFocus = item.next
              case State.Undefined =>
                if mouseY < itemY then { previousFocus = item.prev; state = State.MovingUp }
                else if mouseY > itemY + item.h then { previousFocus = item.next; state = State.MovingDown }
                else { done = true; update = false } // same range: don't update the focus
          // End up here if y is outside tree boundaries, or no tree item is present
          case None =>
            state match
              case State.MovingUp | State.MovingDown => done = true; update = false
              case State.Undefined =>
                previousFocus = t.first
                state = State.MovingDown
                if previousFocus.isEmpty then { done = true; update = false }
      if update && verifyOpenTillRoot(previousFocus) then
        t.takeFocus()
        t.setItemFocus(previousFocus.get)
        println(s"Set focus to item: ${previousFocus.get.label}")

    def add(path: String): Option[TreeItem] = tWidget.add(path)

    def remove(item: TreeItem): Boolean =
      previousFocus = None
      tWidget.remove(item)

    def getItems: IndexedSeq[TreeItem] = tWidget.items

  private var tree: TreeMouseFocus = null
  private var tree2: fltk.Tree     = null
  private var but: Button          = null
  private var lastReport           = ""

  private def currentDir = java.io.File(".").getAbsoluteFile.getParent.replace('\\', '/') // posix paths

  def run(): Unit =
    val path = currentDir

    App.setScheme(Scheme.Gtk)
    val wind = Window().withSize(400, 300)
    but = Button(260, 255, 80, 40, "Get Items")
    Frame(20, 255, 160, 40, "Focus follow mouse")
    tree = TreeMouseFocus(5, 10, 190, 240, "")
    tree.add(path)

    val items = tree.getItems
    items(0).label = "/"

    tree2 = fltk.Tree(205, 10, 190, 240, "")
    tree2.selectMode = TreeSelect.Multi
    tree2.add("First")
    tree2.add("First/1st")
    tree2.add("First/2nd/3rd")
    tree2.add("Second")
    tree2.add("Third")

    tree2.when = CallbackTrigger.ReleaseAlways

    wind.makeResizable(true)
    wind.end()
    wind.show()

    but.setCallback { _ =>
      tree2.selectedItems match
        case Seq() => lastReport = "No items selected"; println(lastReport)
        case vals =>
          lastReport = s"In total ${vals.size} items selected:\n" +
            vals.map(i => tree2.itemPathname(i).getOrElse("") + "\n").mkString
          print(lastReport)
    }

    App.run()

  override def selfTest(): Unit =
    assert(tree.tWidget.root.map(_.label).contains("/"), "root label")
    val segments = currentDir.split('/').count(_.nonEmpty)
    assert(tree.getItems.size == segments + 1, s"${tree.getItems.size} items for $segments path segments")
    assert(tree2.items.map(_.label) == Seq("ROOT", "First", "1st", "2nd", "3rd", "Second", "Third"),
      s"items ${tree2.items.map(_.label)}")
    but.doCallback()
    assert(lastReport == "No items selected", lastReport)
    assert(tree2.select("First/2nd/3rd") && tree2.select("Third"))
    but.doCallback()
    assert(lastReport.startsWith("In total 2 items selected:") &&
      lastReport.contains("First/2nd/3rd\n") && lastReport.contains("Third\n"), lastReport)
    // The walk with a mouse in the middle of the first child: it gets the focus.
    // (The real mouse is wherever it is, so the handler's own result can't be
    // predicted; the walk is the same code.)
    val target = tree.getItems(1)
    assert(target.h > 0, "items laid out")
    tree.followMouse(target.y + target.h / 2)
    assert(tree.tWidget.itemFocus.contains(target), s"focus ${tree.tWidget.itemFocus.map(_.label)}, not ${target.label}")
    tree.tWidget.handleEvent(Event.Move) // runs the focus-follows-mouse handler
