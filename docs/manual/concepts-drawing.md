# Drawing and surfaces

FLTK draws through a *current drawing target*: normally the window being redrawn, or an offscreen
buffer, an image, an SVG file or a printer page. The functions in [`Draw`](api:Draw) (FLTK's
`fl_draw.H`, fltk-rs's `fltk::draw`) always draw to the current target. This chapter explains when
there is one, how coordinates work, and how to draw somewhere other than the screen.

## When you may draw

`Draw` calls are valid only while FLTK has a graphics context:

1. Inside a widget's `draw` hook, while FLTK redraws the window.
2. Between `begin()` and `end()` of an [`Offscreen`](api:Offscreen), or inside its `drawing { }`.
3. While a surface is current: inside `surface.drawing { }` of an [`ImageSurface`](api:ImageSurface),
   an [`SvgFileSurface`](api:SvgFileSurface), or after a `Printer`'s `beginPage()`.
4. After `window.makeCurrent()` on a shown window, for reading pixels back.

Outside of those there is no graphics context, and FLTK may crash. One exception: the text-measuring
functions (`width`, `measure`, `height`, `descent`, ...) work at any time on the GUI thread, for layout
code. The library sets a font first, because FLTK 1.4.5 crashes measuring before any font was set
([Findings 4.5](../FINDINGS.md)). Drawing on the screen from a
callback or a timer doesn't work either: change your state and call `redraw()`, and FLTK calls your
`draw` hook when it next draws.

## The `draw` hook

`widget.draw(f, superDraw = true, superFirst = true)` installs a hook that FLTK calls whenever the
widget is drawn. By default FLTK draws the widget first and your hook draws on top. With
`superDraw = false`, your hook replaces FLTK's drawing. A blank [`CustomWidget`](api:CustomWidget)
(FLTK's `Fl_Widget`) with a replacing hook is how you write a widget of your own. From
[HowtoDrawAnX.scala](../../examples/upstream/src/main/scala/fltkexamples/HowtoDrawAnX.scala):

```scala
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
```

**Coordinates are window-relative.** A widget's own area is `(w.x, w.y, w.w, w.h)`, so offset every
shape by `w.x` and `w.y`. A subwindow starts its own coordinate system.

A group's hook that replaces FLTK's drawing must draw the children itself:
[`drawChildren()`](api:GroupExt.drawChildren), or [`drawChild`](api:GroupExt.drawChild) for one.

Rules for hooks:

- Hooks can only be installed on widgets created from Scala, not on ones FLTK made
  ([Ownership](concepts-ownership.md#how-handles-learn-that-their-widget-is-gone)).
- A hook that throws doesn't crash FLTK. The exception goes to `App.onError`, and the drawing is cut
  short ([`regress/draw_hook_throws`](../EXAMPLES.md#regress-draw-hook-throws)). A clip or matrix
  pushed before the throw stays pushed, for every later draw, unless it was pushed by
  `Draw.clipped { }` or `Draw.withMatrix { }`, which pop in `finally`
  ([Findings 4.6](../FINDINGS.md)).
- Drawing state is global. Restore what you change: the line style
  (`Draw.setLineStyle(LineStyle.Solid)`), the clip region ([`Draw.clipped`](api:Draw.clipped), rather
  than a raw `pushClip` / `popClip` pair), the transformation matrix (`Draw.withMatrix`, rather than
  `pushMatrix` / `popMatrix`).
- Dash patterns come in (dash, gap) pairs. [`Draw.setLineStyle`](api:Draw.setLineStyle) rejects an odd
  count ([`regress/line_style_dashes`](../EXAMPLES.md#regress-line-style-dashes)).

For whole custom widgets with state, see [`WidgetWrapper`](api:WidgetWrapper) and the
[drawing tutorial](tutorial-drawing.md).

## What `Draw` has

| Group | Examples |
|---|---|
| Color | `setDrawColor`, `setDrawRgbColor`, `setDrawHexColor` |
| Shapes | `rect`, `rectf`, `roundedRect`, `line`, `polygon`, `arc`, `pie`, `drawCircle`, `drawBox` |
| Paths | `beginLine` / `beginPolygon` / `beginComplexPolygon`, `vertex`, `curve`, `arc2`, `circle`, `end...` |
| Transforms | `pushMatrix`, `popMatrix`, `translate`, `scale`, `rotate`, `multMatrix` |
| Text | `setFont`, `drawText`, `drawTextAngled`, `drawTextBox`, `measure`, `width`, `height`, `descent` |
| Clipping | `pushClip`, `popClip`, `clipped`, `notClipped`, `clipBox` |
| Pixels | `drawImage`, `drawImageMono`, `drawRgba`, `drawPixmap` |
| Read back | `readImage`, `captureImage`, `captureWindow`, `captureOffscreen` |
| Other | `setCursor`, `addSymbol`, `overlayRect`, `shortcutLabel` |

Each is one cfltk call (`Draw.rectf` is `Fl_rectf`, FLTK's `fl_rectf`). The [API reference](api:Draw)
lists them all with the function each one calls.

## Offscreen buffers

An [`Offscreen`](api:Offscreen) (FLTK's `Fl_Offscreen`) is a buffer the size of part of a window:
draw into it once, then copy it to the window in a `draw` hook. It needs a display, so create it after
a window is shown, and close it. From
[OffscreenReadback.scala](../../examples/upstream/src/main/scala/regress/OffscreenReadback.scala):

```scala
win.makeCurrent()
val offs = Offscreen(64, 32)
offs.drawing {
  Draw.rectfWithColor(0, 0, 64, 32, Color.White)
  Draw.rectfWithColor(10, 10, 20, 10, Color.Red)
}
// draw it on the window from a draw hook, as FLTK requires
box.draw { b => offs.copy(b.x, b.y, 64, 32) }
box.onDelete(() => offs.close())
```

Inside the offscreen, coordinates start at (0, 0). After the screen scale changes, call `rescale()`
(not between `begin` and `end`).

## Surfaces

A *surface device* ([`SurfaceDevice`](api:SurfaceDevice), fltk-rs's `SurfaceDevice`) is anything FLTK
can draw to. `surface.drawing { ... }` makes it current for the block, then restores the previous one.
cfltk's `Fl_Surface_Device_pop_current` always returns `NULL`, so the library keeps its own stack
([Findings 4.2](../FINDINGS.md#42-fl_surface_device_pop_current-always-returns-null-cfltk-bug)). A
surface closed while still current is popped first, so FLTK never draws to a deleted surface.

- [`ImageSurface(w, h)`](api:ImageSurface) draws into an image. `image()` returns an owned
  `RgbImage` of what was drawn, and `draw(widget, dx, dy)` renders a widget, with its children, without
  showing it. This is how the smoke tests take their screenshots.
- [`SvgFileSurface(w, h, path)`](api:SvgFileSurface) writes an SVG file. The library opens the path
  itself first and throws `IOException` if it can't be written; cfltk doesn't check
  ([Findings 4.3](../FINDINGS.md#43-fl_svg_file_surface_new-doesnt-check-fopen-cfltk-bug)).
- [`Printer`](api:Printer) prints: `beginJob()` shows the print dialog (a nested event loop), then
  `beginPage()`, draw, `endPage()`, `endJob()`.

An `ImageSurface` as a canvas that keeps what was painted, from
[Paint.scala](../../examples/upstream/src/main/scala/rs/Paint.scala):

```scala
val surf = ImageSurface(widget.w, widget.h)
surf.drawing(Draw.rectfWithColor(0, 0, w, h, Color.White))
widget.onDelete(() => surf.close())

widget.draw { f =>
  Using.resource(surf.image())(_.draw(f.x, f.y, f.w, f.h))
}
```

Each mouse event draws into `surf` with `surf.drawing { ... }` and then calls `widget.redraw()`.

## Reading pixels back

[`Draw.readImage(x, y, w, h, alpha)`](api:Draw.readImage) reads the current target: a window after
`makeCurrent()`, an offscreen inside `drawing`, or an image surface inside `drawing`. It returns RGB
bytes, or RGBA when `alpha` isn't 0. On macOS FLTK leaves alpha at 0 for RGBA reads, contrary to its documentation, so the library
writes the requested alpha into every pixel
([Findings 3.7](../FINDINGS.md#37-fl_read_image-leaves-alpha-at-0-on-macos-rgba-reads-fltk-bug-macos)).

[`Draw.captureWindow`](api:Draw.captureWindow) and
[`Draw.captureWindowPart`](api:Draw.captureWindowPart) return an `RgbImage` of a shown window. They
don't use cfltk's `Fl_capture_window_part`, which returns the wrong pointer and leaks
([Findings 3.6](../FINDINGS.md#36-fl_capture_window_part-returns-the-wrong-thing-and-leaks-cfltk-bug)).
[`Draw.captureOffscreen`](api:Draw.captureOffscreen) does the same for an offscreen.

## Rendering differs with the environment

What FLTK draws depends on the scheme (`FLTK_SCHEME`, [`App.setScheme`](api:App.setScheme)), the
screen scale (`FLTK_SCALING_FACTOR`, Cmd +/−/0), and on whether the window is active, because focus
boxes and text cursors are drawn only then. Pixel comparisons must control all of these, as the
screenshot tests do ([Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation)).
