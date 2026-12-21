package fltk

import scala.collection.mutable
import scala.scalanative.runtime.{fromRawPtr, Intrinsics}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{menu as m, Fl_Menu_Item, Fl_Widget}

final class StaleMenuItemException(what: String)
    extends IllegalStateException(s"$what: its menu changed (add/insert/remove/clear) since it was obtained; get it again")

/** An entry of a menu (FLTK's `Fl_Menu_Item`, Rust's `MenuItem`).
  *
  * Menu items are not widgets: they are elements of a C array. Two kinds:
  *  - items of a menu widget (from `menu.at(i)`, `findItem`, `mvalue`...):
  *    borrowed views into the widget's array. FLTK moves that array when the
  *    menu changes, so a handle becomes *stale* after `add`, `insert`,
  *    `remove`, `clear`, `setMenu` on its menu: using it then throws
  *    [[StaleMenuItemException]] instead of touching freed memory.
  *  - standalone arrays made with `MenuItem(labels*)`, for `popup`/`pulldown`
  *    without a menu widget: owned by you, freed by `close()`. Items reached
  *    through `at`/`next` share the array and die with it.
  *
  * Callbacks are kept in a registry: the C side only holds an integer id. They
  * are freed when the item goes away (remove/clear of its menu, the menu's
  * deletion, `close()` of the array), see [[MenuItem.liveCallbacks]].
  */
final class MenuItem private[fltk] (private[fltk] val ptr0: Ptr[Fl_Menu_Item], private[fltk] val owner: MenuItem.Owner, gen: Long):
  private[fltk] def check(): Unit =
    App.checkThread()
    owner match
      case MenuItem.Owner.Of(menu) =>
        menu.check()
        if menu.menuGeneration != gen then throw StaleMenuItemException(toString)
      case MenuItem.Owner.Array(a) =>
        if a.closed then throw IllegalStateException(s"$this: its MenuItem array was closed")

  /** The C pointer (for `fltk.sys`). */
  def raw: Ptr[Fl_Menu_Item] = { check(); ptr0 }
  private def p: Ptr[Fl_Menu_Item] = raw

  /** False once its menu changed or its array was closed. */
  def isValid: Boolean =
    owner match
      case MenuItem.Owner.Of(menu) => !menu.isDeleted && menu.menuGeneration == gen
      case MenuItem.Owner.Array(a) => !a.closed

  /** The same item of an unchanged menu. A stale handle equals only itself, not
    * whatever item later sits at its address (regress/handle_address_reuse).
    */
  override def equals(o: Any): Boolean = o match
    case i: MenuItem => (i eq this) || (i.ptr0 == ptr0 && isValid && i.isValid)
    case _           => false
  override def hashCode: Int = ptr0.toLong.hashCode
  override def toString: String = s"MenuItem@${java.lang.Long.toHexString(ptr0.toLong)}"

  private def sibling(q: Ptr[Fl_Menu_Item]): Option[MenuItem] =
    if q == null then None else Some(new MenuItem(q, owner, gen))

  // --- label & looks ---------------------------------------------------------
  /** The label; None for the terminator of a (sub)menu. */
  def label: Option[String] = NativeStrings.borrowed(m.Fl_Menu_Item_label(p))
  /** Sets the label. FLTK keeps the pointer, so it's a malloc'd copy that
    * FLTK frees with the menu (for `add`-built menus); the previous label is
    * not freed (as in Rust: small leak per relabel).
    */
  def label_=(s: String): Unit = { val q = p; m.Fl_Menu_Item_set_label(q, NativeStrings.strdup(s)) }
  def labelType: LabelType            = LabelType(m.Fl_Menu_Item_label_type(p))
  def labelType_=(t: LabelType): Unit = m.Fl_Menu_Item_set_label_type(p, t.code)
  def labelColor: Color               = Color(m.Fl_Menu_Item_label_color(p).toInt)
  def labelColor_=(c: Color): Unit    = m.Fl_Menu_Item_set_label_color(p, c.code.toUInt)
  def labelFont: Font                 = Font(m.Fl_Menu_Item_label_font(p))
  def labelFont_=(f: Font): Unit      = m.Fl_Menu_Item_set_label_font(p, f.code)
  def labelSize: Int                  = m.Fl_Menu_Item_label_size(p)
  def labelSize_=(sz: Int): Unit      = m.Fl_Menu_Item_set_label_size(p, math.max(1, sz))
  /** Sets the shortcut (cfltk has no getter). */
  def setShortcut(s: Shortcut): Unit  = m.Fl_Menu_Item_set_shortcut(p, s.code)
  /** Replaces all flags (FL_MENU_TOGGLE, FL_MENU_VALUE, FL_SUBMENU...). */
  def setFlag(f: MenuFlag): Unit      = m.Fl_Menu_Item_set_flag(p, f.code)
  /** Shows `img` (FLTK copies it) next to the label; None removes it. */
  def addImage(img: Option[Image], onLeft: Boolean): Unit =
    m.Fl_Menu_Item_add_image(p, img.fold(null)(_.raw.asInstanceOf[Ptr[Byte]]), if onLeft then 1 else 0)
  /** Shows `img` instead of the label: FLTK's `Fl_Menu_Item::image`, an
    * `FL_IMAGE_LABEL` (for an image and a text, see [[addImage]]). FLTK keeps
    * the image's pointer and never frees it (`Fl_Menu_::clear` skips image
    * labels, src/Fl_Menu_.cxx), so this gives it a copy that lives as long as
    * the process: `img` can be closed. The replaced text isn't freed (FLTK's
    * examples/howto-menu-with-images.cxx frees it first): as with `label_=`, a
    * small leak per call.
    */
  def setImage(img: Image): Unit =
    val kept = img.copy() // never closed: FLTK uses it for as long as the item exists
    m.Fl_Menu_Item_image(p, kept.raw.asInstanceOf[Ptr[Byte]])

  // --- state -----------------------------------------------------------------
  /** On/off state of toggle and radio items. */
  def value: Boolean   = m.Fl_Menu_Item_value(p) != 0
  /** Turns a toggle/radio item on. */
  def set(): Unit      = m.Fl_Menu_Item_set(p)
  /** Turns a toggle/radio item off. */
  def clear(): Unit    = m.Fl_Menu_Item_clear(p)
  def visible: Boolean = m.Fl_Menu_Item_visible(p) != 0
  def show(): Unit     = m.Fl_Menu_Item_show(p)
  def hide(): Unit     = m.Fl_Menu_Item_hide(p)
  def active: Boolean  = m.Fl_Menu_Item_active(p) != 0
  def activate(): Unit = m.Fl_Menu_Item_activate(p)
  def deactivate(): Unit = m.Fl_Menu_Item_deactivate(p)
  def isSubmenu: Boolean  = m.Fl_Menu_Item_submenu(p) != 0
  def isCheckbox: Boolean = m.Fl_Menu_Item_checkbox(p) != 0
  def isRadio: Boolean    = m.Fl_Menu_Item_radio(p) != 0

  // --- navigation ------------------------------------------------------------
  /** The `n`th item after this one at the same level (submenus are skipped
    * as a whole); None past the end.
    */
  def next(n: Int = 1): Option[MenuItem] =
    val q = m.Fl_Menu_Item_next(p, n)
    if q == null || m.Fl_Menu_Item_label(q) == null then None else sibling(q)
  /** Number of entries from here to the end of this (sub)menu array. */
  def size: Int = m.Fl_Menu_Item_children(p)
  def children: Int = size
  /** Number of items at this level (Rust's `submenus`). */
  def submenus: Int = Iterator.from(0).takeWhile(i => next(i + 1).isDefined || i == 0 && label.isDefined).size
  /** Entry `idx` of the array starting here (0 is this one). */
  def at(idx: Int): Option[MenuItem] =
    if idx < 0 || idx >= size then None else sibling(m.Fl_Menu_Item_at(p, idx))

  // --- callbacks -------------------------------------------------------------
  /** Sets the item's callback; it gets the menu widget the item was picked in. */
  def setCallback(f: MenuExt => Unit): Unit =
    val q = p
    val data = MenuCallbacks.register(owner.key, w => Widget.fromRaw(w).collect { case me: MenuExt => me }.foreach(f))
    MenuCallbacks.freeData(m.Fl_Menu_Item_user_data(q))
    m.Fl_Menu_Item_set_callback(q, MenuCallbacks.trampoline, data)
  /** Removes the item's callback: picking it runs the menu widget's callback. */
  def clearCallback(): Unit =
    val q = p
    MenuCallbacks.freeData(m.Fl_Menu_Item_user_data(q))
    m.Fl_Menu_Item_set_callback(q, null, null)
  /** Runs the item's callback as if picked in `menu` (only if the item is in it). */
  def doCallback(menu: MenuExt): Unit = m.Fl_Menu_Item_do_callback(p, menu.widgetPtr)

  // --- popups ----------------------------------------------------------------
  /** Pops this menu array up at (x, y) and waits for a pick (a nested event
    * loop). Returns the item picked (its callback is NOT run: use
    * `item.doCallback(menu)` or act on the result). None if dismissed or empty.
    */
  def popup(x: Int, y: Int): Option[MenuItem] =
    val q = p
    if label.isEmpty then None else sibling(m.Fl_Menu_Item_popup(q, x, y))
  /** Like [[popup]], as a pulldown in the rectangle (x, y, w, h). */
  def pulldown(x: Int, y: Int, w: Int, h: Int, picked: Option[MenuItem] = None, menu: Option[MenuExt] = None): Option[MenuItem] =
    val q = p
    if label.isEmpty then None
    else
      val pk = picked.fold(null)(_.raw)
      val mw = menu.fold(null)(_.raw.asInstanceOf[Ptr[Byte]])
      sibling(m.Fl_Menu_Item_pulldown(q, x, y, w, h, pk, mw, null, 0))

  /** (width, height) the item needs. */
  def measure: (Int, Int) =
    val q = p
    Zone { val h = alloc[CInt](1); val w = m.Fl_Menu_Item_measure(q, h, null); (w, h(0)) }
  /** Draws the item; only inside a menu widget's `draw` hook. */
  def draw(x: Int, y: Int, w: Int, h: Int, menu: MenuExt, selected: Boolean): Unit =
    m.Fl_Menu_Item_draw(p, x, y, w, h, menu.raw.asInstanceOf[Ptr[Byte]], if selected then 1 else 0)

  /** Frees a standalone array made with `MenuItem(...)` (its labels and
    * callbacks too). Items of menu widgets aren't yours: does nothing for them.
    * Idempotent. Throws if a menu still uses the array (`setMenu`).
    */
  def close(): Unit =
    App.checkThread()
    owner match
      case MenuItem.Owner.Array(a) if a.root == ptr0 => a.close()
      case _                                         => ()

object MenuItem:
  /** Who keeps a menu item alive. */
  private[fltk] enum Owner:
    case Of(menu: MenuExt)
    case Array(a: OwnedArray)
    def key: Long = this match
      case Of(menu) => menu.ptr0.toLong
      case Array(a) => a.root.toLong

  /** A `new Fl_Menu_Item[]` made by `MenuItem(...)`, with the labels it borrows. */
  private[fltk] final class OwnedArray(val root: Ptr[Fl_Menu_Item], labels: Seq[CString]):
    var closed = false
    var usedBy: Set[MenuExt] = Set.empty
    def close(): Unit =
      if !closed then
        val users = usedBy.filter(u => !u.isDeleted && u.usesArray(this))
        if users.nonEmpty then throw IllegalStateException(s"MenuItem array still used by ${users.mkString(", ")}")
        closed = true
        MenuCallbacks.freeOwner(root.toLong)
        m.Fl_Menu_Item_delete(root)
        labels.foreach(NativeStrings.free)

  /** A standalone menu (for `popup`/`pulldown`): one item per label;
    * "/" in a label doesn't make a submenu here (a flat array).
    * The returned handle is the first item and owns the array: `close()` it.
    */
  def apply(labels: String*): MenuItem =
    App.checkThread()
    val cs = labels.map(NativeStrings.strdup)
    val arr = Zone {
      val a = alloc[CString](math.max(1, cs.size))
      cs.zipWithIndex.foreach((c, i) => a(i) = c)
      m.Fl_Menu_Item_new(a, cs.size)
    }
    if arr == null then { cs.foreach(NativeStrings.free); throw OutOfMemoryError("Fl_Menu_Item_new") }
    new MenuItem(arr, Owner.Array(OwnedArray(arr, cs)), 0L)

  /** Menu item callbacks alive (for leak checks). */
  def liveCallbacks: Int = { App.checkThread(); MenuCallbacks.count }

/** Menu item callbacks: id -> closure, per owner (menu widget or array).
  * GUI thread only. The C side holds the id as `void*` user data; unknown
  * ids are no-ops. Ids are odd numbers with a tag in the high bits so they
  * can't be confused with (aligned) pointers someone else stored.
  */
private[fltk] object MenuCallbacks:
  private[fltk] final class Entry(val owner: Long, val f: Ptr[Fl_Widget] => Unit)
  private[fltk] val live    = mutable.LongMap.empty[Entry]
  private[fltk] val byOwner = mutable.LongMap.empty[mutable.Set[Long]]
  private var next    = 1L
  private final val Tag = 0x5c00000000000001L

  def count: Int = live.size
  def ownerCount(owner: Long): Int = byOwner.get(owner).fold(0)(_.size)

  def register(owner: Long, f: Ptr[Fl_Widget] => Unit): Ptr[Byte] =
    val id = Tag | (next << 1)
    next += 1
    live(id) = Entry(owner, f)
    byOwner.getOrElseUpdate(owner, mutable.Set.empty) += id
    toData(id)

  def isOurs(d: Ptr[Byte]): Boolean = d != null && live.contains(d.toLong)

  def freeData(d: Ptr[Byte]): Unit = if d != null then free(d.toLong)

  def free(id: Long): Unit =
    live.remove(id).foreach(e => byOwner.get(e.owner).foreach { s => s -= id; if s.isEmpty then byOwner.remove(e.owner) })

  def freeOwner(owner: Long): Unit =
    byOwner.remove(owner).foreach(_.foreach(live.remove))

  /** Frees the owner's ids that are not in `stillUsed`. */
  def retainOwner(owner: Long, stillUsed: collection.Set[Long]): Unit =
    byOwner.get(owner).foreach { s =>
      val dead = s.filterNot(stillUsed)
      dead.foreach(free)
    }

  private def toData(id: Long): Ptr[Byte] = fromRawPtr[Byte](Intrinsics.castLongToRawPtr(id))

  /** Menus (by address) whose item callback is running, innermost first. */
  private[fltk] var running: List[Long] = Nil

  val trampoline: CFuncPtr2[Ptr[Fl_Widget], Ptr[Byte], Unit] =
    CFuncPtr2.fromScalaFunction { (w: Ptr[Fl_Widget], d: Ptr[Byte]) =>
      Callbacks.guard(()) {
        // FLTK uses the picked item after its callback returns (FINDINGS 5.5):
        // the menus whose item callback is running can't be changed.
        running = w.toLong :: running
        try if d != null then MenuCallbacks.live.get(d.toLong).foreach(_.f(w))
        finally running = running.drop(1)
      }
    }
