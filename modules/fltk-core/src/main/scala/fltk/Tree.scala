package fltk

import scala.collection.mutable
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.Raw
import fltk.sys.{tree as t, Fl_Tree, Fl_Tree_Item, Fl_Widget}

final class TreeItemDeletedException(what: String) extends IllegalStateException(s"$what was already deleted")

/** `Tree` (FLTK's `Fl_Tree`): a hierarchy of [[TreeItem]]s addressed by
  * menu-style paths ("Fruit/Apple"; escape '/' as "\\/").
  *
  * Items belong to the tree: removing an item (or clearing the tree) deletes
  * it and its children. Item handles know that: using one afterwards throws
  * [[TreeItemDeletedException]] instead of touching freed memory. That works
  * for deletions done through this API (`remove`, `clear`, `clearChildren`,
  * `TreeItem.removeChild`, `replace`, `setRoot`...), the only way items get
  * deleted short of deleting the tree; not for raw `fltk.sys` calls.
  *
  * In the tree's callback, [[callbackItem]] and [[callbackReason]] tell what
  * happened. The tree is a group: widgets created between `begin()` and
  * `end()` become its children (to put on items with `TreeItem.widget_=`).
  */
trait TreeMethods:
  self: Tree =>

  // --- item bookkeeping (see TreeItem) ---------------------------------------------
  // Deleting items bumps the epoch twice and records the death epoch of each
  // pointer: a handle is dead if its pointer died after the handle was made
  // (so a new item that reuses the address doesn't revive old handles).
  private[fltk] var itemEpoch                = 1L
  private[fltk] val deadItems                = mutable.LongMap.empty[Long]
  private[fltk] val derivedItems             = mutable.LongMap.empty[Unit] // made by TreeItem(...): cfltk's Fl_Tree_Item_Derived
  private[fltk] val itemData                 = mutable.LongMap.empty[Any]
  private[fltk] val itemDrawIds              = mutable.LongMap.empty[Long]
  private[fltk] val itemsWithIcon            = mutable.LongMap.empty[Unit]
  private var drawHooked                     = false

  private[fltk] def tp: Ptr[Fl_Tree] = raw.asInstanceOf[Ptr[Fl_Tree]]
  private[fltk] def item(r: Ptr[Fl_Tree_Item]): Option[TreeItem] =
    if r == null then None else Some(new TreeItem(this, r, itemEpoch))
  private[fltk] def itemDead(r: Ptr[Fl_Tree_Item], born: Long): Boolean =
    deadItems.get(r.toLong).exists(_ > born)
  private[fltk] def own(i: TreeItem): Ptr[Fl_Tree_Item] =
    if i.tree ne this then throw IllegalArgumentException(s"$i belongs to another tree")
    i.ip

  /** Forgets `r`'s descendants (and `r` if `self`) before FLTK deletes them. */
  private[fltk] def forgetSubtree(r: Ptr[Fl_Tree_Item], includeSelf: Boolean): Unit =
    if r != null then
      itemEpoch += 1
      val death = itemEpoch
      // FLTK's clear() and remove() leave `callback_item()` pointing at the
      // deleted item (src/Fl_Tree.cxx#L917-L940): null it, so `callbackItem`
      // can't hand out freed memory.
      val cbItem = t.Fl_Tree_callback_item(tp)
      def go(x: Ptr[Fl_Tree_Item]): Unit =
        val n = t.Fl_Tree_Item_children(x)
        var i = 0
        while i < n do { go(t.Fl_Tree_Item_child(x, i)); i += 1 }
        val k = x.toLong
        // cfltk gives FLTK a copy of an item icon, which FLTK never frees:
        // setting none makes cfltk delete it.
        if itemsWithIcon.remove(k).isDefined then t.Fl_Tree_Item_set_usericon(x, null)
        itemDrawIds.remove(k).foreach(TreeItem.drawFns.remove)
        itemData.remove(k)
        derivedItems.remove(k)
        deadItems(k) = death
        if x == cbItem then t.Fl_Tree_set_callback_item(tp, null)
      if includeSelf then go(r)
      else
        val n = t.Fl_Tree_Item_children(r)
        (0 until n).map(t.Fl_Tree_Item_child(r, _)).foreach(go)
      itemEpoch += 1

  private[fltk] def hookDrawCleanup(): Unit =
    if !drawHooked then
      drawHooked = true
      onDelete(() => itemDrawIds.values.foreach(TreeItem.drawFns.remove))

  private def withPath[A](path: String)(f: CString => A): A =
    val q = tp
    Zone(f(toCString(path)))
  private def b(v: Boolean) = if v then 1 else 0

  // --- structure ----------------------------------------------------------------------
  /** Makes the tree the current group (for item widgets). */
  def begin(): Unit = t.Fl_Tree_begin(tp)
  def end(): Unit   = t.Fl_Tree_end(tp)
  /** Prints the tree to stdout (debugging). */
  def showSelf(): Unit = t.Fl_Tree_show_self(tp)
  def setRootLabel(label: String): Unit = withPath(label)(t.Fl_Tree_root_label(tp, _))
  def root: Option[TreeItem] = item(t.Fl_Tree_root(tp))
  /** Replaces the whole tree (deleting the old items) with `newRoot`, an item
    * made with `TreeItem(tree, label)`; None leaves the tree empty.
    */
  def root_=(newRoot: Option[TreeItem]): Unit = setRoot(newRoot)
  def setRoot(newRoot: Option[TreeItem]): Unit =
    val n = newRoot.fold(null)(own)
    forgetSubtree(t.Fl_Tree_root(tp), includeSelf = true)
    t.Fl_Tree_set_root(tp, n)
  /** Adds an item (and missing parents) by path; returns it. */
  def add(path: String): Option[TreeItem] = item(withPath(path)(t.Fl_Tree_add(tp, _)))
  /** Adds an item made with `TreeItem(tree, label)` at `path`. */
  def addItem(path: String, it: TreeItem): Option[TreeItem] =
    val i = own(it)
    item(withPath(path)(t.Fl_Tree_add_item(tp, _, i)))
  def addToParent(parent: TreeItem, name: String): Option[TreeItem] =
    val pi = own(parent)
    item(withPath(name)(t.Fl_Tree_add_to_parent(tp, pi, _)))
  /** Inserts a sibling just above `above`. */
  def insertAbove(above: TreeItem, name: String): Option[TreeItem] =
    val a = own(above)
    item(withPath(name)(t.Fl_Tree_insert_above(tp, a, _)))
  /** Inserts a child of `parent` at index `pos`. */
  def insert(parent: TreeItem, name: String, pos: Int): Option[TreeItem] =
    val pi = own(parent)
    item(withPath(name)(t.Fl_Tree_insert(tp, pi, _, pos)))
  /** Deletes an item and its children (the root: everything). False if it isn't in the tree. */
  def remove(it: TreeItem): Boolean =
    val i = own(it)
    val inTree = i == t.Fl_Tree_root(tp) || t.Fl_Tree_Item_parent(i) != null
    if inTree then forgetSubtree(i, includeSelf = true)
    t.Fl_Tree_remove(tp, i) == 0
  /** Deletes every item, the root too. */
  def clear(): Unit =
    forgetSubtree(t.Fl_Tree_root(tp), includeSelf = true)
    t.Fl_Tree_clear(tp)
  def clearChildren(it: TreeItem): Unit =
    val i = own(it)
    forgetSubtree(i, includeSelf = false)
    t.Fl_Tree_clear_children(tp, i)

  // --- finding & walking --------------------------------------------------------------
  def findItem(path: String): Option[TreeItem] = item(withPath(path)(t.Fl_Tree_find_item_mut(tp, _)))
  /** The item under the mouse (in a handle hook); `yOnly` ignores x. */
  def findClicked(yOnly: Boolean = false): Option[TreeItem] = item(t.Fl_Tree_find_clicked(tp, b(yOnly)))
  def first: Option[TreeItem] = item(t.Fl_Tree_first(tp))
  def last: Option[TreeItem]  = item(t.Fl_Tree_last(tp))
  def firstVisibleItem: Option[TreeItem] = item(t.Fl_Tree_first_visible_item(tp))
  def lastVisibleItem: Option[TreeItem]  = item(t.Fl_Tree_last_visible_item(tp))
  /** The item after `it` in depth-first order (opened or not). */
  def next(it: TreeItem): Option[TreeItem] = item(t.Fl_Tree_next(tp, own(it)))
  def prev(it: TreeItem): Option[TreeItem] = item(t.Fl_Tree_prev(tp, own(it)))
  /** Next visible item in direction `dir` (Key.Up / Key.Down). */
  def nextVisibleItem(start: TreeItem, dir: Key): Option[TreeItem] =
    item(t.Fl_Tree_next_visible_item(tp, own(start), dir.code))
  def nextItem(it: TreeItem, dir: Key, visible: Boolean): Option[TreeItem] =
    item(t.Fl_Tree_next_item(tp, own(it), dir.code, b(visible)))
  def firstSelectedItem: Option[TreeItem] = item(t.Fl_Tree_first_selected_item(tp))
  def lastSelectedItem: Option[TreeItem]  = item(t.Fl_Tree_last_selected_item(tp))
  def nextSelectedItem(it: TreeItem, dir: Key): Option[TreeItem] =
    item(t.Fl_Tree_next_selected_item(tp, own(it), dir.code))
  /** All items, depth-first (Rust's `get_items`). */
  def items: IndexedSeq[TreeItem] =
    Iterator.iterate(first)(_.flatMap(next)).takeWhile(_.isDefined).flatten.toIndexedSeq
  /** Selected items, top to bottom (Rust's `get_selected_items`). */
  def selectedItems: IndexedSeq[TreeItem] =
    Iterator.iterate(firstSelectedItem)(_.flatMap(nextSelectedItem(_, Key(0xff54)))).takeWhile(_.isDefined).flatten.toIndexedSeq
  /** The item's path ("Fruit/Apple"), None if it isn't in this tree. */
  def itemPathname(it: TreeItem): Option[String] =
    val i = own(it)
    val q = tp
    Zone {
      // cfltk copies into the buffer with strncpy without a terminator, from
      // a 256-byte buffer of its own: ours must be zeroed and that big.
      val buf = alloc[CChar](257)
      if t.Fl_Tree_item_pathname(q, buf, 256, i) == 0 then Some(fromCString(buf)) else None
    }

  // --- open/close & selection ---------------------------------------------------------
  /** Opens the item at `path`: true if found. */
  def open(path: String, doCallback: Boolean = false): Boolean = withPath(path)(t.Fl_Tree_open(tp, _, b(doCallback))) >= 0
  def openToggle(it: TreeItem, doCallback: Boolean = false): Unit = t.Fl_Tree_open_toggle(tp, own(it), b(doCallback))
  /** Closes the item at `path`: true if found. NB: cfltk always runs the callback. */
  def close(path: String): Boolean = withPath(path)(t.Fl_Tree_close(tp, _, 1)) >= 0
  def isOpen(path: String): Boolean  = withPath(path)(t.Fl_Tree_is_open(tp, _)) == 1
  def isClose(path: String): Boolean = withPath(path)(t.Fl_Tree_is_close(tp, _)) == 1
  /** Selects the item at `path`: true if found. */
  def select(path: String, doCallback: Boolean = false): Boolean = withPath(path)(t.Fl_Tree_select(tp, _, b(doCallback))) >= 0
  def selectToggle(it: TreeItem, doCallback: Boolean = false): Unit = t.Fl_Tree_select_toggle(tp, own(it), b(doCallback))
  def deselect(path: String, doCallback: Boolean = false): Boolean = withPath(path)(t.Fl_Tree_deselect(tp, _, b(doCallback))) >= 0
  /** Deselects `it` and its children (None: everything); returns how many changed. */
  def deselectAll(it: Option[TreeItem] = None, doCallback: Boolean = false): Int =
    t.Fl_Tree_deselect_all(tp, it.fold(null)(own), b(doCallback))
  /** Selects `it` and its children (None: everything); returns how many changed. */
  def selectAll(it: Option[TreeItem] = None, doCallback: Boolean = false): Int =
    t.Fl_Tree_select_all(tp, it.fold(null)(own), b(doCallback))
  /** Selects only `it`; returns how many items changed. */
  def selectOnly(it: TreeItem, doCallback: Boolean = false): Int = t.Fl_Tree_select_only(tp, own(it), b(doCallback))
  def extendSelectionDir(from: TreeItem, to: TreeItem, dir: Key, select: TreeItemSelect, visible: Boolean): Int =
    t.Fl_Tree_extend_selection_dir(tp, own(from), own(to), dir.code, select.code, b(visible))
  def extendSelection(from: TreeItem, to: TreeItem, select: TreeItemSelect, visible: Boolean): Int =
    t.Fl_Tree_extend_selection(tp, own(from), own(to), select.code, b(visible))
  def isSelected(path: String): Boolean = withPath(path)(t.Fl_Tree_is_selected(tp, _)) == 1
  /** The item with the keyboard focus. */
  def itemFocus: Option[TreeItem] = item(t.Fl_Tree_get_item_focus(tp))
  def itemFocus_=(it: TreeItem): Unit = setItemFocus(it)
  def setItemFocus(it: TreeItem): Unit = t.Fl_Tree_set_item_focus(tp, own(it))

  // --- callback info ------------------------------------------------------------------
  /** In the callback: the item it's about. */
  def callbackItem: Option[TreeItem] = item(t.Fl_Tree_callback_item(tp))
  def callbackItem_=(it: TreeItem): Unit = setCallbackItem(it)
  def setCallbackItem(it: TreeItem): Unit = t.Fl_Tree_set_callback_item(tp, own(it))
  /** In the callback: why it runs. */
  def callbackReason: TreeReason = TreeReason(t.Fl_Tree_callback_reason(tp))
  def callbackReason_=(r: TreeReason): Unit = setCallbackReason(r)
  def setCallbackReason(r: TreeReason): Unit = t.Fl_Tree_set_callback_reason(tp, r.code)

  // --- looks --------------------------------------------------------------------------
  /** Defaults for new items. */
  def itemLabelFont: Font = Font(t.Fl_Tree_item_labelfont(tp))
  def itemLabelFont_=(f: Font): Unit = t.Fl_Tree_set_item_labelfont(tp, f.code)
  def itemLabelSize: Int = t.Fl_Tree_item_labelsize(tp)
  def itemLabelSize_=(s: Int): Unit = t.Fl_Tree_set_item_labelsize(tp, s)
  def itemLabelFgColor: Color = Color(t.Fl_Tree_item_labelfgcolor(tp).toInt)
  def itemLabelFgColor_=(c: Color): Unit = t.Fl_Tree_set_item_labelfgcolor(tp, c.code.toUInt)
  def itemLabelBgColor: Color = Color(t.Fl_Tree_item_labelbgcolor(tp).toInt)
  def itemLabelBgColor_=(c: Color): Unit = t.Fl_Tree_set_item_labelbgcolor(tp, c.code.toUInt)
  def connectorColor: Color = Color(t.Fl_Tree_connectorcolor(tp).toInt)
  def connectorColor_=(c: Color): Unit = t.Fl_Tree_set_connectorcolor(tp, c.code.toUInt)
  def marginLeft: Int = t.Fl_Tree_marginleft(tp)
  def marginLeft_=(v: Int): Unit = t.Fl_Tree_set_marginleft(tp, v)
  def marginTop: Int = t.Fl_Tree_margintop(tp)
  def marginTop_=(v: Int): Unit = t.Fl_Tree_set_margintop(tp, v)
  def marginBottom: Int = t.Fl_Tree_marginbottom(tp)
  def marginBottom_=(v: Int): Unit = t.Fl_Tree_set_marginbottom(tp, v)
  def lineSpacing: Int = t.Fl_Tree_linespacing(tp)
  def lineSpacing_=(v: Int): Unit = t.Fl_Tree_set_linespacing(tp, v)
  def openChildMarginBottom: Int = t.Fl_Tree_openchild_marginbottom(tp)
  def openChildMarginBottom_=(v: Int): Unit = t.Fl_Tree_set_openchild_marginbottom(tp, v)
  def userIconMarginLeft: Int = t.Fl_Tree_usericonmarginleft(tp)
  def userIconMarginLeft_=(v: Int): Unit = t.Fl_Tree_set_usericonmarginleft(tp, v)
  def labelMarginLeft: Int = t.Fl_Tree_labelmarginleft(tp)
  def labelMarginLeft_=(v: Int): Unit = t.Fl_Tree_set_labelmarginleft(tp, v)
  def widgetMarginLeft: Int = t.Fl_Tree_widgetmarginleft(tp)
  def widgetMarginLeft_=(v: Int): Unit = t.Fl_Tree_set_widgetmarginleft(tp, v)
  def connectorWidth: Int = t.Fl_Tree_connectorwidth(tp)
  def connectorWidth_=(v: Int): Unit = t.Fl_Tree_set_connectorwidth(tp, v)
  def connectorStyle: TreeConnectorStyle = TreeConnectorStyle(t.Fl_Tree_connectorstyle(tp))
  def connectorStyle_=(s: TreeConnectorStyle): Unit = t.Fl_Tree_set_connectorstyle(tp, s.code)
  /** Whether items get [+]/[-] open/close buttons. */
  def showCollapse: Boolean = t.Fl_Tree_showcollapse(tp) != 0
  def showCollapse_=(on: Boolean): Unit = t.Fl_Tree_set_showcollapse(tp, b(on))
  def showRoot: Boolean = t.Fl_Tree_showroot(tp) != 0
  def showRoot_=(on: Boolean): Unit = t.Fl_Tree_set_showroot(tp, b(on))
  /** How new items are sorted when added. */
  def sortOrder: TreeSort = TreeSort(t.Fl_Tree_sortorder(tp))
  def sortOrder_=(s: TreeSort): Unit = t.Fl_Tree_set_sortorder(tp, s.code)
  /** Box drawn behind selected items (Rust's `select_frame`). */
  def selectBox: BoxType = BoxType(t.Fl_Tree_selectbox(tp))
  def selectBox_=(bx: BoxType): Unit = t.Fl_Tree_set_selectbox(tp, bx.code)
  def selectMode: TreeSelect = TreeSelect(t.Fl_Tree_selectmode(tp))
  def selectMode_=(m: TreeSelect): Unit = t.Fl_Tree_set_selectmode(tp, m.code)
  def itemReselectMode: TreeItemReselectMode = TreeItemReselectMode(t.Fl_Tree_item_reselect_mode(tp))
  def itemReselectMode_=(m: TreeItemReselectMode): Unit = t.Fl_Tree_set_item_reselect_mode(tp, m.code)
  def itemDrawMode: TreeItemDrawMode = TreeItemDrawMode(t.Fl_Tree_item_draw_mode(tp))
  def itemDrawMode_=(m: TreeItemDrawMode): Unit = t.Fl_Tree_set_item_draw_mode(tp, m.code)

  /** Default icon of items (a copy, yours to close). */
  def userIcon: Option[Image] = Image.wrap(t.Fl_Tree_usericon(tp), owned = true)
  /** FLTK keeps a copy, so `img` can be closed afterwards. */
  def userIcon_=(img: Option[Image]): Unit = setUserIcon(img)
  def setUserIcon(img: Option[Image]): Unit = { val q = tp; Image.unshared(img)(t.Fl_Tree_set_usericon(q, _)) }
  def openIcon: Option[Image] = Image.wrap(t.Fl_Tree_openicon(tp), owned = true)
  /** The "open" ([+]) button image; FLTK keeps a copy. (cfltk can't reset it to
    * the default, and it leaks the previous copy.)
    */
  def openIcon_=(img: Image): Unit = setOpenIcon(img)
  def setOpenIcon(img: Image): Unit = { val q = tp; Image.unshared(Some(img))(t.Fl_Tree_set_openicon(q, _)) }
  def closeIcon: Option[Image] = Image.wrap(t.Fl_Tree_closeicon(tp), owned = true)
  def closeIcon_=(img: Image): Unit = setCloseIcon(img)
  def setCloseIcon(img: Image): Unit = { val q = tp; Image.unshared(Some(img))(t.Fl_Tree_set_closeicon(q, _)) }

  // --- geometry & scrolling -----------------------------------------------------------
  def calcDimensions(): Unit = t.Fl_Tree_calc_dimensions(tp)
  def calcTree(): Unit = t.Fl_Tree_calc_tree(tp)
  def recalcTree(): Unit = t.Fl_Tree_recalc_tree(tp)
  def displayed(it: TreeItem): Boolean = t.Fl_Tree_displayed(tp, own(it)) != 0
  /** Scrolls so that `it` is `yOffset` pixels below the top. */
  def showItem(it: TreeItem, yOffset: Int): Unit = t.Fl_Tree_show_item(tp, own(it), yOffset)
  def showItemTop(it: TreeItem): Unit    = t.Fl_Tree_show_item_top(tp, own(it))
  def showItemMiddle(it: TreeItem): Unit = t.Fl_Tree_show_item_middle(tp, own(it))
  def showItemBottom(it: TreeItem): Unit = t.Fl_Tree_show_item_bottom(tp, own(it))
  /** Scrolls `it` into view, centered if it wasn't visible. */
  def display(it: TreeItem): Unit = t.Fl_Tree_display(tp, own(it))
  def vposition: Int = t.Fl_Tree_vposition(tp)
  def vposition_=(pos: Int): Unit = t.Fl_Tree_set_vposition(tp, pos)
  def hposition: Int = t.Fl_Tree_hposition(tp)
  def hposition_=(pos: Int): Unit = t.Fl_Tree_set_hposition(tp, pos)
  /** True if `w` is one of the tree's own scrollbars. */
  def isScrollbar(w: Widget): Boolean = t.Fl_Tree_is_scrollbar(tp, w.widgetPtr) != 0
  def scrollbarSize: Int = t.Fl_Tree_scrollbar_size(tp)
  def scrollbarSize_=(s: Int): Unit = t.Fl_Tree_set_scrollbar_size(tp, s)
  def isVscrollVisible: Boolean = t.Fl_Tree_is_vscroll_visible(tp) != 0
  def isHscrollVisible: Boolean = t.Fl_Tree_is_hscroll_visible(tp) != 0

/** An item of a [[Tree]] (FLTK's `Fl_Tree_Item`). A handle: the item belongs
  * to the tree, and the handle throws [[TreeItemDeletedException]] once the
  * item is deleted (see [[Tree]]). Two handles to the same item are `==`.
  */
final class TreeItem private[fltk] (val tree: Tree, private val ptr0: Ptr[Fl_Tree_Item], private val born: Long):
  /** True once the item (or its tree) is gone. */
  def isDeleted: Boolean = { App.checkThread(); tree.isDeleted || tree.itemDead(ptr0, born) }
  private[fltk] def ip: Ptr[Fl_Tree_Item] =
    if isDeleted then throw TreeItemDeletedException(toString)
    ptr0
  /** The C++ pointer, for calling `fltk.sys` directly. */
  def raw: Ptr[Fl_Tree_Item] = ip

  private def alive: Boolean = !tree.isDeleted && !tree.itemDead(ptr0, born)
  /** The same live item. A handle of a deleted item equals only itself, not a
    * new item at the same address (regress/handle_address_reuse).
    */
  override def equals(o: Any): Boolean = o match
    case i: TreeItem => (i eq this) || (i.ptr0 == ptr0 && (i.tree eq tree) && alive && i.alive)
    case _           => false
  override def hashCode: Int = ptr0.toLong.hashCode
  override def toString: String = s"TreeItem@${java.lang.Long.toHexString(ptr0.toLong)}"

  private def item(r: Ptr[Fl_Tree_Item]) = tree.item(r)
  private def b(v: Boolean) = if v then 1 else 0

  // --- label & looks ----------------------------------------------------------------
  def label: String =
    // A copy made with new[]; freed with free: a new[]/free mismatch that the
    // macOS allocator tolerates (FINDINGS 2.7; fltk-rs leaks it instead).
    val c = t.Fl_Tree_Item_label(ip)
    try fromCString(c) finally fltk.sys.term.Fl_free_str(c)
  def label_=(s: String): Unit = { val q = ip; Zone(t.Fl_Tree_set_Item_label(q, toCString(s))); tree.redraw() }
  def labelFont: Font = Font(t.Fl_Tree_Item_labelfont(ip))
  def labelFont_=(f: Font): Unit = t.Fl_Tree_Item_set_labelfont(ip, f.code)
  def labelSize: Int = t.Fl_Tree_Item_labelsize(ip)
  def labelSize_=(s: Int): Unit = t.Fl_Tree_Item_set_labelsize(ip, s)
  def labelFgColor: Color = Color(t.Fl_Tree_Item_labelfgcolor(ip).toInt)
  def labelFgColor_=(c: Color): Unit = t.Fl_Tree_Item_set_labelfgcolor(ip, c.code.toUInt)
  def labelColor: Color = Color(t.Fl_Tree_Item_labelcolor(ip).toInt)
  def labelColor_=(c: Color): Unit = t.Fl_Tree_Item_set_labelcolor(ip, c.code.toUInt)
  def labelBgColor: Color = Color(t.Fl_Tree_Item_labelbgcolor(ip).toInt)
  def labelBgColor_=(c: Color): Unit = t.Fl_Tree_Item_set_labelbgcolor(ip, c.code.toUInt)
  /** The item's icon (a copy, yours to close). */
  def userIcon: Option[Image] = Image.wrap(t.Fl_Tree_Item_usericon(ip), owned = true)
  /** FLTK keeps a copy (freed when the item is deleted through this API). */
  def setUserIcon(img: Option[Image]): Unit =
    val q = ip
    Image.unshared(img)(t.Fl_Tree_Item_set_usericon(q, _))
    if img.isDefined then tree.itemsWithIcon(q.toLong) = () else tree.itemsWithIcon.remove(q.toLong)
  /** A widget shown on the item (create it inside the tree: `tree.begin()` ... `tree.end()`). */
  def widget: Option[Widget] = Widget.fromRaw(t.Fl_Tree_Item_widget(ip))
  def widget_=(w: Option[Widget]): Unit = t.Fl_Tree_Item_set_widget(ip, w.fold(null)(_.widgetPtr))

  // --- geometry (valid once drawn) ----------------------------------------------------
  def x: Int = t.Fl_Tree_Item_x(ip)
  def y: Int = t.Fl_Tree_Item_y(ip)
  def w: Int = t.Fl_Tree_Item_w(ip)
  def h: Int = t.Fl_Tree_Item_h(ip)
  def labelX: Int = t.Fl_Tree_Item_label_x(ip)
  def labelY: Int = t.Fl_Tree_Item_label_y(ip)
  def labelW: Int = t.Fl_Tree_Item_label_w(ip)
  def labelH: Int = t.Fl_Tree_Item_label_h(ip)
  /** Prints the item and its children (debugging). */
  def showSelf(indent: String = ""): Unit = { val q = ip; Zone(t.Fl_Tree_Item_show_self(q, toCString(indent))) }

  // --- user data ----------------------------------------------------------------------
  /** Any value attached to the item; dropped when the item is deleted. */
  def userData: Option[Any] = tree.itemData.get(ip.toLong)
  def userData_=(v: Any): Unit = tree.itemData(ip.toLong) = v
  def userDataAs[A](using ct: scala.reflect.ClassTag[A]): Option[A] = userData.collect { case a: A => a }

  // --- children -----------------------------------------------------------------------
  def childCount: Int = t.Fl_Tree_Item_children(ip)
  def child(i: Int): Option[TreeItem] = if i < 0 || i >= childCount then None else item(t.Fl_Tree_Item_child(ip, i))
  def children: IndexedSeq[TreeItem] = (0 until childCount).flatMap(child)
  def hasChildren: Boolean = t.Fl_Tree_Item_has_children(ip) != 0
  /** Index of the child labelled `name`. */
  def findChild(name: String): Option[Int] =
    val q = ip
    Some(Zone(t.Fl_Tree_Item_find_child(q, toCString(name)))).filter(_ >= 0)
  def findChildItem(name: String): Option[TreeItem] =
    val q = ip
    item(Zone(t.Fl_Tree_Item_find_child_item(q, toCString(name))))
  /** Deletes the child labelled `name` (and its children). False if none. */
  def removeChild(name: String): Boolean =
    val q = ip
    Zone {
      val c = toCString(name)
      val k = t.Fl_Tree_Item_find_child_item(q, c)
      if k == null then false
      else
        tree.forgetSubtree(k, includeSelf = true)
        t.Fl_Tree_Item_remove_child(q, c) == 0
    }
  /** Deletes all children. */
  def clearChildren(): Unit =
    val q = ip
    tree.forgetSubtree(q, includeSelf = false)
    t.Fl_Tree_Item_clear_children(q)
  def swapChildren(a: TreeItem, c: TreeItem): Boolean = t.Fl_Tree_Item_swap_children(ip, tree.own(a), tree.own(c)) == 0
  /** Puts `newItem` (made with `TreeItem(tree, label)`) in this item's place,
    * deleting this item and its children. Returns the new item.
    */
  def replace(newItem: TreeItem): Option[TreeItem] =
    val (q, n) = (ip, tree.own(newItem))
    tree.forgetSubtree(if t.Fl_Tree_Item_parent(q) == null then t.Fl_Tree_root(tree.tp) else q, includeSelf = true)
    item(t.Fl_Tree_Item_replace(q, n))
  /** Replaces the child `old` (deleted) with `newItem`. */
  def replaceChild(old: TreeItem, newItem: TreeItem): Option[TreeItem] =
    val (q, o, n) = (ip, tree.own(old), tree.own(newItem))
    if t.Fl_Tree_Item_parent(o) != q then None
    else
      tree.forgetSubtree(o, includeSelf = true)
      item(t.Fl_Tree_Item_replace_child(q, o, n))
  /** Detaches child `index` without deleting it: it's yours to `reparent`. */
  def deparent(index: Int): Option[TreeItem] =
    if index < 0 || index >= childCount then None else item(t.Fl_Tree_Item_deparent(ip, index))
  /** Attaches a detached item as child `index`. */
  def reparent(newChild: TreeItem, index: Int): Boolean = t.Fl_Tree_Item_reparent(ip, tree.own(newChild), index) == 0
  /** Moves child `from` to index `to`. */
  def moveItem(to: Int, from: Int): Boolean = t.Fl_Tree_Item_move(ip, to, from) == 0
  /** Moves this item above/below `other`, or into it at `pos`. */
  def moveAbove(other: TreeItem): Boolean = t.Fl_Tree_Item_move_above(ip, tree.own(other)) == 0
  def moveBelow(other: TreeItem): Boolean = t.Fl_Tree_Item_move_below(ip, tree.own(other)) == 0
  def moveInto(other: TreeItem, pos: Int = 0): Boolean = t.Fl_Tree_Item_move_into(ip, tree.own(other), pos) == 0
  def depth: Int = t.Fl_Tree_Item_depth(ip)

  // --- navigation ---------------------------------------------------------------------
  def parent: Option[TreeItem] = item(t.Fl_Tree_Item_parent(ip))
  /** Next item depth-first (opened or not). */
  def next: Option[TreeItem] = item(t.Fl_Tree_Item_next(ip))
  def prev: Option[TreeItem] = item(t.Fl_Tree_Item_prev(ip))
  def nextSibling: Option[TreeItem] = item(t.Fl_Tree_Item_next_sibling(ip))
  def prevSibling: Option[TreeItem] = item(t.Fl_Tree_Item_prev_sibling(ip))

  // --- state --------------------------------------------------------------------------
  def open(): Unit  = { t.Fl_Tree_Item_open(ip); tree.redraw() }
  def close(): Unit = { t.Fl_Tree_Item_close(ip); tree.redraw() }
  def isOpen: Boolean  = t.Fl_Tree_Item_is_open(ip) != 0
  def isClose: Boolean = t.Fl_Tree_Item_is_close(ip) != 0
  def openToggle(): Unit = { t.Fl_Tree_Item_open_toggle(ip); tree.redraw() }
  /** Selects (or deselects) just this item; no callback. */
  def select(on: Boolean = true): Unit = { t.Fl_Tree_Item_select(ip, b(on)); tree.redraw() }
  def selectToggle(): Unit = { t.Fl_Tree_Item_select_toggle(ip); tree.redraw() }
  /** Selects this item and its children; returns how many changed. */
  def selectAll(): Int = { val n = t.Fl_Tree_Item_select_all(ip); tree.redraw(); n }
  def deselect(): Unit = { t.Fl_Tree_Item_deselect(ip); tree.redraw() }
  def deselectAll(): Int = { val n = t.Fl_Tree_Item_deselect_all(ip); tree.redraw(); n }
  def isSelected: Boolean = t.Fl_Tree_Item_is_selected(ip) != 0
  def isRoot: Boolean = t.Fl_Tree_Item_is_root(ip) != 0
  /** Visible: all its parents are open. */
  def isVisible: Boolean = t.Fl_Tree_Item_is_visible(ip) != 0
  def isActive: Boolean = t.Fl_Tree_Item_is_active(ip) != 0
  /** Active, and all its parents too. */
  def isActivated: Boolean = t.Fl_Tree_Item_is_activated(ip) != 0
  def activate(on: Boolean = true): Unit = { t.Fl_Tree_Item_activate(ip, b(on)); tree.redraw() }
  def deactivate(): Unit = activate(false)

  /** Custom drawing of the item's content (label area), for items made with
    * `TreeItem(tree, label)`. `f(item, render)` draws when `render` is true
    * (FLTK also calls it with false to measure) and returns the x where the
    * content ends. Exceptions go to `App.onError`.
    */
  def drawItemContent(f: (TreeItem, Boolean) => Int): Unit =
    val q = ip
    if !tree.derivedItems.contains(q.toLong) then
      throw UnsupportedOperationException("drawItemContent needs an item made with TreeItem(tree, label)")
    tree.hookDrawCleanup()
    val id = tree.itemDrawIds.getOrElseUpdate(q.toLong, TreeItem.newId())
    TreeItem.drawFns(id) = (tree, f)
    t.Fl_Tree_Item_draw_item_content(q, TreeItem.onDrawContent, BrowserExt.idPtr(id))

object TreeItem:
  /** A new detached item, to add with `tree.addItem(path, item)` (or
    * `setRoot`, `replace`...). Only such items support `drawItemContent`.
    * It's yours until added: a detached item that's never added leaks.
    */
  def apply(tree: Tree, label: String): TreeItem =
    val q = tree.tp
    val r = Zone(t.Fl_Tree_Item_new(q, toCString(label)))
    tree.derivedItems(r.toLong) = ()
    tree.item(r).get

  private[fltk] val drawFns = mutable.LongMap.empty[(Tree, (TreeItem, Boolean) => Int)]
  private var lastId        = 0L
  private[fltk] def newId(): Long = { lastId += 1; lastId }

  private[fltk] val onDrawContent: CFuncPtr3[Ptr[Fl_Tree_Item], CInt, Ptr[Byte], CInt] =
    CFuncPtr3.fromScalaFunction { (r: Ptr[Fl_Tree_Item], render: CInt, d: Ptr[Byte]) =>
      // Fallback: where FLTK's own content (the label) ends.
      Callbacks.guard(t.Fl_Tree_Item_label_x(r) + t.Fl_Tree_Item_label_w(r)) {
        TreeItem.drawFns.get(d.toLong) match
          case Some((tr, f)) if !tr.isDeleted => tr.item(r).fold(0)(f(_, render != 0))
          case _                              => t.Fl_Tree_Item_label_x(r) + t.Fl_Tree_Item_label_w(r)
      }
    }
