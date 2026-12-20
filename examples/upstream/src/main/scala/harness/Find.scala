package harness

import scala.reflect.ClassTag
import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*

import fltk.*

/** Finds the widgets of a running program from outside, so the programs in
  * examples/learn need no test hooks: their checks look widgets up by type
  * and label, in the order FLTK holds them (windows, then children depth
  * first, i.e. creation order within a group).
  */
object Find:
  def widgets: List[Widget] = App.windows.flatMap(tree)

  private def tree(w: Widget): List[Widget] = w :: (w match
    case g: GroupExt => (0 until g.childCount).toList.flatMap(i => g.child(i).toList.flatMap(tree))
    case _           => Nil)

  /** Every widget of type `W`, in order. */
  def all[W <: Widget](using ct: ClassTag[W]): List[W] = widgets.collect { case w: W => w }

  /** The widget of type `W` with this label; throws if there's none. */
  def labelled[W <: Widget](label: String)(using ct: ClassTag[W]): W =
    all[W].find(_.label == label).getOrElse(
      throw AssertionError(s"no ${ct.runtimeClass.getSimpleName} labelled '$label' in ${widgets.map(_.label).filter(_.nonEmpty)}"))

  /** The only window shown. */
  def window: WindowExt = App.windows match
    case List(w) => w
    case ws      => throw AssertionError(s"${ws.size} windows shown")

  /** Presses a key as the user would: sets FLTK's event data and sends a
    * key-down to window `to` (by default the only window shown). FLTK
    * dispatches it as usual: to the grab (an open menu) or the focused widget
    * and its parents, then as a shortcut to every widget (`Fl::handle_` in
    * src/Fl.cxx). `text` is what the key types ("" for Enter, Esc, arrows);
    * `state` the modifiers held; `original` the key before NumLock is applied
    * (`Fl::event_original_key`), when it differs: keypad 7 with NumLock off
    * is `Key.Home` from `Key(Key.KP.code + '7')`. True if a widget used it.
    */
  def key(k: Key, text: String = "", state: Shortcut = Shortcut.None, original: Option[Key] = None,
          to: WindowExt = window): Boolean =
    val bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8)
    require(bytes.length < KeyTextSize, s"key text '$text' is too long")
    for i <- bytes.indices do keyText(i) = bytes(i)
    keyText(bytes.length) = 0.toByte
    FlEvent.keysym = k.code
    FlEvent.originalKeysym = original.getOrElse(k).code
    FlEvent.text = keyText
    FlEvent.length = bytes.length
    FlEvent.state = state.code
    App.handle(Event.KeyDown, to)

  /** Types `s` into the focused widget, one key per character. */
  def typeText(s: String): Unit = s.foreach(c => key(Key.fromChar(c), c.toString))

  /** FLTK's event data (`Fl::e_keysym` & co, static members in FL/Fl.H),
    * reached by their C++ symbol names: neither cfltk nor fltk-core can set
    * them (as in fltkexamples/HowtoRemapNumpadKeyboardKeys).
    */
  @extern
  private object FlEvent:
    @name("_ZN2Fl6e_textE") var text: CString = extern
    @name("_ZN2Fl8e_lengthE") var length: CInt = extern
    @name("_ZN2Fl8e_keysymE") var keysym: CInt = extern
    @name("_ZN2Fl17e_original_keysymE") var originalKeysym: CInt = extern
    @name("_ZN2Fl7e_stateE") var state: CInt = extern

  private val KeyTextSize = 32
  // Writable and never freed: FLTK keeps pointing at it, and may change the
  // case of its first letter to try a shortcut again (Fl::handle_).
  private val keyText: CString = stdlib.malloc(KeyTextSize).asInstanceOf[CString]

  /** Picks the menu item at `path` ("&File/&Save") as a click would, without
    * opening the menu: what `Fl_Menu_::picked` and `Fl_Menu_::setonly` do
    * (src/Fl_Menu_.cxx). A toggle item flips; a radio item turns on and the
    * radio items next to it (up to a divider) turn off; the item becomes the
    * menu's value; then the item's own callback runs (cfltk runs nothing for
    * an item without one: call the menu's `doCallback()` for those).
    */
  def pickMenuItem(menu: MenuExt, path: String): MenuItem =
    val i    = menu.findIndex(path)
    val item = menu.at(i).getOrElse(throw AssertionError(s"no menu item '$path'"))
    def radioAt(j: Int) = menu.at(j).exists(it => it.label.isDefined && it.isRadio)
    def divider(j: Int) = menu.mode(j).has(MenuFlag.MenuDivider)
    if item.isRadio then
      if !item.value then
        var j = i
        while !divider(j) && radioAt(j + 1) do { j += 1; menu.at(j).foreach(_.clear()) }
        j = i - 1
        while j >= 0 && radioAt(j) && !divider(j) do { menu.at(j).foreach(_.clear()); j -= 1 }
        item.set()
    else if item.isCheckbox then (if item.value then item.clear() else item.set())
    menu.setItem(item)
    item.doCallback(menu)
    item

  /** Mouse input as the user's: sets FLTK's event data and sends `e` (Push,
    * Drag, Released, or Move) to `on`'s window, which FLTK dispatches as usual
    * (`Fl::handle_` in src/Fl.cxx): a push goes to the widget under the
    * point, drags and the release to the widget that took the push; a move
    * makes the widget under the point `App.belowMouse` (`Fl_Group::handle`,
    * src/Fl_Group.cxx), as the user's mouse moving there first would. (x, y)
    * are window coordinates, like widgets' own x and y; `clicks` is 1 for the
    * second click of a double-click (`Fl::event_clicks`). True if a widget
    * used it.
    */
  def mouse(e: Event, on: Widget, x: Int, y: Int, button: Int = 1, clicks: Int = 0): Boolean =
    val win = on.topWindow.getOrElse(throw AssertionError(s"'${on.label}' is in no window"))
    FlMouse.x = x
    FlMouse.y = y
    FlMouse.xRoot = win.x + x
    FlMouse.yRoot = win.y + y
    FlMouse.clicks = clicks
    FlMouse.isClick = if e == Event.Drag then 0 else 1
    FlEvent.keysym = Key.Button.code + button // Fl::event_button() is e_keysym - FL_Button
    // the buttons held: FL_BUTTON(n) in FL/Enumerations.H; none after a release or in a move
    FlEvent.state = if e == Event.Released || e == Event.Move then 0 else 0x00800000 << button
    App.handle(e, win)

  /** A left click (push, then release) at (x, y) in `on`'s window. */
  def click(on: Widget, x: Int, y: Int, clicks: Int = 0): Unit =
    mouse(Event.Push, on, x, y, clicks = clicks)
    mouse(Event.Released, on, x, y, clicks = clicks)

  /** A left-button drag along `points` (window coordinates): push at the
    * first, drag through the others, release at the last.
    */
  def drag(on: Widget, points: Seq[(Int, Int)]): Unit =
    require(points.nonEmpty, "no points to drag through")
    mouse(Event.Push, on, points.head._1, points.head._2)
    for (x, y) <- points.tail do mouse(Event.Drag, on, x, y)
    mouse(Event.Released, on, points.last._1, points.last._2)

  /** FLTK's mouse event data, like [[FlEvent]]. */
  @extern
  private object FlMouse:
    @name("_ZN2Fl3e_xE") var x: CInt = extern
    @name("_ZN2Fl3e_yE") var y: CInt = extern
    @name("_ZN2Fl8e_x_rootE") var xRoot: CInt = extern
    @name("_ZN2Fl8e_y_rootE") var yRoot: CInt = extern
    @name("_ZN2Fl8e_clicksE") var clicks: CInt = extern
    @name("_ZN2Fl10e_is_clickE") var isClick: CInt = extern

  /** The texts `w` draws, in the order it draws them, for checking what a
    * widget with its own drawing shows: `w` is drawn into an SVG file in a
    * temp dir, where FLTK writes each string as a `<text>` element
    * (`Fl_SVG_Graphics_Driver::draw` in src/drivers/SVG/Fl_SVG_File_Surface.cxx,
    * which escapes &, < and >).
    */
  def drawnTexts(w: Widget): List[String] =
    val f = java.io.File.createTempFile("fltk-check", ".svg")
    try
      scala.util.Using.resource(SvgFileSurface(w.w max 1, w.h max 1, f.getPath))(_.draw(w))
      val svg = String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
      "<text[^>]*>([^<]*)</text>".r.findAllMatchIn(svg).toList
        .map(_.group(1).replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&"))
    finally { val _ = f.delete() }

  /** Runs `program` (a program's `main`) keeping a copy of what it prints
    * through Scala's `Console` (`println`), from threads it starts too, for
    * checks of programs that report by printing: [[printed]] returns it. The
    * text still goes to stdout. (`Console.withOut` holds a DynamicVariable,
    * which threads started inside inherit.)
    */
  def keepingOutput(program: => Unit): Unit =
    val out = Console.out
    val both = java.io.PrintStream(
      new java.io.OutputStream:
        def write(b: Int): Unit = { out.write(b); kept.write(b) }
        override def write(b: Array[Byte], off: Int, len: Int): Unit = { out.write(b, off, len); kept.write(b, off, len) }
        override def flush(): Unit = out.flush()
      ,
      true,
    )
    Console.withOut(both)(program)

  /** The lines printed so far inside [[keepingOutput]]. */
  def printed: List[String] = kept.toString("UTF-8").linesIterator.toList

  private val kept = java.io.ByteArrayOutputStream() // its methods are synchronized

  /** The macOS system menu bar. FLTK takes a `SysMenuBar` out of its window
    * (it lives in the screen's menu bar), so [[all]] can't find it; FLTK keeps
    * it in the global `fl_sys_menu_bar` (FL/Fl_Sys_Menu_Bar.H).
    */
  def sysMenuBar: SysMenuBar =
    Widget.fromRaw(SysMenu.bar).collect { case m: SysMenuBar => m }
      .getOrElse(throw AssertionError("no system menu bar"))

  @extern
  private object SysMenu:
    @name("fl_sys_menu_bar") var bar: Ptr[Byte] = extern
