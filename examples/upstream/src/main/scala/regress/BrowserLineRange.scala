package regress

import fltk.*

/** Browser lines are 1-based. FLTK returns NULL for `text(0)` (C bindings
  * that `strlen` it crash, see c3-cfltk's fl_file_browser01 comment), and
  * `hide(line)` / `show(line)` dereference `find_line(line)` unchecked, so
  * line 0 or `size + 1` segfaults (fltk-rs checks `line <= size + 1`, one too
  * many). cfltk's `set_icon` copies the image before FLTK rejects a bad line,
  * leaking the copy. The binding must range-check all of them.
  */
object BrowserLineRange extends harness.Example:
  def source = "regression: browser line 0 / out of range"

  private var b: HoldBrowser   = null
  private var cb: CheckBrowser = null

  def run(): Unit =
    val win = Window(100, 100, 300, 300, "browser line range")
    b = HoldBrowser(10, 10, 280, 130)
    cb = CheckBrowser(10, 150, 280, 130)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    for s <- Seq("one", "two", "three") do b.add(s)
    for bad <- Seq(0, -1, 4, 1000) do
      assert(b.text(bad).isEmpty, s"text($bad)")
      assert(!b.selected(bad) && !b.select(bad) && !b.deselect(bad), s"select($bad)")
      assert(b.data(bad).isEmpty && b.icon(bad).isEmpty && !b.displayed(bad), s"data/icon($bad)")
      b.hideLine(bad)   // FLTK: NULL dereference
      b.setText(bad, "x")
      b.remove(bad)
      b.setData(bad, "x")
      b.removeIcon(bad)
      b.makeVisible(bad)
      b.swap(bad, 1)
      b.moveItem(1, bad)
    assert(b.size == 3 && b.dataCount == 0, s"size ${b.size}, data ${b.dataCount}")
    assert((1 to 3).flatMap(b.text) == Seq("one", "two", "three"))
    assert(b.value == 0 && b.selectedText.isEmpty, "nothing selected: value 0, no text")
    b.insert(0, "zero") // FLTK clamps inserts: line 0 inserts at the top
    b.insert(99, "last")
    assert(b.text(1).contains("zero") && b.text(5).contains("last"), (1 to 5).flatMap(b.text).toString)
    b.hideLine(5) // valid: the last line
    b.topLine = 0 // FLTK clamps
    b.bottomLine(99)

    cb.add("a", checked = true)
    cb.add("b")
    for bad <- Seq(0, 3) do
      assert(cb.text(bad).isEmpty && !cb.checked(bad), s"check browser item $bad")
      cb.setChecked(bad)
      assert(cb.remove(bad) == 2)
    assert(cb.nchecked == 1 && cb.checked(1) && !cb.checked(2))
