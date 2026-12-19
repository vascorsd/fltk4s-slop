# Images and pixel buffers

Images are not widgets. Nothing owns them but you: an image you create must be closed. This chapter
covers the image types, ownership, the copy that happens when a widget gets an image, and the two
ways to show pixels you compute yourself.

## Image types

Every image class extends [`Image`](api:Image) and wraps one FLTK class:

| fltk-core | FLTK | Made with |
|---|---|---|
| [`PngImage`](api:PngImage), [`JpegImage`](api:JpegImage), [`BmpImage`](api:BmpImage), [`GifImage`](api:GifImage), [`SvgImage`](api:SvgImage), [`IcoImage`](api:IcoImage) | `Fl_PNG_Image`... | `X.load(path)`, `X.fromData(bytes)` (SVG: `fromData(text)`) |
| [`XpmImage`](api:XpmImage), [`PnmImage`](api:PnmImage), [`XbmImage`](api:XbmImage) | `Fl_XPM_Image`, `Fl_PNM_Image`, `Fl_XBM_Image` | `X.load(path)` |
| [`Pixmap`](api:Pixmap) | `Fl_Pixmap` | `Pixmap(xpmLines)` |
| [`RgbImage`](api:RgbImage) | `Fl_RGB_Image` | `RgbImage(bytes, w, h, depth)` (copies), `RgbImage.fromBuffer(buf, ...)` (borrows) |
| [`SharedImage`](api:SharedImage) | `Fl_Shared_Image` | `SharedImage.load(path)` (any registered format, through FLTK's cache) |
| [`TiledImage`](api:TiledImage) | `Fl_Tiled_Image` | `TiledImage(img, w, h)` |
| [`AnimGifImage`](api:AnimGifImage) | `Fl_Anim_GIF_Image` | `AnimGifImage.load(path, canvas)` |

Loading checks the result: a missing file or data FLTK can't decode throws `ImageLoadException`, and
the half-made C++ image is freed. FLTK's `fail()` reports an error for every image of depth 0, so
bitmaps and tiled images are checked by their size instead
([Findings 3.3](../FINDINGS.md#33-tiled-and-xbm-images-report-fail-fltk-behaviour-affects-fltk-rs),
[`regress/image_loaders`](../EXAMPLES.md#regress-image-loaders)).

## Owned and borrowed

An image you create is **owned**: `close()` frees the C++ image, and using it afterwards throws
`ImageClosedException`. Images are `AutoCloseable`, so `scala.util.Using` works.

An image you get back from FLTK, such as [`widget.image`](api:Widget.image) or a window's shape, is
**borrowed**: the widget owns it, it is valid until the widget changes it or goes away, and `close()`
does nothing. [`Image.owned`](api:Image.owned) tells them apart.

## Giving an image to a widget copies it

`widget.image = Some(img)`, [`deimage_=`](api:Widget.deimage_=) and a browser's icon setter give
FLTK a **copy** of the image (cfltk calls `image->copy()`). So:

- Close your image when you no longer need it. The widget keeps its copy.
- Changing your image afterwards doesn't change what the widget shows.
- Replacing a widget's image frees the old copy. An image replaced every frame keeps memory flat
  ([`regress/image_replace_loop`](../EXAMPLES.md#regress-image-replace-loop)).

From [ImageExample.scala](../../examples/upstream/src/main/scala/rs/ImageExample.scala):

```scala
val image = SharedImage.load(harness.Assets("calc.jpg"))
frame.image = Some(image) // a copy: the frame owns it
image.close()
frame.image.get.scale(200, 200, proportional = true, canExpand = true)
```

One exception to "a copy": a `SharedImage`'s copy is the same pooled image with its reference count
raised ([Findings 3.1](../FINDINGS.md#31-set_image--set_deimage--browser-set_icon-copy-the-image-cfltk-design)).
Here `image.close()` drops your reference and the frame keeps its own, and `scale` changes the pooled
image, which every widget showing the same file would see. Load a plain image (`JpegImage`,
`PngImage`, ...) when you want a private one.

The last line scales the widget's image, not your handle, and the order matters. FLTK's `copy()` of a
scaled image resamples the pixels down to the displayed size, so scaling first and then setting would
lose the HiDPI detail. Set first, then scale the copy, or use
[`Widget.setImageScaled`](api:Widget.setImageScaled), which does both
([Findings 3.2](../FINDINGS.md#32-copy-of-a-scaled-image-resamples-to-the-drawing-size-fltk-behaviour)).

Window icons and cursors are a special case: cfltk casts any image to an RGB image, so `setIcon` and
`setCursorImage` convert other types with `toRgb` first
([Findings 3.12](../FINDINGS.md#312-window-set_icon-casts-any-fl_image-to-fl_rgb_image-cfltk-bug)).

## Size: displayed and data

An image has two sizes. [`dataW`](api:Image.dataW) / [`dataH`](api:Image.dataH) are the size of its
pixel data, and [`w`](api:Image.w) / [`h`](api:Image.h) the size it is drawn at.
[`scale(w, h, proportional, canExpand)`](api:Image.scale) changes only the drawn size, so FLTK
resamples when it draws, and on HiDPI screens it can use the full resolution. The test in
`ImageExample` checks exactly that: the frame's copy is drawn at about 152x200, while its data stays
501x657.

## Your own pixels

Raw pixels are rows of `w` pixels, `depth` bytes each ([`ColorDepth`](api:ColorDepth): `L8` gray,
`La8` gray and alpha, `Rgb8`, `Rgba8`), optionally `lineData` bytes apart. There are two ways to make
an image from them.

**Copied.** [`RgbImage(data, w, h, depth)`](api:RgbImageStatics.apply) copies a Scala array into the
image. The array can change or go away afterwards. It checks that the array is big enough, and flips
bottom-up data (a negative `lineData`) itself, because cfltk copies it in the wrong order
([Findings 3.8](../FINDINGS.md#38-fl_rgb_image_new-with-a-negative-ld-cfltk-bug)).

**Borrowed.** [`RgbImage.fromBuffer(buf, w, h, depth)`](api:RgbImageStatics.fromBuffer) draws straight
from a [`PixelBuffer`](api:PixelBuffer), without copying. A `PixelBuffer` is `malloc`'d C memory: the
garbage collector can free a Scala array while C still uses it, but not this. Write pixels with `write`, `update` or
`fill`, then `uncache()` the image and redraw. Closing the buffer closes every image attached to it,
so an image can never outlive its pixels
([Findings 3.14](../FINDINGS.md#314-pixel-buffers-fl_rgb_image_new-copies-fl_rgb_image_from_data-borrows-cfltk-design),
[`regress/rgb_data_lifetime`](../EXAMPLES.md#regress-rgb-data-lifetime)).

For a framebuffer, [`Draw.drawRgba(widget, buf)`](api:Draw.drawRgba) installs a `draw` hook that
shows the live buffer, scaled to the widget. From
[Fb.scala](../../examples/upstream/src/main/scala/rs/Fb.scala):

```scala
val framebuf = PixelBuffer(Width * Height * 4)
val world = World()
Draw.drawRgba(frame, framebuf) // shows the live buffer
frame.onDelete(() => framebuf.close())

App.repeat(0.016) { _ =>
  world.update()
  world.draw(framebuf)
  frames += 1
  win.redraw()
}
```

`Draw.drawRgba(widget, array)` with a Scala array copies it once instead, so later changes don't show.

## Reading pixels out

- [`Image.toRgbData`](api:Image.toRgbData) copies an image's pixels into a Scala array, and
  [`Image.toRgb`](api:Image.toRgb) makes an owned `RgbImage` of any image (pixmaps and GIFs included).
- [`Draw.readImage`](api:Draw.readImage) and [`Draw.captureImage`](api:Draw.captureImage) read back
  what was drawn, from a window, an offscreen or an image surface. See
  [Drawing and surfaces](concepts-drawing.md).

## Changing images in place

[`inactive()`](api:Image.inactive), [`desaturate()`](api:Image.desaturate) and
[`colorAverage`](api:Image.colorAverage) change an image's pixels in place.
[`RgbImageMethods`](api:RgbImageMethods) adds pure-Scala conversions that return new images:
`convert(depth)`, `convertTransparent()`, `blur(radius)` and `toSrgbImage`. After changing the pixels
of an image FLTK has already drawn, call [`uncache()`](api:Image.uncache) so FLTK drops its cached
screen copy.

## Animated GIFs

[`AnimGifImage.load(path, canvas)`](api:AnimGifImageStatics.load) plays the animation in a canvas
widget. The image and the widget point at each other: closing the image takes it off the canvas, and
deleting the canvas stops the image
([`regress/anim_gif_canvas`](../EXAMPLES.md#regress-anim-gif-canvas)).
[`AnimGifImageMethods`](api:AnimGifImageMethods) has `start`, `stop`, `nextFrame`, `speed` and the
frame delays.

## In the fp layer

Make images with `gui.owned(...)`, so they are closed on the GUI thread when the resource is
released. Acquire them before the widgets that use them, so the widgets go first. See
[Rules of the fp layer](concepts-fp-rules.md).
