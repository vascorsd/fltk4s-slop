package regress

import fltk.*

/** Shared bits of the tests for docs/FINDINGS.md §13 (gotchas from the FLTK
  * manual and the fltk-rs book).
  */
private object Gotchas:
  val findings = harness.Ref("docs/FINDINGS.md §13", "docs/FINDINGS.md")
  def expect(cond: Boolean, what: => String): Unit = if !cond then throw AssertionError(what)
  /** A plain main window for tests that only need the event loop. */
  def mainWindow(title: String): Window =
    val w = Window(320, 160, title)
    w.end()
    w.show()
    w

/** A window created while another window is still the current group (a
  * forgotten `end()`) becomes a subwindow embedded in it: FLTK's
  * `Fl_Window(x, y, w, h)` constructor, which cfltk uses, adds it to the
  * current group. Only `Fl_Window(w, h)` clears the current group first.
  * Our `Window(w, h, title)` does the same, so it is always top-level, while
  * `Window(x, y, w, h, title)` still embeds (that is how subwindows are made).
  */
object WindowInCurrentGroup extends harness.Example:
  def source = harness.Source.regression(
    "a window created before end() is embedded; Window(w, h, title) is always top-level",
    Gotchas.findings,
    harness.Ref("FLTK: only Fl_Window(w, h) resets the current group", harness.Project.Fltk.url("src/Fl_Window.cxx#L70-L86")),
    harness.Ref("fltk-rs book: embedded windows", "https://fltk-rs.github.io/fltk-book/print.html"),
  )
  private var main: Window = null

  def run(): Unit =
    main = Gotchas.mainWindow("window in current group")
    App.run()

  override def selfTest(): Unit =
    import Gotchas.expect
    main.begin() // as if end() had been forgotten
    val embedded = Window(10, 10, 100, 50, "embedded")
    embedded.end()
    expect(embedded.parent.contains(main), s"Window(x, y, w, h) not embedded: parent ${embedded.parent}")
    main.begin()
    val dialog = Window(200, 100, "dialog")
    dialog.end()
    expect(dialog.parent.isEmpty, s"Window(w, h, title) was embedded in ${dialog.parent}")
    main.end()
    embedded.delete()
    dialog.delete()

/** Deleting a widget inside a callback is deferred to the next event-loop
  * call, and a nested loop (`App.check()`, a dialog) later in the *same*
  * callback is such a call: the widget is freed while the callback still
  * runs. FLTK's docs say to delete only after any such call. Here, using the
  * handle afterwards must throw `WidgetDeletedException`, not touch freed
  * memory, and the callback must finish normally.
  */
object DeleteThenNestedLoop extends harness.Example:
  def source = harness.Source.regression(
    "delete() then App.check() in the same callback: the handles throw, nothing crashes",
    Gotchas.findings,
    harness.Ref("FLTK Fl::delete_widget: call it after Fl::wait/check/flush/fl_ask in a callback", harness.Project.Fltk.url("src/Fl.cxx#L1795-L1820")),
    harness.Ref("our deletion tracking (WidgetDeletedException)", "modules/fltk-core/src/main/scala/fltk/Widget.scala"),
  )
  private var main: Window = null

  def run(): Unit =
    main = Gotchas.mainWindow("delete then nested loop")
    App.run()

  override def selfTest(): Unit =
    import Gotchas.expect
    main.begin()
    val g     = Group(0, 0, 200, 100)
    val child = Button(10, 10, 80, 30, "child")
    g.end()
    val trigger = Button(220, 10, 80, 30, "go")
    main.end()
    var finished = false
    var threw    = false
    trigger.setCallback { _ =>
      g.delete()
      App.check() // the deferred deletion happens here
      threw = try { child.label = "used after delete"; false } catch case _: WidgetDeletedException => true
      finished = true
    }
    trigger.doCallback()
    expect(finished, "callback didn't finish")
    expect(threw, "using a child of a deleted group didn't throw")
    expect(g.isDeleted && child.isDeleted, "group or child not marked deleted")
    trigger.delete()

/** Closing a window (close button, Esc, macOS Cmd-Q) runs its callback with
  * an `FL_CLOSE`; without a callback FLTK hides it. Setting a callback
  * replaces the hide, so a window with one stays open until the callback
  * hides it.
  */
object WindowCallbackClose extends harness.Example:
  def source = harness.Source.regression(
    "a window callback replaces the default hide on close",
    Gotchas.findings,
    harness.Ref("fltk-rs FAQ: why does FLTK exit when I hit Escape", "https://github.com/fltk-rs/fltk-rs/blob/master/FAQ.md"),
    harness.Ref("FLTK manual: Apple quit event", "https://www.fltk.org/doc-1.4/osissues.html"),
  )
  private var main: Window = null

  def run(): Unit =
    main = Gotchas.mainWindow("window callback close")
    App.run()

  override def selfTest(): Unit =
    import Gotchas.expect
    val plain = Window(120, 60, "plain")
    plain.end()
    plain.show()
    App.handle(Event.Close, plain)
    expect(!plain.shown, "a window without a callback stayed open on close")

    val guarded = Window(120, 60, "guarded")
    guarded.end()
    guarded.show()
    var calls = 0
    guarded.setCallback(_ => calls += 1)
    App.handle(Event.Close, guarded)
    expect(calls == 1, s"callback ran $calls times")
    expect(guarded.shown, "a window with a callback was hidden anyway")
    plain.delete()
    guarded.delete()

/** Characters with a meaning in labels: `@` at the start draws a symbol
  * (`@->` is an arrow), `&` marks a shortcut. `Labels.escape` doubles them so
  * the text shows as is.
  */
object LabelSpecialChars extends harness.Example:
  def source = harness.Source.regression(
    "@ and & in labels; Labels.escape",
    Gotchas.findings,
    harness.Ref("fltk-rs book: labels and symbols", "https://fltk-rs.github.io/fltk-book/print.html"),
  )
  private var main: Window = null

  def run(): Unit =
    main = Gotchas.mainWindow("label special chars")
    App.run()

  override def selfTest(): Unit =
    import Gotchas.expect
    expect(Labels.escape("a@b&c") == "a@@b&&c", Labels.escape("a@b&c"))
    expect(Labels.escape("plain") == "plain", "plain text changed")
    Draw.setFont(Font.Helvetica, 14)
    val (symbolW, _)  = Draw.measure("@->")
    val (escapedW, _) = Draw.measure(Labels.escape("@->"))
    val (textW, _)    = Draw.measure("@->", drawSymbols = false)
    expect(escapedW == textW, s"escaped label measures $escapedW, the plain text $textW")
    expect(symbolW != textW, s"'@->' measured like text ($symbolW): not drawn as a symbol?")

/** Strings go to FLTK as C strings, so an embedded NUL cuts them: FLTK only
  * sees the text before it. fltk-rs 1.5.24 cuts them the same way
  * (`CString::safe_new`), although its FAQ says they are checked.
  */
object NulInStrings extends harness.Example:
  def source = harness.Source.regression(
    "a label with an embedded NUL is cut at the NUL",
    Gotchas.findings,
    harness.Ref("fltk-rs: CString::safe_new cuts at the first NUL", "https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/src/utils/mod.rs#L19-L29"),
  )
  private var main: Window = null

  def run(): Unit =
    main = Gotchas.mainWindow("nul in strings")
    App.run()

  override def selfTest(): Unit =
    import Gotchas.expect
    main.begin()
    val b = Button(10, 10, 100, 30)
    main.end()
    b.label = "ab\u0000cd"
    expect(b.label == "ab", s"label is '${b.label}'")
    b.delete()

/** Dashes come in (dash, gap) pairs that FLTK reads up to a 0; an odd count
  * is undefined. `Draw.setLineStyle` rejects it.
  */
object LineStyleDashes extends harness.Example:
  def source = harness.Source.regression(
    "setLineStyle rejects an odd number of dash values",
    Gotchas.findings,
    harness.Ref("FLTK manual: fl_line_style dashes", "https://www.fltk.org/doc-1.4/drawing.html"),
  )
  private var main: Window = null

  def run(): Unit =
    main = Gotchas.mainWindow("line style dashes")
    App.run()

  override def selfTest(): Unit =
    import Gotchas.expect
    val rejected =
      try { Draw.setLineStyle(LineStyle.Dash, 1, Seq(4, 2, 1)); false }
      catch case _: IllegalArgumentException => true
    expect(rejected, "an odd dash list was accepted")
    // an even list draws fine
    val s = ImageSurface(40, 20)
    try
      s.drawing {
        Draw.setLineStyle(LineStyle.Dash, 1, Seq(4, 2))
        Draw.line(0, 10, 40, 10)
        Draw.setLineStyle(LineStyle.Solid)
      }
    finally s.close()
