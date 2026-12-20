package harness

import scala.reflect.ClassTag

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

  /** Presses `b` as a click does, through the button's API: what FLTK's
    * `Fl_Button::handle` does on push and release (src/Fl_Button.cxx#L130-L151).
    * A toggle button (check, light and round buttons too) flips; a radio
    * button turns on and the radio buttons next to it in its group turn
    * off; then the callback runs as the button's `when` asks (by default, on
    * release). No event is sent: cfltk has no way to set FLTK's event data
    * (keys, mouse position), so checks drive widgets through their API.
    */
  def press(b: ButtonExt): Unit =
    val toggle = b.typeCode == 1   // FL_TOGGLE_BUTTON (FL/Fl_Button.H)
    val radio  = b.typeCode == 102 // FL_RADIO_BUTTON
    val old    = b.value
    val now    = if toggle then !old else if radio then true else old
    if (toggle || radio) && now == old then
      if b.when.has(CallbackTrigger.NotChanged) then b.doCallback()
    else
      if radio then
        for g <- b.parent; w <- g.children do w match
          case o: ButtonExt if o.raw != b.raw && o.typeCode == 102 => o.value = false
          case _ => ()
      b.value = now
      b.setChanged()
      if b.when.has(CallbackTrigger.Changed) then b.doCallback()
      if b.when.has(CallbackTrigger.Release) then b.doCallback()

  /** Puts `text` in `input` and runs its callback, as typing it and pressing
    * Enter would for an input whose `when` includes `EnterKey` or `Changed`
    * (through the widget's API: see [[press]]).
    */
  def enter(input: InputExt, text: String): Unit =
    input.value = text
    input.setChanged()
    input.doCallback()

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
