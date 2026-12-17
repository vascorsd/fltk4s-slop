package fltk

import scala.scalanative.libc.{stdlib, string}
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.ops.Raw
import fltk.sys.{image as si, *}

// Constructors of the image types (Rust's `fltk::image`). `<X>Statics` traits
// are mixed into the generated companions (images.scala), `<X>Methods` into the
// generated classes (see tools/bindgen). (Not named Images.scala: on
// case-insensitive file systems that is the generated images.scala.)
//
// Rules shared by all of them:
//  - loaders return an owned image and throw ImageLoadException on failure;
//  - "from data" loaders decode during the call: the bytes aren't kept;
//  - images are AutoCloseable: close them (giving one to a widget copies it).

private[fltk] object ImageIO:
  def requireFile(path: String): Unit =
    if !java.io.File(path).isFile then throw ImageLoadException(s"cannot load $path: no such file")

  /** Loads with `f(cPath)`; FLTK reads the file during the call. */
  def load[I <: Image](c: ImageCompanion[I], path: String)(f: CString => Ptr[?]): I =
    App.checkThread()
    requireFile(path)
    val r = Zone(f(toCString(path)))
    c.loaded(r.asInstanceOf[Raw], path)

  /** Decodes `bytes` with `f(ptr, length)`; the pointer is only used during the call. */
  def decode[I <: Image](c: ImageCompanion[I], bytes: Array[Byte], what: String)(f: (Ptr[CUnsignedChar], Int) => Ptr[?]): I =
    App.checkThread()
    if bytes == null || bytes.isEmpty then throw ImageLoadException(s"cannot load $what: no data")
    val r = f(bytes.at(0).asInstanceOf[Ptr[CUnsignedChar]], bytes.length)
    c.loaded(r.asInstanceOf[Raw], what)

  /** XPM data (Rust's `Pixmap::validate_xpm`): FLTK trusts the header and
    * never learns the number of lines, so everything it will read is checked
    * here. Returns the number of lines FLTK reads.
    */
  def validateXpm(data: Seq[String]): Int =
    def bad(why: String) = throw ImageLoadException(s"bad XPM data: $why")
    val header = data.headOption.getOrElse(bad("empty")).trim.split("\\s+")
    if header.length < 4 then bad("the header needs width height ncolors chars_per_pixel")
    val nums = header.take(4).map(s => s.toIntOption.getOrElse(bad(s"'$s' is not a number")))
    val (w, h, ncolors, cpp) = (nums(0), nums(1), nums(2), nums(3))
    if w <= 0 || h <= 0 || ncolors <= 0 || cpp < 1 || cpp > 2 then bad(s"header ${header.mkString(" ")}")
    if ncolors.toLong > (1L << (8 * cpp)) then bad("more colors than chars_per_pixel allows")
    val rows = 1L + ncolors + h
    if data.length < rows then bad(s"${data.length} lines, the header needs $rows")
    val lines = data.take(rows.toInt)
    if lines.exists(_.contains('\u0000')) then bad("NUL in data")
    if lines.slice(1, 1 + ncolors).exists(_.getBytes("UTF-8").length < cpp) then bad("short color line")
    if lines.drop(1 + ncolors).exists(_.getBytes("UTF-8").length < w.toLong * cpp) then bad("short pixel row")
    rows.toInt

  /** XPM lines as a C array in the zone. Each line gets two NULs: FLTK's
    * color parser can read one byte past the terminator.
    */
  def xpmLines(data: Seq[String], rows: Int)(using Zone): Ptr[CString] =
    val arr = alloc[CString](rows + 1)
    for i <- 0 until rows do
      val b = data(i).getBytes("UTF-8")
      val c = alloc[CChar](b.length + 2)
      if b.nonEmpty then { val _ = string.memcpy(c, b.at(0), b.length.toCSize) }
      c(b.length) = 0.toByte
      c(b.length + 1) = 0.toByte
      arr(i) = c
    arr(rows) = null
    arr

// ------------------------------------------------------------------ loaders --

trait PngImageStatics:
  def load(path: String): PngImage = ImageIO.load(PngImage, path)(si.Fl_PNG_Image_new)
  /** Decodes PNG file contents. */
  def fromData(bytes: Array[Byte]): PngImage = ImageIO.decode(PngImage, bytes, "PNG data")(si.Fl_PNG_Image_from)

trait JpegImageStatics:
  def load(path: String): JpegImage = ImageIO.load(JpegImage, path)(si.Fl_JPEG_Image_new)
  /** Decodes JPEG file contents.
    *
    * cfltk's `Fl_JPEG_Image_from` takes no length, so FLTK's decoder reads
    * 4 KB chunks past the end of the buffer on truncated or malformed data.
    * The bytes go through a temporary file instead, which FLTK reads with
    * bounds.
    */
  def fromData(bytes: Array[Byte]): JpegImage =
    App.checkThread()
    if bytes == null || bytes.isEmpty then throw ImageLoadException("cannot load JPEG data: no data")
    val f = java.io.File.createTempFile("fltk-jpeg", ".jpg")
    try
      java.nio.file.Files.write(f.toPath, bytes)
      try load(f.getPath)
      catch case _: ImageLoadException => throw ImageLoadException("cannot load JPEG data")
    finally { val _ = f.delete() }

trait SvgImageStatics:
  def load(path: String): SvgImage = ImageIO.load(SvgImage, path)(si.Fl_SVG_Image_new)
  /** Parses an SVG document (FLTK copies the text). */
  def fromData(svg: String): SvgImage =
    App.checkThread()
    val r = Zone(si.Fl_SVG_Image_from(toCString(svg)))
    SvgImage.loaded(r.asInstanceOf[Raw], "SVG data")

trait SvgImageMethods:
  self: SvgImage =>
  /** Rasterizes it now (otherwise done when first drawn). */
  def normalize(): Unit = si.Fl_SVG_Image_normalize(raw.asInstanceOf[Ptr[Fl_SVG_Image]])

trait BmpImageStatics:
  def load(path: String): BmpImage = ImageIO.load(BmpImage, path)(si.Fl_BMP_Image_new)
  def fromData(bytes: Array[Byte]): BmpImage =
    ImageIO.decode(BmpImage, bytes, "BMP data")((p, n) => si.Fl_BMP_Image_from(p, n.toCSSize))

trait GifImageStatics:
  /** The first frame of a GIF (see [[AnimGifImage]] for animations). */
  def load(path: String): GifImage = ImageIO.load(GifImage, path)(si.Fl_GIF_Image_new)
  def fromData(bytes: Array[Byte]): GifImage =
    ImageIO.decode(GifImage, bytes, "GIF data")((p, n) => si.Fl_GIF_Image_from(p, n.toCSize))

trait XpmImageStatics:
  def load(path: String): XpmImage = ImageIO.load(XpmImage, path)(si.Fl_XPM_Image_new)

trait PnmImageStatics:
  /** A PBM, PGM or PPM file. */
  def load(path: String): PnmImage = ImageIO.load(PnmImage, path)(si.Fl_PNM_Image_new)

trait XbmImageStatics:
  /** An X bitmap: 1 bit per pixel, drawn in the label color.
    *
    * FLTK's `fail()` can't be used for bitmaps: their depth is 0, so it
    * reports ERR_NO_IMAGE even for a good file (Rust's `XbmImage::load`
    * always fails because of that). A loaded bitmap has a non-zero size.
    */
  def load(path: String): XbmImage =
    App.checkThread()
    ImageIO.requireFile(path)
    val r = Zone(si.Fl_XBM_Image_new(toCString(path))).asInstanceOf[Raw]
    if r == null then throw ImageLoadException(s"cannot load $path")
    val img = XbmImage.unsafeFromRaw(r)
    if img.w <= 0 || img.h <= 0 then { img.close(); throw ImageLoadException(s"cannot load $path") }
    img

trait IcoImageStatics:
  /** A Windows icon file; `id` picks the entry (-1: the best one). */
  def load(path: String, id: Int = -1): IcoImage = ImageIO.load(IcoImage, path)(p => si.Fl_ICO_Image_new(p, id))
  def fromData(bytes: Array[Byte], id: Int = -1): IcoImage =
    ImageIO.decode(IcoImage, bytes, "ICO data")((p, n) => si.Fl_ICO_Image_from_data(p, n.toCSize, id))

// ------------------------------------------------------------------- pixmap --

trait PixmapStatics:
  /** An image from XPM lines (like a C `static const char *xpm[]`), e.g.
    * {{{ Pixmap(Seq("2 1 2 1", "a c #ff0000", "b c None", "ab")) }}}
    * The lines are checked against their header, and copied.
    */
  def apply(data: Seq[String]): Pixmap =
    App.checkThread()
    val rows = ImageIO.validateXpm(data)
    val r    = Zone(si.Fl_Pixmap_new(ImageIO.xpmLines(data, rows)))
    Pixmap.loaded(r.asInstanceOf[Raw], "XPM data")

// -------------------------------------------------------------- tiled image --

trait TiledImageStatics:
  /** `img` repeated to fill w x h (0 x 0: whatever area it's drawn in).
    *
    * Leaks one copy of `img` (cfltk quirk): `Fl_Tiled_Image_new` hands FLTK
    * `img->copy()`, but `Fl_Tiled_Image` doesn't own the tile it's given.
    * `img` itself can be closed afterwards.
    */
  def apply(img: Image, w: Int = 0, h: Int = 0): TiledImage =
    App.checkThread()
    val r = si.Fl_Tiled_Image_new(img.imagePtr, w, h).asInstanceOf[Raw]
    // Not `loaded`: a tiled image has depth 0, so FLTK's fail() always
    // reports ERR_NO_IMAGE (as for bitmaps).
    if r == null then throw ImageLoadException(s"cannot tile $img")
    TiledImage.unsafeFromRaw(r)

// -------------------------------------------------------------- RGB images --

trait RgbImageStatics:
  /** An image from raw pixels, copied (Rust's `RgbImage::new`): `data` holds
    * `h` rows of `w` pixels of `depth` bytes, `lineData` bytes apart (0: no
    * padding; negative: the rows are stored bottom-up).
    */
  def apply(data: Array[Byte], w: Int, h: Int, depth: ColorDepth, lineData: Int = 0): RgbImage =
    App.checkThread()
    require(w > 0 && h > 0, s"bad size ${w}x$h")
    val row    = w * depth.code
    val stride = if lineData == 0 then row else math.abs(lineData)
    require(stride >= row, s"lineData $lineData is shorter than a row ($row bytes)")
    // cfltk copies stride * h bytes, so that's what `data` must hold
    val needed = stride.toLong * h
    require(data.length >= needed, s"need $needed bytes for ${w}x$h at depth ${depth.code}, got ${data.length}")
    // A negative ld makes FLTK read rows upwards from the pointer, but cfltk
    // copies from the pointer onwards: flip the rows here instead.
    val src =
      if lineData >= 0 then data
      else
        val out = new Array[Byte](stride * h)
        for r <- 0 until h do System.arraycopy(data, r * stride, out, (h - 1 - r) * stride, stride)
        out
    val ld = if lineData == 0 then 0 else stride
    val r  = si.Fl_RGB_Image_new(src.at(0).asInstanceOf[Ptr[CUnsignedChar]], w, h, depth.code, ld)
    RgbImage.loaded(r.asInstanceOf[Raw], s"${w}x$h RGB data")

  /** An image drawing straight from `buf`, without copying (Rust's
    * `from_data`): changes to the buffer show after `img.uncache()` and a
    * redraw. The image can't outlive the buffer: closing the buffer closes
    * it. (A widget's `image = ...` copies the pixels: that copy is safe.)
    */
  def fromBuffer(buf: PixelBuffer, w: Int, h: Int, depth: ColorDepth, lineData: Int = 0): RgbImage =
    App.checkThread()
    require(w > 0 && h > 0, s"bad size ${w}x$h")
    val row    = w * depth.code
    val stride = if lineData == 0 then row else lineData
    require(stride >= row, s"lineData $lineData is shorter than a row ($row bytes)")
    val needed = stride.toLong * (h - 1) + row
    require(buf.length >= needed, s"need $needed bytes, the buffer has ${buf.length}")
    val r   = si.Fl_RGB_Image_from_data(buf.ptr.asInstanceOf[Ptr[CUnsignedChar]], w, h, depth.code, lineData)
    val img = RgbImage.loaded(r.asInstanceOf[Raw], s"${w}x$h RGB buffer")
    buf.attach(img)
    img

  /** A pixmap (XPM, GIF) converted to RGBA. */
  def fromPixmap(px: Image): RgbImage = px.toRgb

  /** How RGB images are resized when drawn at another size. */
  def scalingAlgorithm: RgbScaling = { App.checkThread(); RgbScaling(si.Fl_RGB_Image_scaling_algorithm()) }
  def scalingAlgorithm_=(a: RgbScaling): Unit = setScalingAlgorithm(a)
  def setScalingAlgorithm(a: RgbScaling): Unit = { App.checkThread(); si.Fl_RGB_Image_set_scaling_algorithm(a.code) }

/** Pure-Scala pixel conversions, like the Rust crate's (`convert`, `blur`, ...). */
trait RgbImageMethods:
  self: RgbImage =>

  def colorDepth: ColorDepth = ColorDepth.fromCode(depth)

  /** A new image with another depth: gray is 0.299 R + 0.587 G + 0.114 B,
    * added alpha is opaque.
    */
  def convert(to: ColorDepth): RgbImage =
    val from = colorDepth
    if from == to then copy().asInstanceOf[RgbImage]
    else
      val (w, h) = (dataW, dataH)
      val src    = toRgbData
      val n      = w * h
      val out    = new Array[Byte](n * to.code)
      def u(b: Byte) = b & 0xff
      for i <- 0 until n do
        val s = i * from.code
        val (r, g, b, a) = from match
          case ColorDepth.L8    => (u(src(s)), u(src(s)), u(src(s)), 255)
          case ColorDepth.La8   => (u(src(s)), u(src(s)), u(src(s)), u(src(s + 1)))
          case ColorDepth.Rgb8  => (u(src(s)), u(src(s + 1)), u(src(s + 2)), 255)
          case ColorDepth.Rgba8 => (u(src(s)), u(src(s + 1)), u(src(s + 2)), u(src(s + 3)))
        val gray = if from.code <= 2 then r else (r * 0.299f + g * 0.587f + b * 0.114f).toInt
        val d    = i * to.code
        to match
          case ColorDepth.L8    => out(d) = gray.toByte
          case ColorDepth.La8   => out(d) = gray.toByte; out(d + 1) = a.toByte
          case ColorDepth.Rgb8  => out(d) = r.toByte; out(d + 1) = g.toByte; out(d + 2) = b.toByte
          case ColorDepth.Rgba8 => out(d) = r.toByte; out(d + 1) = g.toByte; out(d + 2) = b.toByte; out(d + 3) = a.toByte
      val img = RgbImage(out, w, h, to)
      img.scale(width, height, proportional = false, canExpand = true)
      img

  /** Black pixels made transparent (gray or RGB images; others are copied). */
  def convertTransparent(): RgbImage =
    colorDepth match
      case ColorDepth.La8 | ColorDepth.Rgba8 => copy().asInstanceOf[RgbImage]
      case d =>
        val src = toRgbData
        val n   = dataW * dataH
        val k   = d.code
        val out = new Array[Byte](n * (k + 1))
        for i <- 0 until n do
          var black = true
          for c <- 0 until k do
            out(i * (k + 1) + c) = src(i * k + c)
            if src(i * k + c) != 0 then black = false
          out(i * (k + 1) + k) = (if black then 0 else 255).toByte
        RgbImage(out, dataW, dataH, if k == 1 then ColorDepth.La8 else ColorDepth.Rgba8)

  /** Rust's `blur` (from the cairo cookbook): a 17-tap blur of the pixels
    * within `radius` of the edges. RGBA images only.
    */
  def blur(radius: Int): RgbImage =
    require(colorDepth == ColorDepth.Rgba8, "blur needs an RGBA image")
    val (w, h) = (dataW, dataH)
    val src    = toRgbData
    val tmp    = new Array[Byte](src.length)
    val kernel = Array.tabulate(17)(i => { val f = (i - 8).toFloat; (math.exp(-f * f / 30.0) * 80).toInt })
    val a      = kernel.sum
    def px(arr: Array[Byte], x: Int, y: Int, c: Int) = arr((y * w + x) * 4 + c) & 0xff
    for y <- 0 until h; x <- 0 until w do
      if radius < x && x < w - radius then System.arraycopy(src, (y * w + x) * 4, tmp, (y * w + x) * 4, 4)
      else
        for c <- 0 until 4 do
          var acc = 0
          for k <- 0 until 17 do
            val xx = x - 8 + k
            if xx >= 0 && xx < w then acc += px(src, xx, y, c) * kernel(k)
          tmp((y * w + x) * 4 + c) = (acc / a).toByte
    for y <- 0 until h; x <- 0 until w do
      if radius < y && y < h - radius then System.arraycopy(tmp, (y * w + x) * 4, src, (y * w + x) * 4, 4)
      else
        for c <- 0 until 4 do
          var acc = 0
          for k <- 0 until 17 do
            val yy = y - 8 + k
            if yy >= 0 && yy < h then acc += px(tmp, x, yy, c) * kernel(k)
          src((y * w + x) * 4 + c) = (acc / a).toByte
    RgbImage(src, w, h, ColorDepth.Rgba8)

  /** Gamma-encodes linear RGB values to sRGB (RGB or RGBA images). */
  def toSrgbImage: RgbImage =
    val d = colorDepth
    require(d.code >= 3, "toSrgbImage needs an RGB or RGBA image")
    def gamma(v: Float): Float = if v <= 0.0031308f then v * 12.92f else (1.055 * math.pow(v, 1 / 2.4) - 0.055).toFloat
    val lut  = Array.tabulate(256)(i => (gamma(i / 255f) * 255).toInt.toByte)
    val data = toRgbData
    for i <- data.indices if i % d.code < 3 do data(i) = lut(data(i) & 0xff)
    RgbImage(data, dataW, dataH, d)

// ------------------------------------------------------------- shared image --

trait SharedImageStatics:
  /** Loads any registered format through FLTK's shared image cache: loading
    * the same file again returns the same pixels (another reference). Each
    * handle releases its reference once, when closed.
    */
  def load(path: String): SharedImage =
    App.checkThread()
    ImageIO.requireFile(path)
    val r = Zone(si.Fl_Shared_Image_get(toCString(path), 0, 0))
    SharedImage.loaded(r.asInstanceOf[Raw], path)

  /** A shared image holding a copy of `img` (RGB-type images; others are
    * converted first).
    */
  def fromImage(img: Image): SharedImage =
    App.checkThread()
    if fltk.ops.Fl_RGB_Image.from_dyn_ptr(img.imagePtr) != null then
      // own_it = 1: with 0, the copy cfltk makes would leak
      val r = si.Fl_Shared_Image_from_rgb(img.imagePtr.asInstanceOf[Ptr[Fl_RGB_Image]], 1)
      SharedImage.loaded(r.asInstanceOf[Raw], s"shared copy of $img")
    else Image.withPixmapRgb(img)(fromImage)

// ------------------------------------------------------------ animated GIF --

/** Options for [[AnimGifImage]] (FLTK's `Fl_Anim_GIF_Image` flags). */
opaque type AnimGifFlags = Int
object AnimGifFlags:
  val None: AnimGifFlags             = 0
  /** Don't start playing after loading. */
  val DontStart: AnimGifFlags        = 1
  /** Don't resize the canvas widget to the animation. */
  val DontResizeCanvas: AnimGifFlags = 2
  /** Don't make the animation the canvas' image. */
  val DontSetAsImage: AnimGifFlags   = 4
  /** Store frames at their own size (less memory, more CPU). */
  val OptimizeMemory: AnimGifFlags   = 8
  val Log: AnimGifFlags              = 64
  val Debug: AnimGifFlags            = 128
  extension (f: AnimGifFlags)
    inline def |(o: AnimGifFlags): AnimGifFlags = f | o
    inline def code: Int = f

trait AnimGifImageStatics:
  /** Loads an animated GIF. With a `canvas` widget the animation becomes its
    * image and plays in it (FLTK redraws the widget on a timer), unless the
    * flags say otherwise.
    *
    * FLTK keeps raw pointers both ways (the canvas shows the image, the image
    * redraws the canvas); this wrapper keeps them valid: closing the image
    * stops it and takes it off the canvas, deleting the canvas stops it.
    */
  def load(path: String, canvas: Option[Widget] = scala.None, flags: AnimGifFlags = AnimGifFlags.None): AnimGifImage =
    App.checkThread()
    ImageIO.requireFile(path)
    val cv = canvas.fold(null)(_.raw.asInstanceOf[Ptr[Byte]])
    val r  = Zone(si.Fl_Anim_GIF_Image_new(toCString(path), cv, flags.code.toUShort))
    AnimGifImage.attach(r.asInstanceOf[Raw], canvas, path)

  def fromData(bytes: Array[Byte], canvas: Option[Widget] = scala.None, flags: AnimGifFlags = AnimGifFlags.None): AnimGifImage =
    App.checkThread()
    if bytes == null || bytes.isEmpty then throw ImageLoadException("cannot load GIF data: no data")
    val cv = canvas.fold(null)(_.raw.asInstanceOf[Ptr[Byte]])
    val r  = si.Fl_Anim_GIF_Image_from(null, bytes.at(0).asInstanceOf[Ptr[CUnsignedChar]], bytes.length.toCSize, cv, flags.code.toUShort)
    AnimGifImage.attach(r.asInstanceOf[Raw], canvas, "GIF data")

  private[fltk] def attach(r: Raw, canvas: Option[Widget], what: String): AnimGifImage =
    if r == null then throw ImageLoadException(s"cannot load $what")
    val img = AnimGifImage.unsafeFromRaw(r)
    val gp  = r.asInstanceOf[Ptr[Fl_Anim_GIF_Image]]
    img.canvasWidget = canvas
    // On close: stop the timer, and take the image off a canvas still showing
    // it (FLTK set it with the unowned `image()`, so the canvas would keep a
    // dangling pointer).
    img.closeHooks ::= { () =>
      val _ = si.Fl_Anim_GIF_Image_stop(gp)
      img.canvasWidget.filterNot(_.isDeleted).foreach { c =>
        if c.ops.image(c.raw) == r.asInstanceOf[Ptr[Byte]] then c.image = scala.None
      }
    }
    canvas.foreach(_.onDelete { () =>
      if !img.isClosed then
        val _ = si.Fl_Anim_GIF_Image_stop(gp)
        img.canvasGone = true
    })
    if img.failed then { img.close(); throw ImageLoadException(s"cannot load $what") }
    img

trait AnimGifImageMethods:
  self: AnimGifImage =>
  private[fltk] var canvasWidget: Option[Widget] = scala.None
  private[fltk] var canvasGone                   = false

  private def gp = raw.asInstanceOf[Ptr[Fl_Anim_GIF_Image]]
  private def live =
    if canvasGone then throw IllegalStateException(s"the canvas of $this was deleted")
    gp

  /** The widget the animation plays in, if any. */
  def canvas: Option[Widget] = { val _ = gp; canvasWidget.filterNot(_.isDeleted) }
  /** Seconds frame `frame` is shown. */
  def delay(frame: Int): Double = si.Fl_Anim_GIF_Image_delay(gp, frame)
  def setDelay(frame: Int, seconds: Double): Unit = si.Fl_Anim_GIF_Image_set_delay(gp, frame, seconds)
  /** More than one frame. */
  def isAnimated: Boolean = si.Fl_Anim_GIF_Image_is_animated(gp) != 0
  /** Playback speed factor (1 = as in the file). */
  def speed: Double = si.Fl_Anim_GIF_Image_speed(gp)
  def speed_=(s: Double): Unit = si.Fl_Anim_GIF_Image_set_speed(gp, s)
  /** Starts (or restarts) playing; false if there are no frames. */
  def start(): Boolean = si.Fl_Anim_GIF_Image_start(live) != 0
  /** Stops playing; false if there are no frames. */
  def stop(): Boolean = si.Fl_Anim_GIF_Image_stop(gp) != 0
  /** Shows the next frame of a stopped animation; false after the last one. */
  def nextFrame(): Boolean = si.Fl_Anim_GIF_Image_next(live) != 0
  def playing: Boolean = si.Fl_Anim_GIF_Image_playing(gp) != 0

// ------------------------------------------------------------- pixel buffer --

/** Pixel memory owned by C (malloc'd), for images that draw from it without
  * copying ([[RgbImage.fromBuffer]], [[Draw.drawRgba]]): write pixels, then
  * `uncache()` the image (if kept) and redraw. Starts zeroed. Close it to
  * free the memory; that also closes the images using it. GUI thread only.
  */
final class PixelBuffer(val length: Int) extends AutoCloseable:
  require(length > 0, s"bad length $length")
  App.checkThread()
  private var p0: Ptr[Byte] = stdlib.calloc(length.toCSize, 1.toCSize)
  if p0 == null then throw OutOfMemoryError(s"cannot allocate $length bytes")
  private var users: List[Image] = Nil

  def isClosed: Boolean = p0 == null
  /** The memory; valid until `close()`. */
  def ptr: Ptr[Byte] =
    App.checkThread()
    if p0 == null then throw IllegalStateException("PixelBuffer was already closed")
    p0
  private def at(i: Int): Ptr[Byte] =
    if i < 0 || i >= length then throw IndexOutOfBoundsException(s"$i not in [0, $length)")
    ptr + i
  def apply(i: Int): Byte = !at(i)
  def update(i: Int, b: Byte): Unit = !at(i) = b
  /** Copies `len` bytes of `src` from `srcPos` (default: all of it) into the buffer at `offset`. */
  def write(src: Array[Byte], offset: Int = 0, srcPos: Int = 0, len: Int = -1): Unit =
    val n = if len < 0 then src.length - srcPos else len
    if n > 0 then
      require(srcPos >= 0 && srcPos + n <= src.length && offset >= 0 && offset + n <= length, "range out of bounds")
      val _ = string.memcpy(ptr + offset, src.at(srcPos), n.toCSize)
  def fill(b: Byte): Unit = { val _ = string.memset(ptr, b & 0xff, length.toCSize) }
  def toArray: Array[Byte] =
    val a = new Array[Byte](length)
    val _ = string.memcpy(a.at(0), ptr, length.toCSize)
    a

  private[fltk] def attach(img: Image): Unit = users = img :: users.filterNot(_.isClosed)

  /** Closes the images using it, then frees the memory. Idempotent. */
  def close(): Unit =
    App.checkThread()
    if p0 != null then
      users.foreach(_.close())
      users = Nil
      stdlib.free(p0)
      p0 = null
