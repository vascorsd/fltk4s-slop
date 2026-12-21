package fltk

import scala.collection.mutable
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.{MenuOps, Raw}
import fltk.sys.{fl, menu as sysMenu, Fl_Menu_Item}

/** Menus (Rust's `MenuExt`): MenuBar, MenuButton, Choice, SysMenuBar.
  *
  * Items are addressed by index (into FLTK's flat array, where a submenu is
  * its title item, its items, then an empty terminator item) or by path
  * ("File/Open..."). `add` and `insert` copy the label and parse "/" into
  * submenus; "\\/" is a literal slash.
  *
  * Item callbacks live in a registry (the C side keeps an integer id). They
  * are freed when their item disappears (`remove`, `clear`, `clearSubmenu`,
  * re-`add` of the same path) and when the menu widget is deleted.
  * [[MenuItem]] handles go stale (throw) once the menu changes: get them
  * again after `add`/`insert`/`remove`/`clear`.
  */
trait MenuExt extends Widget:
  private[fltk] def menuOps: MenuOps

  // Bumped by every structural change: MenuItem handles check it.
  private[fltk] var menuGeneration: Long = 0L
  private var cleanupHooked              = false
  private var usedArray: MenuItem.OwnedArray | Null = null

  private[fltk] def usesArray(a: MenuItem.OwnedArray): Boolean = (usedArray eq a) && !isDeleted

  private def menuChanged(): Unit =
    menuGeneration += 1
    if !cleanupHooked then
      cleanupHooked = true
      val key = ptr0.toLong
      onDelete(() => MenuCallbacks.freeOwner(key))

  private def item(q: Ptr[Fl_Menu_Item]): Option[MenuItem] =
    if q == null then None else Some(new MenuItem(q, MenuItem.Owner.Of(this), menuGeneration))

  private def register(cb: this.type => Unit): Ptr[Byte] =
    MenuCallbacks.register(ptr0.toLong, _ => cb(this))

  /** Frees the callbacks of items no longer in the menu. */
  private def sweep(): Unit =
    val n    = menuOps.size(ptr0)
    val used = mutable.Set.empty[Long]
    var i    = 0
    while i < n do
      val it = menuOps.at(ptr0, i)
      if it != null then
        val d = sysMenu.Fl_Menu_Item_user_data(it)
        if d != null then used += d.toLong
      i += 1
    MenuCallbacks.retainOwner(ptr0.toLong, used)

  // After add/insert: an existing path is replaced in place (the size stays
  // the same) and FLTK overwrites the item's user data, so the old callback
  // id is no longer referenced: sweep. Otherwise only when ids outnumber items.
  private def sweepIfLeaky(sizeBefore: Int): Unit =
    if menuOps.size(ptr0) == sizeBefore || MenuCallbacks.ownerCount(ptr0.toLong) > menuOps.size(ptr0) then sweep()

  // --- adding ------------------------------------------------------------------
  // FLTK keeps using the picked item after the callback returns (an item's
  // own callback or the menu's), so adding, inserting or removing items of a
  // menu from one of its callbacks can leave it pointing at freed memory (the
  // doc comments of `Fl_Menu_::add`, `insert`, `clear`; FINDINGS 5.5).
  private def notFromOwnCallback(what: String): Unit =
    val me = ptr0.toLong
    if MenuCallbacks.running.contains(me) || Callbacks.runningFor.contains(me) then
      throw IllegalStateException(
        s"can't $what a menu from its own callback (FLTK still uses the picked item): " +
          "do it after the callback, e.g. App.execute(() => ...)")

  /** Adds an item (or replaces the one with the same path) and returns its
    * index. `cb` gets this menu when the item is picked. Not from one of this
    * menu's own callbacks (throws `IllegalStateException`): use
    * `App.execute(() => menu.add(...))` there.
    * {{{
    * menu.add("&File/&Open...\t", Shortcut.Command | 'o', MenuFlag.Normal)(m => open())
    * }}}
    */

  final def add(name: String, shortcut: Shortcut = Shortcut.None, flag: MenuFlag = MenuFlag.Normal)(cb: this.type => Unit): Int =
    notFromOwnCallback("add to")
    val q    = p
    val sz0  = menuOps.size(q)
    val data = register(cb)
    val idx  = Zone(menuOps.add(q, toCString(name), shortcut.code, MenuCallbacks.trampoline, data, flag.code))
    menuChanged(); sweepIfLeaky(sz0); idx

  /** Adds an item without its own callback: picking it runs the menu
    * widget's callback (`setCallback`), where `value`/`choice`/`itemPathname`
    * tell which one.
    */
  final def addItem(name: String, shortcut: Shortcut = Shortcut.None, flag: MenuFlag = MenuFlag.Normal): Int =
    notFromOwnCallback("add to")
    val q   = p
    val sz0 = menuOps.size(q)
    val idx = Zone(menuOps.add(q, toCString(name), shortcut.code, null, null, flag.code))
    menuChanged(); sweepIfLeaky(sz0); idx

  /** Inserts an item at `index` (clamped like Rust). With a path containing
    * "/" FLTK ignores the index. Returns the new item's index.
    */
  final def insert(index: Int, name: String, shortcut: Shortcut = Shortcut.None, flag: MenuFlag = MenuFlag.Normal)(cb: this.type => Unit): Int =
    notFromOwnCallback("insert into")
    val q    = p
    val sz   = menuOps.size(q)
    val sz0  = sz
    val i    = if index >= 0 && index < sz then index else if sz == 0 then 0 else sz - 1
    val data = register(cb)
    val idx  = Zone(menuOps.insert(q, i, toCString(name), shortcut.code, MenuCallbacks.trampoline, data, flag.code))
    menuChanged(); sweepIfLeaky(sz0); idx

  /** Adds items separated by "|" ("One|Two|Three"), without callbacks.
    * Returns the index of the last one.
    */
  final def addChoice(text: String): Int =
    notFromOwnCallback("add to")
    val q   = p
    val idx = Zone(menuOps.add_choice(q, toCString(text)))
    menuChanged(); idx

  // --- removing ----------------------------------------------------------------
  /** Removes item `index` (a submenu title removes the whole submenu). */
  final def remove(index: Int): Unit =
    notFromOwnCallback("remove from")
    val q = p
    require(index >= 0 && index < menuOps.size(q), s"menu index $index out of range (size ${menuOps.size(q)})")
    menuOps.remove(q, index)
    menuChanged(); sweep()

  /** Removes every item. Not allowed while a menu is open (FLTK would crash). */
  final def clear(): Unit =
    notFromOwnCallback("clear")
    val q = p
    if fl.Fl_grab() != null then throw IllegalStateException("can't clear a menu while a menu is open")
    menuOps.clear(q)
    usedArray = null
    menuChanged()
    MenuCallbacks.freeOwner(ptr0.toLong)

  /** Removes the items of submenu `index`, keeping its title. False if
    * `index` isn't a submenu.
    */
  final def clearSubmenu(index: Int): Boolean =
    notFromOwnCallback("clear a submenu of")
    val q = p
    require(index >= 0 && index < menuOps.size(q), s"menu index $index out of range")
    if fl.Fl_grab() != null then throw IllegalStateException("can't clear a submenu while a menu is open")
    val ok = menuOps.clear_submenu(q, index) == 0
    menuChanged(); sweep(); ok

  // --- finding -----------------------------------------------------------------
  /** Number of entries of the array, including submenu terminators and the
    * final one (0 for an empty menu).
    */
  final def size: Int = menuOps.size(p)
  /** The entry at `index`. */
  final def at(index: Int): Option[MenuItem] =
    val q = p
    if index < 0 || index >= menuOps.size(q) then None else item(menuOps.at(q, index))
  /** All entries, as `at(0 until size)` (Rust's `into_iter`). */
  final def items: IndexedSeq[MenuItem] = (0 until size).flatMap(at)
  /** The item with this path ("File/Open..."), if any. */
  final def findItem(path: String): Option[MenuItem] =
    val q = p
    item(Zone(menuOps.get_item(q, toCString(path))))
  /** Index of the item with this path, or -1. */
  final def findIndex(path: String): Int =
    val q = p
    Zone(menuOps.find_index(q, toCString(path)))
  /** Label of entry `index` (None for terminators). */
  final def text(index: Int): Option[String] =
    val q = p
    if index < 0 || index >= menuOps.size(q) then None else NativeStrings.borrowed(menuOps.text(q, index))
  /** Path of `item` (default: the last picked one), e.g. "&File/&Open...\t". */
  final def itemPathname(item: Option[MenuItem] = None): Option[String] =
    val q  = p
    val it = item.fold(null)(_.raw)
    Zone {
      val buf = alloc[CChar](256)
      if menuOps.item_pathname(q, buf, 256, it) == 0 then Some(fromCString(buf)) else None
    }

  // --- value -------------------------------------------------------------------
  /** Index of the last picked item (Choice: the shown one), -1 if none. */
  final def value: Int = menuOps.value(p)
  /** Picks item `index` (no callback). False if it didn't change. */
  final def setValue(index: Int): Boolean = menuOps.set_value(p, index) != 0
  final def value_=(index: Int): Unit = { setValue(index); () }
  /** Makes `item` the value. */
  final def setItem(item: MenuItem): Boolean = menuOps.set_item(p, item.raw) != 0
  /** Label of the last picked item. */
  final def choice: Option[String] = NativeStrings.borrowed(menuOps.get_choice(p))
  /** The last picked item. */
  final def mvalue: Option[MenuItem] = item(menuOps.mvalue(p))
  /** The item picked before that. */
  final def prevMvalue: Option[MenuItem] = item(menuOps.prev_mvalue(p))

  /** Flags of entry `index`. */
  final def mode(index: Int): MenuFlag =
    val q = p
    require(index >= 0 && index < menuOps.size(q), s"menu index $index out of range")
    MenuFlag(menuOps.mode(q, index))
  /** Sets the flags of entry `index`. (cfltk's `set_mode` calls the getter,
    * with the flags as the index (FINDINGS 5.1), so this sets the item's
    * flags directly.)
    */
  final def setMode(index: Int, flag: MenuFlag): Unit =
    val q = p
    require(index >= 0 && index < menuOps.size(q), s"menu index $index out of range")
    sysMenu.Fl_Menu_Item_set_flag(menuOps.at(q, index), flag.code)
    redraw()

  // --- looks -------------------------------------------------------------------
  final def textFont: Font               = Font(menuOps.text_font(p))
  final def textFont_=(f: Font): Unit    = menuOps.set_text_font(p, f.code)
  final def textSize: Int                = menuOps.text_size(p)
  final def textSize_=(s: Int): Unit     = menuOps.set_text_size(p, s)
  final def textColor: Color             = Color(menuOps.text_color(p).toInt)
  final def textColor_=(c: Color): Unit  = menuOps.set_text_color(p, c.code.toUInt)
  /** Box of checked/radio items (Rust's `down_frame`). */
  final def downBox: BoxType             = BoxType(menuOps.down_box(p))
  final def downBox_=(b: BoxType): Unit  = menuOps.set_down_box(p, b.code)
  /** Box of the pulled-down menu (Rust's `menu_frame`). */
  final def menuBox: BoxType             = BoxType(menuOps.menu_box(p))
  final def menuBox_=(b: BoxType): Unit  = menuOps.set_menu_box(p, b.code)
  /** Makes the item shortcuts work in every window of the app. */
  final def global(): Unit               = menuOps.global(p)

  // --- whole arrays --------------------------------------------------------------
  /** The first entry of the array (None if empty). */
  final def menu: Option[MenuItem] = item(menuOps.menu(p))
  /** Uses a standalone array from `MenuItem(...)` as this menu's items. FLTK
    * does not copy it: the array can't be closed while this menu uses it.
    */
  final def menu_=(items: MenuItem): Unit = setMenu(items)
  final def setMenu(items: MenuItem): Unit =
    val q = p
    items.owner match
      case MenuItem.Owner.Array(a) =>
        menuOps.set_menu(q, items.raw)
        a.usedBy += this
        usedArray = a
        menuChanged()
      case _ => throw IllegalArgumentException("setMenu takes a MenuItem array made with MenuItem(...)")

/** Mixed into the generated `MenuButton`. */
trait MenuButtonMethods:
  self: MenuButton =>
  /** 0 for a normal button that opens its menu when clicked. A popup type
    * (`MenuButtonType.Popup3`: right click) makes the button invisible: it
    * only opens its menu for those mouse buttons over its area
    * (`Fl_Menu_Button::handle`).
    */
  def popupType: MenuButtonType = MenuButtonType(typeCode)
  def popupType_=(t: MenuButtonType): Unit = typeCode = t.code
  /** Pops the menu up at the mouse, as if clicked, and waits for a pick (a
    * nested event loop). Runs the picked item's callback. Returns the item,
    * None if dismissed. An empty menu returns None at once (FLTK would crash).
    */
  def popup(): Option[MenuItem] =
    val q = raw
    if size == 0 then None
    else
      val r = sysMenu.Fl_Menu_Button_popup(q.asInstanceOf[Ptr[fltk.sys.Fl_Menu_Button]])
      if r == null || isDeleted then None else Some(new MenuItem(r, MenuItem.Owner.Of(this), menuGeneration))

/** Mixed into the generated `SysMenuBar`. On macOS the items go to the
  * system menu bar at the top of the screen (fill it before the first window
  * is shown); elsewhere it is a normal MenuBar.
  */
trait SysMenuBarMethods:
  self: SysMenuBar =>
  /** Callback of the "About" item of the macOS application menu. */
  def setAboutCallback(f: SysMenuBar => Unit): Unit =
    val q   = raw
    val key = q.toLong + 1 // not the menu's own key: its item sweeps must not free this
    if MenuCallbacks.ownerCount(key) == 0 then onDelete(() => MenuCallbacks.freeOwner(key))
    MenuCallbacks.freeOwner(key)
    val data = MenuCallbacks.register(key, _ => f(self))
    sysMenu.Fl_Sys_Menu_Bar_about(q.asInstanceOf[Ptr[fltk.sys.Fl_Sys_Menu_Bar]], MenuCallbacks.trampoline, data)

trait SysMenuBarStatics extends WidgetCompanion[SysMenuBar]:
  // Trackers of system menu bars handed to Fl::delete_widget and not yet deleted.
  private var queued: List[Ptr[fltk.sys.Fl_Widget_Tracker]] = Nil

  private[fltk] def deletionQueued(q: Raw): Unit =
    queued ::= fl.Fl_Widget_Tracker_new(q.asInstanceOf[Ptr[fltk.sys.Fl_Widget]])

  /** Creates the system menu bar. FLTK keeps one: the constructor deletes the
    * previous one (`src/Fl_Sys_Menu_Bar.cxx:30-42`). A system menu bar deleted
    * in a callback (or created by FLTK) is only queued for deletion
    * (`Fl::delete_widget`), until the event loop runs: the constructor would
    * delete it now and the queue a second time, crashing the program. That
    * case throws `IllegalStateException`: create the new one from a later
    * callback (`App.addTimeout(0)`) (FINDINGS 8.12).
    */
  override def apply(x: Int, y: Int, w: Int, h: Int, label: String): SysMenuBar =
    App.checkThread()
    queued = queued.filter { t =>
      val gone = fl.Fl_Widget_Tracker_deleted(t) != 0
      if gone then fl.Fl_Widget_Tracker_delete(t)
      !gone
    }
    if queued.nonEmpty then
      throw IllegalStateException(
        "a deleted SysMenuBar is still queued for deletion; FLTK would delete it twice. " +
          "Create the new one after the event loop ran (App.addTimeout(0))")
    super.apply(x, y, w, h, label)

  /** macOS: whether windows get a Window menu and tabs. */
  def setWindowMenuStyle(style: WindowMenuStyle): Unit =
    App.checkThread(); sysMenu.Fl_Sys_Menu_Bar_set_window_menu_style(style.code)

/** `Fl_Sys_Menu_Bar::window_menu_style_enum` (macOS). */
opaque type WindowMenuStyle = Int
object WindowMenuStyle:
  inline def apply(code: Int): WindowMenuStyle = code
  val NoWindowMenu: WindowMenuStyle         = 0
  val TabbingModeNone: WindowMenuStyle      = 1
  val TabbingModeAutomatic: WindowMenuStyle = 2
  val TabbingModePreferred: WindowMenuStyle = 3
  extension (v: WindowMenuStyle) inline def code: Int = v

/** The macOS application menu (FLTK's `Fl_Mac_App_Menu`); no-ops elsewhere.
  * FLTK keeps the text pointers, so the texts are copied and kept forever.
  */
object MacAppMenu:
  private def keep(s: String)(set: CString => Unit): Unit = { App.checkThread(); set(NativeStrings.strdup(s)) }
  def setAbout(s: String): Unit             = keep(s)(sysMenu.Fl_Mac_App_Menu_set_about)
  def setPrint(s: String): Unit             = keep(s)(sysMenu.Fl_Mac_App_Menu_set_print)
  def setPrintNoTitlebar(s: String): Unit   = keep(s)(sysMenu.Fl_Mac_App_Menu_set_print_no_titlebar)
  def setTogglePrintTitlebar(s: String): Unit = keep(s)(sysMenu.Fl_Mac_App_Menu_set_toggle_print_titlebar)
  def setServices(s: String): Unit          = keep(s)(sysMenu.Fl_Mac_App_Menu_set_services)
  def setHide(s: String): Unit              = keep(s)(sysMenu.Fl_Mac_App_Menu_set_hide)
  def setHideOthers(s: String): Unit        = keep(s)(sysMenu.Fl_Mac_App_Menu_set_hide_others)
  def setShow(s: String): Unit              = keep(s)(sysMenu.Fl_Mac_App_Menu_set_show)
  def setQuit(s: String): Unit              = keep(s)(sysMenu.Fl_Mac_App_Menu_set_quit)
  /** Callback of the application menu's "About" item. */
  def setAboutCallback(f: () => Unit): Unit =
    App.checkThread()
    MenuCallbacks.freeOwner(1L)
    val data = MenuCallbacks.register(1L, _ => f())
    sysMenu.Fl_mac_set_about(MenuCallbacks.trampoline, data, 0)
  /** Extra items for the application menu; the array must stay open. */
  def customApplicationMenuItems(items: MenuItem): Unit =
    sysMenu.Fl_Mac_App_Menu_custom_application_menu_items(items.raw)
