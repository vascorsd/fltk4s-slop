// Ported from FLTK `examples/shapedwindow.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/shapedwindow.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltkexamples

import scala.util.Using

import fltk.*

/** FLTK examples/shapedwindow.cxx: a borderless window shaped like a disc
  * with a hole, filled with a tiled pixmap, dragged with the mouse, with
  * Close, Shrink and Enlarge buttons (the shape scales with the window).
  *
  * The tile is FLTK's test/pixmaps/tile.xpm (the C++ #includes it), loaded
  * from the file. The C++ dragbox subclasses Fl_Box; here a Frame gets a
  * handle hook. Core's `image =` and `shape =` keep copies, so the images
  * are closed after use where the C++ deletes them at exit.
  */
object Shapedwindow extends harness.Example:
  def source = harness.Source.fltk("examples/shapedwindow.cxx")

  private def cb(w: Widget): Unit = w.window.foreach(_.hide())

  /** dragbox: a box that moves its window when dragged. */
  private def dragbox(x: Int, y: Int, w: Int, h: Int): Frame =
    val b = Frame(x, y, w, h)
    var (fromx, fromy, winx, winy) = (0, 0, 0, 0)
    b.handle { (b, event) =>
      event match
        case Event.Push =>
          fromx = App.eventXRoot
          fromy = App.eventYRoot
          winx = b.window.get.xRoot
          winy = b.window.get.yRoot
          true
        case Event.Drag =>
          val deltax = App.eventXRoot - fromx
          val deltay = App.eventYRoot - fromy
          b.window.get.setPos(winx + deltax, winy + deltay)
          true
        case _ => false
    }
    b

  private val factor = 1.3f

  private def shrink(wdgt: Widget, dim: Int): Unit =
    val win = wdgt.window.get
    val old = win.w
    win.setSize((old / factor).toInt, (old / factor).toInt)
    if win.w <= dim then wdgt.deactivate()

  private def enlarge(wdgt: Widget, data: Widget): Unit =
    val win = wdgt.window.get
    val old = win.w
    win.setSize((old * factor).toInt, (old * factor).toInt)
    data.activate()

  def prepareShape(w: Int): RgbImage =
    // draw a white circle with a hole in it on black background
    Using.resource(ImageSurface(w, w)) { surf =>
      surf.drawing {
        Draw.setDrawColor(Color.Black)
        Draw.rectf(-1, -1, w + 2, w + 2)
        Draw.setDrawColor(Color.White)
        Draw.pie(2, 2, w - 4, w - 4, 0, 360)
        Draw.setDrawColor(Color.Black)
        Draw.pie((0.7 * w).toInt, w / 2, w / 4, w / 4, 0, 360)
      }
      surf.image() // return white image on black background
    }

  private var win: DoubleWindow = null
  private var box: Frame        = null
  private var close: Button     = null
  private var bs: Button        = null
  private var be: Button        = null

  def run(): Unit =
    val dim = 200
    win = DoubleWindow(100, 100, dim, dim, "Testing1")
    Using.resource(prepareShape(dim))(img => win.shape = Some(img))
    box = dragbox(0, 0, win.w, win.h)
    Using.resource(XpmImage.load(harness.Assets("tile.xpm"))) { pxm =>
      Using.resource(TiledImage(pxm))(t => box.image = Some(t))
    }
    var g = Group(10, 20, 80, 20)
    g.box = BoxType.NoBox
    close = Button(10, 20, 80, 20, "Close")
    close.setCallback(cb)
    g.end()
    g.makeResizable(false)
    g = Group(60, 70, 80, 40, "Drag me")
    g.box = BoxType.NoBox
    g.align = Align.Top
    bs = Button(60, 70, 80, 20, "Shrink")
    bs.setCallback(shrink(_, dim))
    bs.deactivate()
    be = Button(60, 90, 80, 20, "Enlarge")
    val shrinkButton = bs
    be.setCallback(enlarge(_, shrinkButton))
    g.end()
    g.makeResizable(false)
    win.end()
    win.resizable(win)
    win.show()
    App.run()

  override def selfTest(): Unit =
    val shape = win.shape.getOrElse(throw AssertionError("no shape"))
    assert(shape.w == 200 && shape.h == 200, s"shape ${shape.w}x${shape.h}")
    // the window's shape (its copy of the image): black corners, white disc,
    // black hole. Window coordinates, scaled to the image's pixel data.
    val px = shape.toRgbData
    val (sc, d) = (shape.dataW.toDouble / shape.w, shape.depth)
    def at(x: Int, y: Int) = px(((y * sc).toInt * shape.dataW + (x * sc).toInt) * d) & 0xff
    assert(at(0, 0) == 0 && at(40, 100) == 255 && at(165, 125) == 0, s"corner ${at(0, 0)}, disc ${at(40, 100)}, hole ${at(165, 125)}")
    assert(box.image.exists(_.isInstanceOf[TiledImage]), s"box image ${box.image}")
    assert(!bs.active && be.active, "Shrink starts inactive")
    be.doCallback()
    val big = (200 * factor).toInt
    assert(win.w == big && win.h == big && bs.active, s"enlarged to ${win.w}x${win.h}, shrink active ${bs.active}")
    // the box fills the window; the buttons move but keep their size (their groups aren't resizable)
    assert(box.w == big && bs.w == 80 && bs.h == 20 && close.w == 80 && bs.x > 60, s"box ${box.w}, shrink ${bs.x},${bs.y},${bs.w}x${bs.h}")
    bs.doCallback()
    assert(win.w == (big / factor).toInt && !bs.active, s"shrunk to ${win.w}, shrink active ${bs.active}")
    close.doCallback()
    assert(!win.shown, "Close didn't hide the window")
