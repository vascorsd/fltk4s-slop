# Images

FLTK images are not widgets. They are drawn as a widget's label image, drawn directly with
`image.draw(x, y, w, h)`, or used as window icons and shapes. In `fltk-core`, every image class
extends [`Image`](api:Image), which corresponds to fltk-rs's `ImageExt` and FLTK's `Fl_Image`.

| Class | FLTK | Made with |
|---|---|---|
| [`PngImage`](api:PngImage), [`JpegImage`](api:JpegImage), [`BmpImage`](api:BmpImage), [`GifImage`](api:GifImage), [`IcoImage`](api:IcoImage), [`PnmImage`](api:PnmImage), [`XbmImage`](api:XbmImage), [`XpmImage`](api:XpmImage) | `Fl_PNG_Image`, ... | `X.load(path)`, and for most `X.fromData(bytes)` |
| [`SvgImage`](api:SvgImage) | `Fl_SVG_Image` | `SvgImage.load(path)`, `SvgImage.fromData(svgText)` |
| [`SharedImage`](api:SharedImage) | `Fl_Shared_Image` | `SharedImage.load(path)`: any registered format, through FLTK's cache |
| [`RgbImage`](api:RgbImage) | `Fl_RGB_Image` | `RgbImage(bytes, w, h, depth)`, `RgbImage.fromBuffer(...)` |
| [`AnimGifImage`](api:AnimGifImage) | `Fl_Anim_GIF_Image` | animated GIFs, played on a widget |
| [`Pixmap`](api:Pixmap), [`TiledImage`](api:TiledImage) | `Fl_Pixmap`, `Fl_Tiled_Image` | XPM data in code; a tiled background |

All image formats are registered at start-up (`App.init` calls `Fl_register_images`).

## The one rule: close what you create

**Nothing owns an image you create.** Images are `AutoCloseable`: call `close()`, or use
`scala.util.Using`. Giving an image to a widget hands FLTK a **copy**
([Findings §3.1](../FINDINGS.md#31-set_image--set_deimage--browser-set_icon-copy-the-image-cfltk-design)),
so you can close yours right after. fltk-rs's `image` example
([rs/ImageExample.scala](../../examples/upstream/src/main/scala/rs/ImageExample.scala)):

```scala
App.setScheme(Scheme.Gleam)
val wind = Window().withSize(400, 300)
val frame = Frame().sizeOfParent()

val image = SharedImage.load(harness.Assets("calc.jpg"))
frame.image = Some(image) // a copy: the frame owns it
image.close()
frame.image.get.scale(200, 200, proportional = true, canExpand = true)

// To remove an image:
// frame.image = None
```

![rs/image_example](../screenshots/rs_image_example.png)

- [`image = Some(img)`](api:Widget.image_=) sets the label image, and `None` removes it.
  [`deimage`](api:Widget.deimage_=) is the image shown while the widget is inactive.
- [`image`](api:Widget.image) returns the widget's own copy. It is *borrowed*: the widget owns it, it
  stays valid until the widget changes or goes away, and `close()` on it does nothing.
- [`scale(w, h, proportional, canExpand)`](api:Image.scale) sets the size the image is *drawn* at.
  The pixel data is unchanged: [`dataW`](api:Image.dataW) and [`dataH`](api:Image.dataH) are the
  original size, and [`w`](api:Image.w) and [`h`](api:Image.h) the drawn size.
- Using a closed image throws `ImageClosedException`. A load that fails throws `ImageLoadException`
  instead of returning an empty image.

### Scale after setting, not before

The example above scales the widget's copy, *after* setting the image. If you scale first, cfltk's copy
resamples the pixels down to the drawing size, and you lose detail on HiDPI screens
([Findings §3.2](../FINDINGS.md#32-copy-of-a-scaled-image-resamples-to-the-drawing-size-fltk-behaviour)).
[`setImageScaled(img)`](api:Widget.setImageScaled) does it in the right order and fits the image to the
widget.

## SVG, and images from memory

fltk-rs's `hello_svg` loads an SVG file as a label image and parses another one from a string as the
window icon ([rs/HelloSvg.scala](../../examples/upstream/src/main/scala/rs/HelloSvg.scala)):

```scala
Using.resource(SvgImage.load(harness.Assets("RustLogo.svg"))) { image1 =>
  image1.scale(200, 200, proportional = true, canExpand = true)
  frame.image = Some(image1) // the frame keeps a copy
}
wind.makeResizable(true)
wind.end()
wind.show()
// FLTK copies window icons
Using.resource(SvgImage.fromData(Image2))(icon => wind.setIcon(icon)) // converted to RGB, FLTK keeps a copy
```

Here the SVG is scaled before it is set, which is fine: an SVG is rasterized at whatever size it's
drawn. The `fromData` loaders decode during the call and don't keep the bytes. `JpegImage.fromData`
goes through a temporary file, because cfltk's `Fl_JPEG_Image_from` takes no length and would read
past the end of a truncated buffer
([Findings §3.5](../FINDINGS.md#35-fl_jpeg_image_from-takes-no-length-cfltk-api-bug)).

## Pixels: RgbImage

[`RgbImage(bytes, w, h, depth)`](api:RgbImage) makes an image from raw pixels, and **copies** them.
[`ColorDepth`](api:ColorDepth) says the layout: `L8` (gray), `La8`, `Rgb8` or `Rgba8`. fltk-rs's `rgb`
computes a pattern on each draw and passes it through some conversions
([rs/Rgb.scala](../../examples/upstream/src/main/scala/rs/Rgb.scala)):

```scala
frame.draw { f =>
  draws += 1
  // every intermediate image is closed (Rust drops them)
  Using.Manager { use =>
    val img = use(RgbImage(pattern(f.w, f.h), f.w, f.h, ColorDepth.Rgba8))
    val s   = use(img.toSrgbImage)
    val bl  = use(s.blur(50))
    val out = use(bl.convert(ColorDepth.Rgb8))
    out.draw(f.x, f.y, f.w, f.h)
  }.get
}
```

![rs/rgb](../screenshots/rs_rgb.png)

The other direction: [`toRgbData`](api:Image.toRgbData) returns any image's pixels as RGB bytes, and
[`toRgb`](api:Image.toRgb) converts any image to an `RgbImage`.

To avoid a copy per frame, for example when animating, put the pixels in C memory. A
[`PixelBuffer`](api:PixelBuffer) is a malloc'd block, and
[`RgbImage.fromBuffer(buf, w, h, depth)`](api:RgbImage.fromBuffer) draws straight from it. Write the
pixels, call [`uncache()`](api:Image.uncache) on the image, and redraw. The image can't outlive the
buffer, so closing the buffer closes its images
([Findings §3.14](../FINDINGS.md#314-pixel-buffers-fl_rgb_image_new-copies-fl_rgb_image_from_data-borrows-cfltk-design)).

## Images on screen and in files

- Window icon: [`setIcon(img)`](api:WindowExt.setIcon). FLTK keeps a copy, converted to RGB.
- Window shape (non-rectangular windows): [`shape`](api:WindowExt.shape_=). See
  [fltkexamples/Shapedwindow.scala](../../examples/upstream/src/main/scala/fltkexamples/Shapedwindow.scala).
- Reading the screen: `Draw.captureWindowPart(win, x, y, w, h)` returns `Option[RgbImage]`.
- Rendering a widget to an image: [`ImageSurface`](api:ImageSurface), described in
  [Drawing and custom widgets](tutorial-drawing.md#drawing-into-an-image-surfaces).
- Animated GIFs: [`AnimGifImage`](api:AnimGifImage). See FLTK's `animgifimage-simple`
  ([fltkexamples/AnimgifimageSimple.scala](../../examples/upstream/src/main/scala/fltkexamples/AnimgifimageSimple.scala)).
  The animation draws on a canvas widget that must outlive it
  ([Findings §3.13](../FINDINGS.md#313-animated-gif-canvas-lifetime-binding-pitfall)).

[Images and pixel buffers](concepts-images.md) covers the memory rules, and the cfltk image bugs the
library works around.

## In the fp layer

`fltk-effect` has a helper for core objects that must be freed on the GUI thread:
[`gui.owned(create)`](../../modules/fltk-effect/src/main/scala/fltk/effect/Owned.scala). It is a `Resource`
that creates the object with `gui.exec` and closes it the same way on release:

```scala
def owned[A <: AutoCloseable](create: => A): Resource[IO, A] =
  Resource.make(gui.exec(create))(a => gui.exec(a.close()))
```

Acquire the image before the widgets that use it, so they are released first. The fp version of
`hello_svg` ([examples/fp/src/main/scala/rs/HelloSvg.scala](../../examples/fp/src/main/scala/rs/HelloSvg.scala))
loads its images this way.
