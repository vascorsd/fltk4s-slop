package fltktest

import fltk.*
import harness.Find

/** Checks [[PixmapBrowser]] from outside, without its dialogs (the file
  * chooser, the print dialog and the native save dialog; the check never
  * presses load, Print or save as SVG): a picked image is shown scaled
  * down to fit the box, keeping its proportions (`Fl_Image::scale`,
  * src/Fl_Image.cxx), with no label and the path as the window title; the
  * same name again does nothing; a directory shows a folder symbol and a
  * file that isn't an image a document symbol; the SVG save draws the
  * window with its buttons (into a temp file here).
  */
object PixmapBrowserCheck extends harness.Example:
  def source = harness.Source.fltk("test/pixmap_browser.cxx")
  def run(): Unit = _root_.fltktest.PixmapBrowser.main(Array.empty)

  override def selfTest(): Unit =
    import _root_.fltktest.PixmapBrowser as P
    val win = Find.window
    val b   = P.b
    assert(win.w == 400 && win.h == 450 && b.box == BoxType.ThinDownBox && b.align == (Align.Inside | Align.Center | Align.Clip),
      s"${win.w}x${win.h} ${b.box} ${b.align}")
    for l <- Seq("load", "Print", "save as SVG") do { val _ = Find.labelled[Button](l) }
    assert(b.image.isEmpty && b.label == "")

    // an image larger than the box: scaled down to fit, proportions kept (751x537 into 380x380)
    val photo = harness.Assets("flutter_like.jpg")
    P.fileCb(photo)
    val img = b.image.getOrElse(throw AssertionError("no image shown"))
    assert(math.abs(img.w - 380) <= 1 && math.abs(img.h - 537 * 380 / 751) <= 1, s"shown at ${img.w}x${img.h}")
    assert(img.dataW == 751 && img.dataH == 537, s"data ${img.dataW}x${img.dataH}")
    assert(b.label == "" && b.labelSize == 14 && b.labelColor == Color.Foreground && win.label == photo, win.label)
    // a smaller one isn't enlarged (can_expand is off)
    P.fileCb(harness.Assets("porsche.xpm"))
    val small = b.image.getOrElse(throw AssertionError("no image shown"))
    assert(small.w == small.dataW && small.h == small.dataH && small.w < 380, s"porsche at ${small.w}x${small.h}")
    // the same name again: nothing happens
    b.labelSize = 3
    P.fileCb(harness.Assets("porsche.xpm"))
    assert(b.labelSize == 3, "the same file was loaded again")
    b.labelSize = 14

    // a directory: a folder; not an image: a document
    val dir = java.io.File(harness.Assets("porsche.xpm")).getParent
    P.fileCb(dir)
    assert(b.label == "@fileopen" && b.labelSize == 64 && b.labelColor == Color.Light2 && b.image.isEmpty, b.label)
    P.fileCb(harness.Assets("browser.cxx"))
    assert(b.label == "@filenew" && b.image.isEmpty && win.label == harness.Assets("browser.cxx"), b.label)

    // save as SVG, into a temp file: the window and its buttons
    val f = java.io.File.createTempFile("pixmap-browser", ".svg")
    try
      P.saveSvg(win, f.getPath)
      val svg = String(java.nio.file.Files.readAllBytes(f.toPath), "UTF-8")
      assert(svg.startsWith("<svg") || svg.contains("<svg"), "not an SVG")
      for l <- Seq("load", "Print", "save as SVG") do assert(svg.contains(s">$l</text>"), s"'$l' not in the SVG")
    finally { val _ = f.delete() }

    // back with an image, for the screenshot
    P.fileCb(photo)
