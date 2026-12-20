package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.group as G

// Type-specific APIs of the group widgets (Rust's `fltk::group`): the
// `<Class>Methods` traits are mixed into the generated classes, the
// `<Class>Statics` traits into their companions (tools/bindgen).

/** `X.defaultFill()`: a widget filling its parent (the current group), like
  * Rust's `X::default_fill()`. Works for every widget companion.
  */
extension [W <: Widget](c: WidgetCompanion[W])
  def defaultFill(): W = c.apply().sizeOfParent().centerOfParent()

// ----------------------------------------------------------------- Flex ----

/** A row or column of children (FLTK's `Fl_Flex`). Children without a fixed
  * size share the free space.
  *
  * Like Rust's fltk (not FLTK), `Flex(...)` / `Flex()` make a ROW with a
  * 5 px gap; use `.column()` (or `Flex.column()`) for a column.
  *
  * FLTK lays a Flex out when it's drawn or resized. After changing children
  * (adding, hiding, `fixed`...) of a shown Flex, call [[layout]].
  */
trait FlexMethods:
  self: Flex =>
  private def fp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Flex]]

  /** Makes it a column (children stacked vertically). */
  def column(): this.type = { typeCode = FlexType.Column.code; layout(); this }
  /** Makes it a row (children side by side). */
  def row(): this.type = { typeCode = FlexType.Row.code; layout(); this }
  def flexType: FlexType = FlexType(typeCode)
  def isRow: Boolean = typeCode == FlexType.Row.code

  /** Gives `w` a fixed width (row) or height (column); 0 makes it flexible again. */
  def fixed(w: Widget, size: Int): Unit = G.Fl_Flex_set_size(fp, w.widgetPtr, size)
  /** Same as [[fixed]] (Rust's older name). */
  def setSize(w: Widget, size: Int): Unit = fixed(w, size)

  /** Recomputes the children's positions and sizes now. */
  def layout(): Unit = { resize(x, y, w, h); redraw() }
  /** Same as [[layout]] (Rust's name). */
  def recalc(): Unit = layout()

  /** Space around the children (all four sides). */
  def margin: Int = G.Fl_Flex_margin(fp)
  def margin_=(m: Int): Unit = G.Fl_Flex_set_margin(fp, m)
  def setMargin(m: Int): Unit = margin = m
  /** (left, top, right, bottom) margins. */
  def margins: (Int, Int, Int, Int) =
    val q = fp
    Zone { val a = alloc[CInt](4); G.Fl_Flex_margins(q, a, a + 1, a + 2, a + 3); (a(0), a(1), a(2), a(3)) }
  def setMargins(left: Int, top: Int, right: Int, bottom: Int): Unit =
    G.Fl_Flex_set_margins(fp, left, top, right, bottom)
  /** Space between children (FLTK's `gap`, Rust's `pad`/`spacing`). */
  def pad: Int = G.Fl_Flex_pad(fp)
  def pad_=(p: Int): Unit = G.Fl_Flex_set_pad(fp, p)
  def setPad(p: Int): Unit = pad = p
  def spacing: Int = pad
  def spacing_=(p: Int): Unit = pad = p
  def setSpacing(p: Int): Unit = pad = p

trait FlexStatics extends WidgetCompanion[Flex]:
  /** A row with a 5 px gap (Rust's defaults; FLTK's are column, no gap). */
  override def apply(x: Int, y: Int, w: Int, h: Int, label: String): Flex =
    val f = super.apply(x, y, w, h, label)
    f.typeCode = FlexType.Row.code
    f.pad = 5
    f
  /** A zero-sized row, for the builder helpers. */
  def row(): Flex = apply().row()
  /** A zero-sized column, for the builder helpers. */
  def column(): Flex = apply().column()

// ----------------------------------------------------------------- Grid ----

/** Alignment of a widget in a [[Grid]] cell (FLTK's `Fl_Grid_Align`). */
opaque type GridAlign = Int
object GridAlign:
  inline def apply(code: Int): GridAlign = code
  val Center: GridAlign       = 0x0000
  val Top: GridAlign          = 0x0001
  val Bottom: GridAlign       = 0x0002
  val Left: GridAlign         = 0x0004
  val Right: GridAlign        = 0x0008
  val Horizontal: GridAlign   = 0x0010
  val Vertical: GridAlign     = 0x0020
  val Fill: GridAlign         = 0x0030
  val Proportional: GridAlign = 0x0040
  val TopLeft: GridAlign      = Top | Left
  val TopRight: GridAlign     = Top | Right
  val BottomLeft: GridAlign   = Bottom | Left
  val BottomRight: GridAlign  = Bottom | Right
  extension (v: GridAlign)
    inline def code: Int = v
    inline def |(o: GridAlign): GridAlign = v | o

/** A grid layout (FLTK's `Fl_Grid`): `setLayout(rows, cols)`, then place each
  * child with `setWidget`. Rows/columns grow by their weights.
  */
trait GridMethods:
  self: Grid =>
  private def gp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Grid]]

  /** Sets the number of rows and columns; margin and gap -1 keep the current ones. */
  def setLayout(rows: Int, cols: Int, margin: Int = -1, gap: Int = -1): Unit =
    G.Fl_Grid_set_layout(gp, rows, cols, margin, gap)
  /** Rust's `set_layout_ext`. */
  def setLayoutExt(rows: Int, cols: Int, margin: Int, gap: Int): Unit = setLayout(rows, cols, margin, gap)
  /** Recomputes the children's positions now. */
  def layout(): Unit = G.Fl_Grid_layout(gp)
  /** Removes all cells (the children stay). */
  def clearLayout(): Unit = G.Fl_Grid_clear_layout(gp)
  def needLayout: Boolean = G.Fl_Grid_need_layout(gp) != 0
  def needLayout_=(on: Boolean): Unit = G.Fl_Grid_set_need_layout(gp, if on then 1 else 0)
  def setMargin(left: Int, top: Int, right: Int, bottom: Int): Unit = G.Fl_Grid_set_margin(gp, left, top, right, bottom)
  def setMargins(left: Int, top: Int, right: Int, bottom: Int): Unit = setMargin(left, top, right, bottom)
  def setGap(rowGap: Int, colGap: Int): Unit = G.Fl_Grid_set_gap(gp, rowGap, colGap)

  /** Puts child `w` in cell (row, col). Throws if `w` isn't a child or the
    * cell is outside the layout.
    */
  def setWidget(w: Widget, row: Int, col: Int, align: GridAlign = GridAlign.Fill): Unit =
    if G.Fl_Grid_set_widget(gp, w.widgetPtr, row, col, align.code.toShort.toUShort) == null then
      throw IllegalArgumentException(s"Grid.setWidget($w, $row, $col): not a child, or outside the layout")
  /** Puts child `w` over the cells `rows` x `cols` (ranges, e.g. `0 until 2`). */
  def setWidget(w: Widget, rows: Range, cols: Range, align: GridAlign): Unit =
    val r = G.Fl_Grid_set_widget_ext(gp, w.widgetPtr, rows.start, cols.start, rows.size, cols.size,
      align.code.toShort.toUShort)
    if r == null then throw IllegalArgumentException(s"Grid.setWidget($w, $rows, $cols): not a child, or outside the layout")
  def setWidget(w: Widget, rows: Range, cols: Range): Unit = setWidget(w, rows, cols, GridAlign.Fill)

  def setColWidth(col: Int, width: Int): Unit   = G.Fl_Grid_set_col_width(gp, col, width)
  def setColWeight(col: Int, weight: Int): Unit = G.Fl_Grid_set_col_weight(gp, col, weight)
  def setColGap(col: Int, gap: Int): Unit       = G.Fl_Grid_set_col_gap(gp, col, gap)
  def setRowHeight(row: Int, height: Int): Unit = G.Fl_Grid_set_row_height(gp, row, height)
  def setRowWeight(row: Int, weight: Int): Unit = G.Fl_Grid_set_row_weight(gp, row, weight)
  def setRowGap(row: Int, gap: Int): Unit       = G.Fl_Grid_set_row_gap(gp, row, gap)
  /** Draws the cell borders (for debugging layouts). */
  def showGrid(on: Boolean): Unit = G.Fl_Grid_show_grid(gp, if on then 1 else 0)
  def showGrid(on: Boolean, color: Color): Unit =
    G.Fl_Grid_show_grid_with_color(gp, if on then 1 else 0, color.code.toUInt)
  /** Prints the layout to stderr (any level above 0; 0 prints nothing). */
  def debug(level: Int): Unit = G.Fl_Grid_debug(gp, level)

// ----------------------------------------------------------------- Tabs ----

/** What Tabs do when the tabs don't fit (FLTK's `Fl_Tabs::OVERFLOW_*`). */
opaque type TabsOverflow = Int
object TabsOverflow:
  inline def apply(code: Int): TabsOverflow = code
  val Compress: TabsOverflow = 0
  val Clip: TabsOverflow     = 1
  val Pulldown: TabsOverflow = 2
  val Drag: TabsOverflow     = 3
  extension (v: TabsOverflow) inline def code: Int = v

/** Tabs (FLTK's `Fl_Tabs`): each child group is a tab, labelled with its label. */
trait TabsMethods:
  self: Tabs =>
  private def tp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Tabs]]

  /** The selected tab (child). */
  def value: Option[Widget] = Widget.fromRaw(G.Fl_Tabs_value(tp))
  /** Selects tab `w`; throws if it isn't a child. (FLTK returns 0 both for
    * "not a child" and "already selected", so membership is checked first.)
    */
  def value_=(w: Widget): Unit =
    if find(w) >= childCount then throw IllegalArgumentException(s"$w is not a tab of $self")
    G.Fl_Tabs_set_value(tp, w.widgetPtr)
    ()
  def setValue(w: Widget): Unit = value = w
  /** The tab being pushed (mouse down on its label), if any. */
  def push: Option[Widget] = Widget.fromRaw(G.Fl_Tabs_push(tp))
  def push_=(w: Option[Widget]): Unit = setPush(w)
  def setPush(w: Option[Widget]): Unit = { G.Fl_Tabs_set_push(tp, w.fold(null)(_.widgetPtr)); () }
  /** The area left for the tabs' contents, as (x, y, w, h). */
  def clientArea: (Int, Int, Int, Int) =
    val q = tp
    Zone { val a = alloc[CInt](4); G.Fl_Tabs_client_area(q, a, a + 1, a + 2, a + 3); (a(0), a(1), a(2), a(3)) }
  def tabAlign: Align = Align(G.Fl_Tabs_tab_align(tp))
  def tabAlign_=(a: Align): Unit = G.Fl_Tabs_set_tab_align(tp, a.code)
  def setTabAlign(a: Align): Unit = tabAlign = a
  def handleOverflow(ov: TabsOverflow): Unit = G.Fl_Tabs_handle_overflow(tp, ov.code)

  /** Sizes every child group to the area under the tab row (`tabHeight` px
    * high), now and whenever the Tabs are resized. Rust's `auto_layout`.
    * A fixed tab height avoids FLTK recomputing it from the children (which
    * makes the tab row grow when children were resized oddly).
    */
  def autoLayout(tabHeight: Int = 30): Unit =
    def place(x: Int, y: Int, w: Int, h: Int): Unit =
      children.filter(_.isGroup).foreach(_.resize(x, y + tabHeight, w, h - tabHeight))
    place(x, y, w, h)
    this.resizeCallback((_, x, y, w, h) => place(x, y, w, h))

// ----------------------------------------------------------------- Tile ----

/** Resizable panes (FLTK's `Fl_Tile`). Its children must cover its whole area
  * without gaps or overlaps (dragging the borders between them resizes them).
  */
trait TileMethods:
  self: Tile =>
  private def tp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Tile]]
  /** Drags the border crossing at (oldX, oldY) to (newX, newY), as the user would. */
  def moveIntersection(oldX: Int, oldY: Int, newX: Int, newY: Int): Unit =
    G.Fl_Tile_move_intersection(tp, oldX, oldY, newX, newY)
  /** The smallest (and largest) size of child `index` when borders are
    * dragged. FLTK 1.4 ignores the maximum (FL/Fl_Tile.H); the defaults are
    * FLTK's.
    */
  def sizeRangeByIndex(index: Int, minW: Int, minH: Int, maxW: Int = Int.MaxValue, maxH: Int = Int.MaxValue): Unit =
    G.Fl_Tile_size_range_by_index(tp, index, minW, minH, maxW, maxH)
  /** As [[sizeRangeByIndex]], for child `w`. */
  def sizeRangeByChild(w: Widget, minW: Int, minH: Int, maxW: Int = Int.MaxValue, maxH: Int = Int.MaxValue): Unit =
    G.Fl_Tile_size_range_by_child(tp, w.widgetPtr, minW, minH, maxW, maxH)

// --------------------------------------------------------------- Wizard ----

/** Shows one child at a time (FLTK's `Fl_Wizard`). */
trait WizardMethods:
  self: Wizard =>
  private def wp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Wizard]]
  def next(): Unit = G.Fl_Wizard_next(wp)
  def prev(): Unit = G.Fl_Wizard_prev(wp)
  /** The child shown. */
  def currentWidget: Option[Widget] = Widget.fromRaw(G.Fl_Wizard_value(wp))
  def currentWidget_=(w: Widget): Unit = setCurrentWidget(w)
  def setCurrentWidget(w: Widget): Unit = G.Fl_Wizard_set_value(wp, w.widgetPtr)
  def value: Option[Widget] = currentWidget
  def value_=(w: Widget): Unit = setCurrentWidget(w)
  /** Index of the child shown. */
  def index: Option[Int] = currentWidget.map(find)
  /** Shows child `i`; throws IndexOutOfBoundsException if there's none. */
  def index_=(i: Int): Unit = setIndex(i)
  def setIndex(i: Int): Unit =
    setCurrentWidget(child(i).getOrElse(throw IndexOutOfBoundsException(s"Wizard has no child $i")))

// ----------------------------------------------------------------- Pack ----

/** Stacks its children (FLTK's `Fl_Pack`), vertically or horizontally
  * (`PackType`): only their height (resp. width) is used. Note FLTK lays a
  * Pack out when DRAWING it: positions are only right after a redraw.
  */
trait PackMethods:
  self: Pack =>
  private def pp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Pack]]
  def spacing: Int = G.Fl_Pack_spacing(pp)
  def spacing_=(s: Int): Unit = G.Fl_Pack_set_spacing(pp, s)
  def setSpacing(s: Int): Unit = spacing = s
  def packType: PackType = PackType(typeCode)
  def packType_=(t: PackType): Unit = typeCode = t.code
  /** Gives every child an equal share of the length (Rust's `auto_layout`). */
  def autoLayout(): Unit =
    val n = childCount
    if n > 0 then
      val sp = spacing * (n - 1)
      val vertical = typeCode == PackType.Vertical.code
      val cw = (w - sp) / n
      val ch = (h - sp) / n
      children.foreach(c => if vertical then c.setSize(c.w, ch) else c.setSize(cw, c.h))

// --------------------------------------------------------------- Scroll ----

/** A scrollable group (FLTK's `Fl_Scroll`). Its two scrollbars are its last
  * two children: [[contents]] leaves them out. `clear()` keeps them.
  */
trait ScrollMethods:
  self: Scroll =>
  private def sp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Scroll]]
  /** The vertical scrollbar (created by FLTK). */
  def scrollbar: Scrollbar =
    Widget.fromRaw(G.Fl_Scroll_scrollbar(sp)).get.asInstanceOf[Scrollbar]
  def hscrollbar: Scrollbar =
    Widget.fromRaw(G.Fl_Scroll_hscrollbar(sp)).get.asInstanceOf[Scrollbar]
  /** The children without the two scrollbars. */
  def contents: IndexedSeq[Widget] =
    val (v, hz) = (scrollbar, hscrollbar)
    children.filterNot(c => c == v || c == hz)
  def xposition: Int = G.Fl_Scroll_xposition(sp)
  def yposition: Int = G.Fl_Scroll_yposition(sp)
  def scrollTo(x: Int, y: Int): Unit = G.Fl_Scroll_scroll_to(sp, x, y)
  /** Scrollbar width; 0 means the global `App.scrollbarSize`. */
  def scrollbarSize: Int = G.Fl_Scroll_scrollbar_size(sp)
  def scrollbarSize_=(s: Int): Unit = G.Fl_Scroll_set_scrollbar_size(sp, s)
  def setScrollbarSize(s: Int): Unit = scrollbarSize = s
  def scrollType: ScrollType = ScrollType(typeCode)
  def scrollType_=(t: ScrollType): Unit = typeCode = t.code
  /** Keeps a single content child the size of the Scroll (Rust's `auto_layout`). */
  def autoLayout(): Unit =
    this.resizeCallback { (s, x, y, w, h) =>
      s.contents match
        case Seq(c) => c.resize(x, y, w, h)
        case _      => ()
    }

// --------------------------------------------------------- ColorChooser ----

/** The RGB/HSV color picker widget (FLTK's `Fl_Color_Chooser`). */
trait ColorChooserMethods:
  self: ColorChooser =>
  private def cp = raw.asInstanceOf[Ptr[fltk.sys.Fl_Color_Chooser]]
  /** Components, 0.0 to 1.0. */
  def r: Double = G.Fl_Color_Chooser_r(cp)
  def g: Double = G.Fl_Color_Chooser_g(cp)
  def b: Double = G.Fl_Color_Chooser_b(cp)
  /** The color as (r, g, b), 0-255. */
  def rgbColor: (Int, Int, Int) = ((r * 255).round.toInt, (g * 255).round.toInt, (b * 255).round.toInt)
  /** The color as 0xRRGGBB. */
  def hexColor: Int = { val (r, g, b) = rgbColor; (r << 16) | (g << 8) | b }
  /** The color as an FLTK [[Color]]. */
  def selectedColor: Color = { val (r, g, b) = rgbColor; Color.rgb(r, g, b) }
  /** Sets the color (0-255 each). True if it changed. */
  def setRgb(r: Int, g: Int, b: Int): Boolean = G.Fl_Color_Chooser_set_rgb(cp, r / 255.0, g / 255.0, b / 255.0) != 0
  def setTupleRgb(c: (Int, Int, Int)): Boolean = setRgb(c._1, c._2, c._3)
