package fltk

import scala.scalanative.unsafe.*

import fltk.ops.GroupOps
import fltk.sys.group

/** Widgets containing other widgets (Rust's `GroupExt`): Group, windows,
  * Flex, Grid, Pack, Scroll, Tabs, Tile, Wizard, Table, Terminal...
  *
  * FLTK's implicit parenting: creating a group makes it the *current group*,
  * and every widget created afterwards is added to the current group, until
  * `end()`. Like in C++ and Rust:
  * {{{
  * val win = Window(100, 100, 400, 300, "Hi")
  * val btn = Button(160, 210, 80, 40, "Click") // added to win
  * win.end()
  * win.show()
  * }}}
  */
trait GroupExt extends Widget:
  private[fltk] def groupOps: GroupOps

  /** Makes this the current group: new widgets are added to it. */
  final def begin(): Unit = groupOps.begin(p)
  /** Stops adding new widgets to this group (its parent becomes current). */
  final def end(): Unit = groupOps.end(p)
  /** Runs `body` with this as the current group, then `end()`s it. */
  final def within[A](body: => A): A = { begin(); try body finally end() }

  /** Adds `w` (moving it out of its previous group). */
  final def add(w: Widget): Unit = { groupOps.add(p, w.raw.asInstanceOf[Ptr[Byte]]); redraw() }
  final def insert(w: Widget, index: Int): Unit = { groupOps.insert(p, w.raw.asInstanceOf[Ptr[Byte]], index); redraw() }
  /** Removes `w` without deleting it. */
  final def remove(w: Widget): Unit = groupOps.remove(p, w.raw.asInstanceOf[Ptr[Byte]])
  final def removeByIndex(index: Int): Unit = groupOps.remove_by_index(p, index)
  /** Deletes all children (FLTK's `clear()`). */
  final def clear(): Unit =
    // Terminal (the screen) and Table (rows and columns) give clear() another
    // meaning: always FLTK's.
    val ownMeaning = this match
      case _: Terminal | _: TableExt => true
      case _                         => false
    if Callbacks.depth > 0 && !ownMeaning then
      // Inside a callback the widget whose callback runs may be one of the
      // children, and FLTK/cfltk still use it after the callback returns: defer
      // like `delete()` (handles die now, C++ objects at the next loop).
      // A Scroll keeps its scrollbars, as its own clear() does.
      val keep: Set[Widget] = this match
        case s: Scroll => Set(s.scrollbar, s.hscrollbar)
        case _         => Set.empty
      children.reverse.filterNot(keep).foreach(_.delete())
    else groupOps.clear(p)
    redraw()
  /** Index of `w` among the children, or `children` if it isn't one. */
  final def find(w: Widget): Int = groupOps.find(p, w.raw.asInstanceOf[Ptr[Byte]])
  final def childCount: Int = groupOps.children(p)
  final def child(index: Int): Option[Widget] =
    if index < 0 || index >= childCount then None else Widget.fromRaw(groupOps.child(p, index))
  final def children: IndexedSeq[Widget] = (0 until childCount).flatMap(child)

  /** The child that grows/shrinks when this group is resized. */
  final def resizable(w: Widget): Unit = groupOps.resizable(p, w.raw.asInstanceOf[Ptr[Byte]])
  /** Makes the whole group resizable (or not). */
  final def makeResizable(on: Boolean): Unit = groupOps.resizable(p, if on then p.asInstanceOf[Ptr[Byte]] else null)
  final def addResizable(w: Widget): Unit = { resizable(w); add(w) }
  final def clipChildren: Boolean = groupOps.clip_children(p) != 0
  final def clipChildren_=(on: Boolean): Unit = groupOps.set_clip_children(p, if on then 1 else 0)
  /** Remembers the children's current geometry as the base for resizing. */
  final def initSizes(): Unit = groupOps.init_sizes(p)
  /** Children's bounds as (x, y, right, bottom). */
  final def bounds: IndexedSeq[(Int, Int, Int, Int)] = children.map(c => (c.x, c.y, c.x + c.w, c.y + c.h))

  // For custom `draw` hooks of groups.
  final def drawChild(w: Widget): Unit        = groupOps.draw_child(p, w.widgetPtr)
  final def updateChild(w: Widget): Unit      = groupOps.update_child(p, w.widgetPtr)
  final def drawOutsideLabel(w: Widget): Unit = groupOps.draw_outside_label(p, w.widgetPtr)
  final def drawChildren(): Unit              = groupOps.draw_children(p)

/** Mixed into the generated `object Group`: `Group.current`, `Group.unparented`... */
trait GroupStatics:
  /** The group new widgets are added to, if any. */
  def current: Option[GroupExt] =
    App.checkThread(); Widget.fromRawGroup(group.Fl_Group_current().asInstanceOf[Ptr[Byte]])
  /** Sets (or with None clears) the current group. */
  def current_=(to: Option[GroupExt]): Unit = setCurrent(to)
  def setCurrent(to: Option[GroupExt]): Unit =
    App.checkThread(); group.Fl_Group_set_current(to.fold(null)(_.raw.asInstanceOf[Ptr[fltk.sys.Fl_Group]]))
  /** Runs `body` with no current group: widgets created inside have no parent. */
  def unparented[A](body: => A): A =
    App.checkThread()
    val saved = group.Fl_Group_current()
    group.Fl_Group_set_current(null)
    try body finally group.Fl_Group_set_current(saved)
