package regress

import fltk.*

/** Pops up an empty menu. `Fl_Menu_Button::popup()` with no items hands a
  * null array to `Fl_Menu_Item::popup` and crashes (fltk-rs guards it too).
  * Also a standalone empty popup array.
  */
object EmptyMenuPopup extends harness.Example:
  def source = harness.Source.regression(
    "popup on an empty menu",
    harness.Ref("go-fltk #64: popup() on an empty menu crashes", "https://github.com/pwiecz/go-fltk/issues/64"),
    harness.Ref("go-fltk MenuButton.Popup guard", harness.Project.GoFltk.url("menu.go#L179-L185")),
    harness.Ref("fltk-rs MenuButton::popup guard", harness.Project.FltkRs.url("fltk/src/menu.rs#L86-L89")),
  )

  private var mb: MenuButton = null

  def run(): Unit =
    val w = Window(100, 100, 300, 200, "empty popup")
    mb = MenuButton(10, 10, 120, 30, "empty")
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    assert(mb.size == 0)
    assert(mb.popup().isEmpty, "empty menu popup returns None (without the guard FLTK crashes)")
    val arr = MenuItem() // an array with only the terminator
    try assert(arr.popup(10, 10).isEmpty && arr.pulldown(10, 10, 50, 20).isEmpty)
    finally arr.close()
    // after clear() too
    mb.addChoice("a|b")
    mb.clear()
    assert(mb.popup().isEmpty)

/** Menu item callbacks are freed when their items go: clear(), remove(),
  * clearSubmenu(), re-adding a path (FLTK replaces the item's callback and
  * the old one would leak), and deleting the menu.
  */
object MenuCallbacksFreed extends harness.Example:
  def source = harness.Source.regression(
    "menu item callbacks freed on clear/remove/re-add/delete",
    harness.Ref("go-fltk: item callbacks freed only on menu deletion", harness.Project.GoFltk.url("menu.go#L24-L34")),
    harness.Ref("go-fltk Remove/Clear keep the item callbacks", harness.Project.GoFltk.url("menu.go#L86-L95")),
    harness.Ref("zfltk addEx: heap container never freed", harness.Project.Zfltk.url("src/menu.zig#L117-L122")),
    harness.Ref("fltkhs: a C_to_Fl_Callback per item, never freed", harness.Project.Fltkhs.url("c-src/Fl_Menu_C.cpp#L508-L520")),
    harness.Ref("our per-menu callback registry", "modules/fltk-core/src/main/scala/fltk/MenuItem.scala"),
  )

  private var bar: MenuBar = null
  private var hits         = 0

  def run(): Unit =
    val w = Window(100, 100, 300, 200, "menu callbacks")
    bar = MenuBar(0, 0, 300, 30)
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    val base = MenuItem.liveCallbacks
    def live = MenuItem.liveCallbacks - base
    for i <- 1 to 5 do bar.add(s"File/Item$i")(_ => hits += 1)
    assert(live == 5, s"live $live")
    bar.clear()
    assert(live == 0, s"after clear: $live")

    bar.add("A")(_ => hits += 1)
    bar.add("B")(_ => hits += 1)
    bar.remove(bar.findIndex("A"))
    assert(live == 1, s"after remove: $live")

    // same path again: replaces the item, frees the old callback
    bar.add("B")(_ => hits += 100)
    assert(live == 1, s"after re-add: $live")
    bar.findItem("B").get.doCallback(bar)
    assert(hits == 100, s"the new callback runs: $hits")

    bar.add("Sub/x")(_ => ())
    bar.add("Sub/y")(_ => ())
    assert(live == 3)
    assert(bar.clearSubmenu(bar.findIndex("Sub")))
    assert(live == 1, s"after clearSubmenu: $live")

    // deleting the menu frees the rest
    bar.add("Last")(_ => ())
    assert(live == 2)
    bar.delete()
    assert(live == 0, s"after delete: $live")

/** Rebuilding a submenu: clear its items, add new ones. Handles obtained
  * before become stale (FLTK reallocates the array) and throw instead of
  * reading freed memory; fresh lookups work and the new callbacks run.
  */
object RebuildSubmenu extends harness.Example:
  def source = harness.Source.regression(
    "rebuilding a submenu (clear_submenu + add)",
    harness.Ref("go-fltk #95: rebuilt submenu crashed on keyboard navigation", "https://github.com/pwiecz/go-fltk/issues/95"),
    harness.Ref("MoonFLTK addresses menu items by path, not pointer", harness.Project.MoonFltk.url("doc/menu.adoc#L12-L18")),
    harness.Ref("our stale MenuItem handles", "modules/fltk-core/src/main/scala/fltk/MenuItem.scala"),
  )

  private var bar: MenuBar = null
  private val log          = collection.mutable.ArrayBuffer.empty[String]

  private def build(names: Seq[String]): Unit =
    for n <- names do bar.add(s"Recent/$n")(_ => log += n)

  def run(): Unit =
    val w = Window(100, 100, 300, 200, "rebuild submenu")
    bar = MenuBar(0, 0, 300, 30)
    bar.add("File/Quit")(_ => ())
    build(Seq("one", "two"))
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    val old = bar.findItem("Recent/one").get
    for round <- 1 to 20 do
      val idx = bar.findIndex("Recent")
      assert(idx >= 0 && bar.clearSubmenu(idx), s"round $round")
      build((1 to round % 5 + 1).map(i => s"file$i-$round"))
    assert(!old.isValid)
    try { old.label; throw AssertionError("stale handle didn't throw") }
    catch case _: StaleMenuItemException => ()
    val item = bar.findItem("Recent/file1-20").get
    item.doCallback(bar)
    assert(log.toList == List("file1-20"), s"log $log")
    assert(bar.findItem("Recent/one").isEmpty)
    assert(bar.findItem("File/Quit").isDefined)

/** A system menu bar deleted in a callback, then a new one in the same
  * callback. The deletion is only queued (`Fl::delete_widget`) and the new
  * one's constructor deletes the old one at once (FLTK keeps one), so the
  * queue would free it a second time: a crash once the event loop runs.
  * `SysMenuBar(...)` throws instead; after an event-loop turn it works.
  * Found porting `test/menubar.cxx` (FINDINGS 8.12).
  */
object SysMenuBarRecreate extends harness.Example:
  def source = harness.Source.regression(
    "a new SysMenuBar while the deleted one is queued",
    harness.Ref("Fl_Sys_Menu_Bar's constructor deletes the previous one", harness.Project.Fltk.url("src/Fl_Sys_Menu_Bar.cxx#L30-L42")),
    harness.Ref("Fl::delete_widget only queues the widget", harness.Project.Fltk.url("src/Fl.cxx#L1823-L1851")),
    harness.Ref("our guard", "modules/fltk-core/src/main/scala/fltk/Menu.scala"),
  )

  private var win: Window       = null
  private var button: Button    = null
  private var first: SysMenuBar = null
  private var refused           = ""

  def run(): Unit =
    win = Window(100, 100, 300, 200, "sys menu bar again")
    button = Button(10, 10, 200, 30, "replace the menu bar")
    // in a callback, delete() is only queued
    button.setCallback { _ =>
      first.delete()
      try { SysMenuBar(0, 0, 0, 30); refused = "no" }
      catch case e: IllegalStateException => refused = e.getMessage
    }
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    first = SysMenuBar(0, 0, 0, 30)
    first.add("First/one")(_ => ())
    button.doCallback()
    assert(first.isDeleted)
    assert(refused.contains("queued"), s"a new SysMenuBar while the old one is queued must throw: $refused")
    App.waitFor(0.05) // an event-loop turn: FLTK deletes the queued widgets
    val second = SysMenuBar(0, 0, 0, 30)
    second.add("Second/two")(_ => ())
    assert(second.findIndex("Second/two") > 0)
    // the window still hides and shows (where the crash showed up)
    win.hide(); App.waitFor(0.05); win.show(); App.waitFor(0.05)
    second.delete()
