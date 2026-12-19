# Layouts: Flex, Grid, Pack and by hand

FLTK places widgets at absolute coordinates. A group's resize rules decide what happens when the
window changes size. FLTK 1.4 adds two layout groups, `Fl_Flex` and `Fl_Grid`, which compute the
positions for you. This chapter shows each approach with a real example.

| Approach | Class | Good for |
|---|---|---|
| Absolute positions + `resizable` | any group | small fixed dialogs; FLTK's classic way |
| Row/column | [`Flex`](api:Flex) | toolbars, forms, most layouts |
| Grid | [`Grid`](api:Grid) | forms with aligned labels and fields |
| Stack | [`Pack`](api:Pack) | lists of same-sized widgets, often in a `Scroll` |

## By hand

Give every widget its `(x, y, w, h)`. Inside a window, coordinates are relative to the window. Inside
a group, they are still relative to the *window*, not to the group. Then pick what stretches with
[`resizable`](api:GroupExt.resizable). This is the [plain](../../examples/plain/src/main/scala/Plain.scala)
example:

```scala
val win   = Window(340, 200, "Plain FLTK: callbacks + mutable state")
val name  = Input(110, 20, 200, 30, "Your name:")
val label = Frame(10, 60, 320, 60, "Nobody greeted yet")
val greet = Button(60, 140, 100, 40, "Greet")
val quit  = Button(180, 140, 100, 40, "Quit")
win.end()
```

The window has no resizable child, so the user can't resize it. FLTK's resize rules can be subtle.
They come from the C++ docs ("How does resizing work?"), and the ports in
[fltktest](../../examples/upstream/src/main/scala/fltktest) (`resize_example1` to `resize_example5c`,
`resize_rule`) check the actual geometry after a resize.

The builder helpers position widgets relative to each other: [`belowOf`](api:Widget.belowOf),
[`rightOf`](api:Widget.rightOf), [`leftOf`](api:Widget.leftOf), [`aboveOf`](api:Widget.aboveOf),
[`centerOf`](api:Widget.centerOf), [`sizeOf`](api:Widget.sizeOf).

## Flex: rows and columns

A [`Flex`](api:Flex) lays out its children in one row or one column. Children without a fixed size
share the free space equally. fltk-rs's `hello_flex`
([rs/HelloFlex.scala](../../examples/upstream/src/main/scala/rs/HelloFlex.scala)):

```scala
val wind = Window().withSize(400, 300)
val col = Flex.defaultFill().column()
col.setMargins(120, 80, 120, 80)
val frame = Frame()
val but = Button().withLabel("Click me!")
col.fixed(but, 40)
col.end()
wind.end()
wind.show()
```

- `Flex.defaultFill()` fills the current group (the window). `.column()` stacks the children vertically.
  [`row()`](api:Flex.row) puts them side by side.
- [`setMargins(left, top, right, bottom)`](api:Flex.setMargins) sets the space inside the edges.
  [`setPad`](api:Flex.setPad) (FLTK's `gap`) sets the space between children.
- [`fixed(w, size)`](api:Flex.fixed) gives one child a fixed height in a column, or a fixed width in a
  row. Here the button is 40 px tall and the frame takes the rest. `fixed(w, 0)` makes it flexible again.
- The children were created with `Frame()` and `Button()`, zero-sized. The Flex sets their size.

> [!WARNING]
> **Defaults differ between FLTK and fltk-rs.** FLTK's `Fl_Flex` starts as a column with no gap. Here
> `Flex(...)` follows fltk-rs: a **row** with a 5 px gap. Code ported from C++ or go-fltk lays out
> sideways unless you call `.column()` and `setPad(0)`. See
> [Findings §8.6](../FINDINGS.md#86-fl_flex-defaults-differ-between-fltk-and-fltk-rs-binding-pitfall).

Nesting rows inside columns builds whole forms. fltk-rs's `flex` example builds a login panel from
nested Flexes, with empty `Frame()`s as flexible spacers
([rs/Flex.scala](../../examples/upstream/src/main/scala/rs/Flex.scala)):

```scala
val urow = fltk.Flex().row()
Frame().withLabel("Username:").withAlign(Align.Inside | Align.Right)
val username = Input()
urow.fixed(username, 180)
urow.end()
```

![rs/flex](../screenshots/rs_flex.png)

FLTK computes a Flex's layout when the Flex is resized or drawn. If you change a shown Flex (add or
hide children, change a `fixed` size), call [`layout()`](api:Flex.layout).

## Grid

A [`Grid`](api:Grid) has rows and columns. You place each child in a cell with
[`setWidget`](api:Grid.setWidget). go-fltk's grid example puts five buttons in a 3×3 grid
([go/Grid.scala](../../examples/upstream/src/main/scala/go/Grid.scala)):

```scala
val win = Window(320, 180, "")
grid = fltk.Grid(0, 0, win.w, win.h)
grid.setLayout(3, 3, 10, 10)
grid.color = Color.White
val buttons = Seq("New", "Options", "About", "Help", "Quit").map(l => Button(0, 0, 0, 0, l))
val cells = Seq((0, 0), (0, 2), (1, 1), (2, 0), (2, 2))
buttons.zip(cells).foreach { case (b, (r, c)) => grid.setWidget(b, r, c, GridAlign.Fill) }
grid.showGrid(false)
grid.end()
win.end()
win.resizable(grid)
```

- [`setLayout(rows, cols, margin, gap)`](api:Grid.setLayout) sets the size of the grid.
- `setWidget(w, row, col, align)` places a child. A [`GridAlign`](api:GridAlign) says how it sits in
  the cell (`Fill`, `Center`, `Left`, ...). Ranges make a child span cells:
  `grid.setWidget(title, 1 until 2, 3 until 5, GridAlign.Horizontal | GridAlign.Center)` (from
  [fltktest/GridLogin.scala](../../examples/upstream/src/main/scala/fltktest/GridLogin.scala)).
- `setWidget` **throws** `IllegalArgumentException` if the widget isn't a child of the grid, or if the
  cell is outside the layout. cfltk only returns null in that case, which is easy to miss.
- Column widths, row heights, weights and gaps: [`setColWidth`](api:Grid.setColWidth),
  [`setColWeight`](api:Grid.setColWeight), [`setRowHeight`](api:Grid.setRowHeight),
  [`setRowWeight`](api:Grid.setRowWeight), [`setGap`](api:Grid.setGap).
- `showGrid(true)` draws the cell borders, which helps when debugging a layout.

![go/grid](../screenshots/go_grid.png)

## Pack

A [`Pack`](api:Pack) stacks its children vertically or horizontally (a [`PackType`](api:PackType)). It
uses only their height, or their width, and fills the other direction. It is often put in a
[`Scroll`](api:Scroll). From FLTK's `test/pack.cxx`, through fltkhs
([fltkhs/Pack.scala](../../examples/upstream/src/main/scala/fltkhs/Pack.scala)):

```scala
val w = DoubleWindow(360, 370, "")
val scrolled = Scroll(10, 10, 340, 285)
pack = fltk.Pack(10, 10, 340, 285)
pack.box = BoxType.DownFrame
for i <- 1 to 24 do Button(25 + i * 10, 25 + i * 10, 25, 25, s"b$i")
pack.end()
w.resizable(w)
scrolled.end()
```

The spacing between children is [`spacing`](api:Pack.spacing). Switch the direction with
[`packType`](api:Pack.packType).

> [!NOTE]
> FLTK lays a Pack out when it is **drawn**, so child positions are only right after a redraw. The
> example's self-test calls `App.flush()` before it checks the positions.

## Other containers

These groups are not layouts, but you will meet them in the same place:

| Class | FLTK | What it does | Example |
|---|---|---|---|
| [`Scroll`](api:Scroll) | `Fl_Scroll` | scrollable area bigger than its size | [fltktest/Scroll.scala](../../examples/upstream/src/main/scala/fltktest/Scroll.scala) |
| [`Tabs`](api:Tabs) | `Fl_Tabs` | one child group visible at a time, chosen by tabs | [rs/Tabs.scala](../../examples/upstream/src/main/scala/rs/Tabs.scala) |
| [`Tile`](api:Tile) | `Fl_Tile` | children the user resizes by dragging the borders | [rs/Tile.scala](../../examples/upstream/src/main/scala/rs/Tile.scala) |
| [`Wizard`](api:Wizard) | `Fl_Wizard` | one child at a time, with next/prev | [rs/Wizard.scala](../../examples/upstream/src/main/scala/rs/Wizard.scala) |
| [`Group`](api:Group) | `Fl_Group` | plain container | most examples |

A `Scroll` keeps its two scrollbars as its last two children
([Findings §8.3](../FINDINGS.md#83-fl_scroll-keeps-its-two-scrollbars-as-its-last-children-fltk-behaviour)).
`Scroll.contents` returns the children without them.

## In the fp layer

`fltk-effect` creates children as `Resource`s from their parent: `win.button(...)`, `win.frame(...)`,
or `parent.child(fltk.Flex(...))` for any core widget. The layout code inside is the same core
code, run with `exec`. [examples/fp/src/main/scala/rs/HelloFlex.scala](../../examples/fp/src/main/scala/rs/HelloFlex.scala)
is the fp version of `hello_flex`.
