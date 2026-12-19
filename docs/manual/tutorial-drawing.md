# Drawing and custom widgets

In C++ you make a custom FLTK widget by subclassing `Fl_Widget` and overriding `draw()` and `handle()`.
Scala can't subclass a C++ class, and fltk-rs can't either. Instead, you take an existing widget and
attach hooks to it:

- [`draw`](api:Widget.draw) for your own drawing;
- [`handle`](api:Widget.handle) for events (see [Callbacks and events](tutorial-callbacks.md));
- [`resizeCallback`](api:Widget.resizeCallback) to react to resizing.

A custom widget is then a plain Scala class that wraps the widget and keeps the state. This is fltk-rs's
`widget_extends!` pattern, and here it is [`WidgetWrapper`](api:WidgetWrapper).

## The draw hook

FLTK's `howto-draw-an-x` draws an X from corner to corner, and keeps doing so when the window is resized
([fltkexamples/HowtoDrawAnX.scala](../../examples/upstream/src/main/scala/fltkexamples/HowtoDrawAnX.scala)):

```scala
private def drawX(x: Int, y: Int, w: Int, h: Int): CustomWidget =
  val d = CustomWidget(x, y, w, h)
  d.draw({ d =>
    // Draw background - a white filled rectangle
    Draw.setDrawColor(Color.White); Draw.rectf(d.x, d.y, d.w, d.h)
    // Draw black 'X' over base widget's background
    Draw.setDrawColor(Color.Black)
    val (x1, y1) = (d.x, d.y)
    val (x2, y2) = (d.x + d.w - 1, d.y + d.h - 1)
    Draw.line(x1, y1, x2, y2)
    Draw.line(x1, y2, x2, y1)
  }, superDraw = false)
  d

def run(): Unit =
  val win = DoubleWindow(200, 200, "Draw X")
  drawx = drawX(10, 10, win.w - 20, win.h - 20) // put our widget 10 pixels within window edges
  drawx.color = Color.White                    // make widget's background white
  win.end()
  win.resizable(drawx)
  win.show()
  App.run()
```

![fltkexamples/howto_draw_an_x](../screenshots/fltkexamples_howto_draw_an_x.png)

- [`CustomWidget`](api:CustomWidget) is a blank `Fl_Widget` that draws nothing by itself.
- `draw(f, superDraw, superFirst)` takes the widget, typed as its own class. With `superDraw = true` (the
  default), FLTK's own drawing of the widget runs first and yours goes on top. Pass `superFirst = false`
  to draw before it, or `superDraw = false` to replace it.
- **Coordinates are window-relative.** The widget's own area is `(d.x, d.y, d.w, d.h)`, not `(0, 0, w, h)`.
- A widget has one draw hook. Setting another replaces it.

FLTK calls the hook whenever the widget needs repainting. To ask for that, call
[`redraw()`](api:Widget.redraw). Don't draw from a callback directly.

> [!WARNING]
> [`Draw`](api:Draw) calls are only valid **while FLTK is drawing**: inside a draw hook, or while a
> surface is current (see below). Anywhere else there is no graphics context, and FLTK may crash.

## The Draw API

[`Draw`](api:Draw) is FLTK's `fl_draw.H` (Rust's `fltk::draw`). The main groups:

| Group | Calls |
|---|---|
| colour | `setDrawColor(c)`, `setDrawRgbColor(r, g, b)`, `setDrawHexColor(0xRRGGBB)` |
| lines and shapes | `line`, `rect`, `rectf`, `roundedRect`, `loop`, `polygon`, `arc`, `pie`, `point` |
| line style | `setLineStyle(LineStyle.Solid, width)` |
| paths | `beginLine` / `beginPolygon` ... `vertex(x, y)` ... `endLine` / `endPolygon`, `curve`, `circle` |
| transforms | `pushMatrix`, `translate`, `scale`, `rotate`, `popMatrix` |
| text | `setFont(font, size)`, `drawText(s, x, y)`, `drawTextBox(s, x, y, w, h, align)`, `width(s)`, `measure(s)` |
| boxes | `drawBox(boxType, x, y, w, h, color)` draws any FLTK box type |
| clipping | `clipped(x, y, w, h) { ... }` (pops even if the body throws); a raw `pushClip`/`popClip` pair must stay balanced |
| images | `drawImage(pixels, x, y, w, h, depth)`; `image.draw(x, y, w, h)` on an image |

fltk-rs's `pong` draws its paddle from a window draw hook
([rs/Pong.scala](../../examples/upstream/src/main/scala/rs/Pong.scala)):

```scala
wind.draw { _ =>
  paddleDraws += 1
  Draw.setDrawColor(Color.White)
  Draw.rectf(paddlePos, 540, 160, 20)
}
```

A timer moves the ball and calls `wind.redraw()` ([Timers and threads](tutorial-timers-threads.md)).

## A custom widget class

Combine a group, some children, a draw hook and some state, and you have a widget. fltk-rs's
`custom_dial` ([rs/CustomDial.scala](../../examples/upstream/src/main/scala/rs/CustomDial.scala)):

```scala
final class MyDial(x: Int, y: Int, w: Int, h: Int, label: String) extends WidgetWrapper[Group]:
  private var value0 = 0
  val widget: Group  = Group(x, y, w, h).withLabel(label).withAlign(Align.Top)
  private val valueFrame = Frame(widget.x, widget.y + 80, widget.w, 40, "0")
  valueFrame.labelSize = 26
  widget.end()
  widget.draw { w =>
    Draw.setDrawRgbColor(230, 230, 230)
    Draw.pie(w.x, w.y, w.w, w.h, 0, 180)
    Draw.setDrawHexColor(0xb0bf1a)
    Draw.pie(w.x, w.y, w.w, w.h, (100 - value0) * 1.8, 180)
    Draw.setDrawColor(Color.White)
    Draw.pie(w.x - 50 + w.w / 2, w.y - 50 + w.h / 2, 100, 100, 0, 360)
    w.drawChildren()
  }
  export widget.{labelSize, labelSize_=, labelColor, labelColor_=, redraw}

  def value: Int = value0
  def setValue(v: Int): Unit =
    value0 = v
    valueFrame.label = v.toString
    widget.redraw()
```

![rs/custom_dial](../screenshots/rs_custom_dial.png)

- `WidgetWrapper[Group]` only requires `def widget: Group`. Where a widget is expected, pass
  `dial.widget`. This plays the role of Rust's `Deref`. There is deliberately no implicit conversion.
- `export widget.{...}` makes some of the wrapped widget's members part of your class's API.
- The draw hook draws the dial, then calls [`drawChildren()`](api:GroupExt.drawChildren) so the value
  label is drawn on top.
- The C++ group belongs to its parent window, as usual. The wrapper is a plain Scala object that the
  hooks can reach.

For a widget that reacts to the mouse, add a `handle` hook. fltk-rs's `paint` turns a `Frame` into a
canvas: `Push` puts a dot and `Drag` draws a line
([rs/Paint.scala](../../examples/upstream/src/main/scala/rs/Paint.scala)):

```scala
widget.handle { (f, ev) =>
  ev match
    case Event.Push => dot(App.eventX - f.x, App.eventY - f.y); true
    case Event.Drag => lineTo(App.eventX - f.x, App.eventY - f.y); true
    case _          => false
}
```

Returning `true` for `Push` is what makes FLTK send the `Drag` events.

## Drawing into an image: surfaces

`paint` doesn't redraw every stroke on each paint. It draws strokes into an
[`ImageSurface`](api:ImageSurface), an offscreen image, and its draw hook copies that image to the
screen:

```scala
val surf = ImageSurface(widget.w, widget.h)
surf.drawing(Draw.rectfWithColor(0, 0, w, h, Color.White))
widget.onDelete(() => surf.close())

widget.draw { f =>
  Using.resource(surf.image())(_.draw(f.x, f.y, f.w, f.h))
}
```

- [`surf.drawing { ... }`](api:SurfaceDevice.drawing) makes the surface the drawing target for the
  block, so `Draw` calls go into the image. Inside, coordinates start at `(0, 0)`.
- [`surf.image()`](api:ImageSurface.image) returns a new [`RgbImage`](api:RgbImage) snapshot. It is
  `AutoCloseable`, so close it after drawing (`Using.resource`).
- The surface is closed when the widget is deleted (`onDelete`).

`ImageSurface` is also how the example self-tests check what a widget draws: `surf.draw(widget)`
renders it offscreen, and `image().toRgbData` gives the pixels. [Drawing and surfaces](concepts-drawing.md)
covers surfaces in depth: offscreen buffers, SVG files, printing, and the cfltk bugs around them.

## In the fp layer

Drawing is synchronous by nature, so a custom widget stays core code that runs on the GUI thread. The fp
port of `custom_dial`
([examples/fp/src/main/scala/rs/CustomDial.scala](../../examples/fp/src/main/scala/rs/CustomDial.scala))
keeps `MyDial` as a core class (its own copy, with `valueFrame` public). It builds it inside `gui.exec`, and gives the rest of the program a small
`Dial` class whose operations are `IO`s:

```scala
final class Dial(val group: Widget[fltk.Group], d: MyDial):
  def value: IO[Int]             = group.gui.exec(d.value)
  def valueText: IO[String]      = group.gui.exec(d.valueFrame.label)
  def setValue(v: Int): IO[Unit] = group.gui.exec(d.setValue(v))
```
