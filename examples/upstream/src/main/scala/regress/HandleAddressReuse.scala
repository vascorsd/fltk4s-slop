package regress

import fltk.*

/** Handles compared their C++ address in `equals`, so the handle of a deleted
  * widget was `==` to a new widget that malloc placed at the same address,
  * and a `Set[Widget]` holding the old one "contained" the new one. Widget
  * handles are canonical (one per C++ widget), so `==` is now identity; tree
  * items, menu items and text buffers are equal only while both are valid.
  * Checked for widgets, text buffers and tree items.
  */
object HandleAddressReuse extends harness.Example:
  def source = harness.Source.regression(
    "a deleted widget's handle never equals a new widget created at the same address",
    harness.Ref("found by research: docs/research/gc-cpp-interop.md", "docs/research/gc-cpp-interop.md"),
  )

  private var win: Window = null

  def run(): Unit =
    win = Window(240, 80, "address reuse")
    win.end()
    win.show()
    App.run()

  private def address(w: Any) = w.toString.takeWhile(_ != ' ').dropWhile(_ != '@')

  /** Makes, keeps and destroys an `A` until one is created at the address of
    * a destroyed one; then checks they aren't equal. */
  private def reuse[A](what: String)(make: () => A, destroy: A => Unit): Unit =
    var reused = false
    var tries  = 0
    while !reused && tries < 50 do
      val old = make()
      val seen = Set[Any](old)
      destroy(old)
      val fresh = make()
      if address(fresh) == address(old) then
        reused = true
        assert(old != fresh && fresh != old, s"$what: dead $old == new $fresh")
        assert(!seen.contains(fresh), s"$what: a set with the dead handle contains the new one")
      destroy(fresh)
      tries += 1
    assert(reused, s"$what: malloc never reused an address in 50 tries; the test proved nothing")

  override def selfTest(): Unit =
    reuse("widget")(() => win.within(Button(10, 10, 80, 30, "b")), _.delete())
    reuse("text buffer")(() => TextBuffer(), _.close())
    val tree = win.within(Tree(100, 0, 140, 80))
    reuse("tree item")(() => tree.add("item").get, it => tree.remove(it))
    // Two handles of one live item are still equal.
    val kept = tree.add("kept").get
    assert(tree.add("kept/child").get.parent.contains(kept), "two handles of a live tree item")
    // Same widget, reached two ways: still equal (and the same object).
    val b = win.within(Button(10, 10, 80, 30, "b"))
    val again = win.child(win.childCount - 1).get
    assert(again == b && (again eq b), "canonical handle")
