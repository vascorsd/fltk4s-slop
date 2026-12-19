package regress

import fltk.*

/** Fixes found by reviewing the library's doc comments against FLTK:
  *
  *  - A browser's own callback could free the line FLTK uses next: when the
  *    keyboard moves the selection, `Fl_Browser_::select_only` calls back
  *    and then scrolls to that line (`display(item)`). `remove`, `clear`,
  *    `load` and `setText` are refused there now.
  *  - A menu's own callback (not an item's) could change the menu; FLTK
  *    keeps using the picked item (FINDINGS 5.5). Refused too.
  *  - `App.setFont` overwrote font 15 and, from the second call on, gave the
  *    chosen font's slot a wrong face (copied from Rust's `app::set_font`).
  *  - `Font.count` read past FLTK's 16-entry built-in font table.
  *  - `selectedItems` of a MultiBrowser was empty when the line FLTK last
  *    touched was removed, even with other lines still selected.
  */
object ReviewFixes extends harness.Example:
  def source = harness.Source.regression(
    "browser and menu own-callback guards, App.setFont, Font.count, MultiBrowser.selectedItems",
    harness.Ref("Fl_Browser_::select_only uses the item after calling back", harness.Project.Fltk.url("src/Fl_Browser_.cxx")),
    harness.Ref("Fl::set_font(to, from) copies get_font(from)", harness.Project.Fltk.url("src/fl_set_font.cxx")),
  )

  private var list: HoldBrowser   = null
  private var choice: Choice      = null
  private var refused             = List.empty[String]

  def run(): Unit =
    val win = Window(320, 200, "review fixes")
    list = HoldBrowser(10, 10, 140, 120)
    for s <- List("one", "two", "three") do list.add(s)
    list.setCallback { b =>
      def attempt(what: String)(f: => Unit) =
        try { f; () } catch case _: IllegalStateException => refused = what :: refused
      attempt("setText")(b.setText(1, "a much longer text than before"))
      attempt("remove")(b.remove(3))
      attempt("clear")(b.clear())
      attempt("load")(b.load("/dev/null"))
      b.add("added") // adding frees nothing: allowed
    }
    choice = Choice(160, 10, 150, 30)
    choice.addChoice("a|b")
    choice.setCallback { c =>
      try { c.addChoice("c"); () } catch case _: IllegalStateException => refused = "menu" :: refused
    }
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    list.select(2)
    list.doCallback()
    assert(refused.reverse == List("setText", "remove", "clear", "load"), s"refused: $refused")
    assert(list.size == 4 && list.text(4).contains("added"), s"${list.size} lines")
    list.setText(1, "outside the callback: fine")
    assert(list.text(1).contains("outside the callback: fine"))
    refused = Nil
    choice.value = 0
    choice.doCallback()
    assert(refused == List("menu"), s"the menu's own callback could change it: $refused")
    App.execute(() => choice.addChoice("c")) // after the callback: fine

    // App.setFont changes font 0 only, and Helvetica puts it back.
    val names = (0 to 15).map(i => Font(i).fontName)
    App.setFont(Font.Courier)
    App.setFont(Font.Times)
    val after = (0 to 15).map(i => Font(i).fontName)
    assert(after(0) == names(8), s"font 0 is ${after(0)}, not Times (${names(8)})")
    assert(after.drop(1) == names.drop(1), s"other fonts changed: ${names.drop(1)} -> ${after.drop(1)}")
    App.setFont(Font.Helvetica)
    assert(Font(0).fontName == names(0), s"font 0 is ${Font(0).fontName} after setFont(Helvetica)")

    // 16 built-in fonts, and nothing read past them.
    assert(Font.count == 16, s"Font.count = ${Font.count} before loading the system's fonts")

    // MultiBrowser: removing the line FLTK last touched keeps the others selected.
    val multi = MultiBrowser(0, 0, 10, 10)
    for s <- List("a", "b", "c") do multi.add(s)
    multi.select(1); multi.select(2)
    multi.remove(2)
    assert(multi.selectedItems == IndexedSeq(1), s"selected: ${multi.selectedItems}")
    multi.delete()

  override def finalCheck(): Unit =
    assert(choice.size >= 3, s"the deferred addChoice didn't run: ${choice.size}")
