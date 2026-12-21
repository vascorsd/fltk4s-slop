// Ported from FLTK `test/pixmap_browser.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pixmap_browser.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import scala.util.Using

import fltk.*

/** FLTK test/pixmap_browser.cxx: "load" picks an image file with FLTK's file
  * chooser and shows it scaled into the box (a folder or a document symbol
  * for a directory or a file that isn't an image); "Print" prints the
  * window and "save as SVG" writes it to an SVG file you pick.
  *
  * Differences, from cfltk gaps (docs/FINDINGS.md section 9):
  *  - The original shows each file as you select it in the chooser, through
  *    `fl_file_chooser_callback`; cfltk doesn't have it, so the port shows
  *    the picked file when the chooser closes (and keeps the old image on
  *    Cancel).
  *  - `Fl_GIF_Image::animate = true` (animated GIFs) has no cfltk setter:
  *    GIFs show their first frame.
  * The command line (an image to show, FLTK options) is not read.
  */
object PixmapBrowser:
  var b: Frame         = null
  var w: DoubleWindow  = null
  var name: String     = ""

  /** Redraws the windows every 1/10 s, for animated images. `menu_window()`
    * isn't in cfltk; FLTK's menu popups are Fl_Menu_Windows, as are its
    * tooltips (which the original does redraw).
    */
  private def forcedRedraw(t: Timeout): Unit =
    App.windows.foreach {
      case _: MenuWindow => ()
      case win           => win.redraw()
    }
    if App.firstWindow.isEmpty then t.cancel()

  def loadFile(n: String): Unit =
    def symbol(s: String): Unit =
      b.label = s
      b.labelSize = 64
      b.labelColor = Color.Light2
      b.image = None
      b.redraw()
    if java.io.File(n).isDirectory then symbol("@fileopen") // show a generic folder
    else
      val loaded =
        try Some(SharedImage.load(n))
        catch case _: ImageLoadException => None
      loaded match
        case None => symbol("@filenew") // show an empty document
        case Some(img) =>
          b.labelSize = 14
          b.labelColor = Color.Foreground
          // The box keeps its own copy: scale that one, and let ours go (release()).
          Using.resource(img) { i => b.image = Some(i) }
          b.image.foreach(_.scale(b.w, b.h, proportional = true, canExpand = false))
          b.label = ""
          b.redraw()

  def fileCb(n: String): Unit =
    if n != name then
      loadFile(n)
      name = n
      w.label = name

  def buttonCb(): Unit =
    val fname = FileDialogs.fileChooser("Image file?", "*.{bm,bmp,gif,ico,jpg,pbm,pgm,png,ppm,xbm,xpm,svg,svgz}", name)
    fname.foreach(fileCb) // fl_file_chooser_callback: see above
    println(fname.getOrElse("(null)"))

  def printCb(widget: Widget): Unit =
    val win = widget.window.getOrElse(w)
    Using.resource(Printer()) { printer =>
      if printer.beginJob(1).isDefined then
        printer.beginPage()
        val (width, height) = printer.printableRect
        var fw = win.decoratedW / width.toFloat
        val fh = win.decoratedH / height.toFloat
        if fh > fw then fw = fh
        printer.scale(1 / fw, 1 / fw)
        printer.printWindow(win)
        printer.endPage()
        printer.endJob()
    }

  def svgCb(widget: Widget): Unit =
    val win = widget.window.getOrElse(w)
    Using.resource(NativeFileChooser(FileDialogType.BrowseSaveFile)) { fnfc =>
      fnfc.title = "Pick a .svg file"
      fnfc.filter = "SVG\t*.svg\n"
      fnfc.options = FileDialogOptions.SaveAsConfirm | FileDialogOptions.UseFilterExt
      val picked = try fnfc.show() == NativeFileChooser.Result.Picked catch case _: IllegalStateException => false
      if picked then
        fnfc.filename.foreach(saveSvg(win, _))
    }

  /** Draws `win` with its title bar into an SVG file at `path`. */
  def saveSvg(win: WindowExt, path: String): Unit =
    Using.resource(SvgFileSurface(win.decoratedW, win.decoratedH, path))(_.drawDecoratedWindow(win))

  def main(args: Array[String]): Unit =
    Image.registerImages()

    val window = DoubleWindow(400, 450, "")
    w = window
    b = Frame(10, 45, 380, 380, "")
    b.box = BoxType.ThinDownBox
    b.align = Align.Inside | Align.Center | Align.Clip
    val button = Button(150, 5, 100, 30, "load")
    button.setCallback(_ => buttonCb())
    val _ = App.setVisual(Mode.Rgb) // !dvisual
    window.resizable(b)
    val print = Button(300, 425, 50, 25, "Print")
    print.setCallback(printCb)
    val svg = Button(190, 425, 100, 25, "save as SVG")
    svg.setCallback(svgCb)
    window.end()

    window.show()
    App.repeat(1.0 / 10)(forcedRedraw) // force periodic redraw (animate is on by default)
    App.run()
