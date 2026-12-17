// Ported from fltk-rs `fltk/examples/hello_svg.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/hello_svg.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/HelloSvg.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}

import fltk.SvgImage
import fltk.effect.*
import harness.Check

/** fltk-rs examples/hello_svg.rs: an SVG from a file as a label image, one
  * from a string as the window icon. The images are resources, closed once
  * FLTK has its copies.
  */
object HelloSvg extends harness.FpExample:
  def name    = "rs/hello_svg"
  def mirrors = Some("examples/upstream/src/main/scala/rs/HelloSvg.scala")

  private val Image2 = """<svg viewBox="0 0 100 100">
<circle fill="red" cx="50" cy="50" r="20"></circle>
</svg>"""

  /** `examples/upstream/assets/<name>` (the core examples' assets), found
    * like the core harness does, also from examples/fp (where smoke.sh runs).
    */
  private def asset(name: String): String =
    val dir = sys.env.get("FLTK_EXAMPLES_ASSETS").map(java.io.File(_))
      .orElse(List("assets", "examples/upstream/assets", "../upstream/assets").map(java.io.File(_)).find(_.isDirectory))
      .getOrElse(java.io.File("assets"))
    java.io.File(dir, name).getAbsolutePath

  /** An image, closed on release. */
  private def image(gui: Gui)(load: => SvgImage): Resource[IO, SvgImage] =
    Resource.make(gui.exec(load))(i => gui.exec(i.close()))

  final case class Ui(win: Window, frame: Frame)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      _     <- Resource.eval(gui.setScheme(Scheme.Gleam))
      win   <- gui.window(fltk.Window(100, 100, 400, 300, "Hello from rust"))
      // Frame().withSize(360, 260).centerOfParent()
      frame <- win.child { val f = fltk.Frame(20, 20, 360, 260); f.box = BoxType.EngravedBox; f }
      _     <- image(gui)(SvgImage.load(asset("RustLogo.svg"))).use { image1 =>
                 frame.exec { f =>
                   image1.scale(200, 200, proportional = true, canExpand = true)
                   f.image = Some(image1) // the frame keeps a copy
                 }
               }.toResource
      _     <- Resource.eval(win.exec(_.makeResizable(true)) >> win.show)
      // FLTK copies window icons (converted to RGB)
      _     <- image(gui)(SvgImage.fromData(Image2)).use(icon => win.exec(_.setIcon(icon))).toResource
    yield Ui(win, frame)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    for
      img <- ui.frame.exec(_.image.map(i => (i.w, i.h, i.isInstanceOf[SvgImage])))
      _   <- Check(img.isDefined, "frame has no image")
      (w, h, isSvg) = img.get
      _   <- Check(math.max(w, h) == 200, s"image is ${w}x$h, expected to fit 200x200")
      _   <- Check(isSvg, s"image is not an SvgImage")
      // the from-string SVG parses and rasterizes
      s   <- image(gui)(SvgImage.fromData(Image2)).use(s => gui.exec { s.normalize(); (s.w, s.h, s.depth) })
      _   <- Check(s == (100, 100, 4), s"string SVG is $s")
      // a bad document is an exception, not a crash
      bad <- gui.exec(SvgImage.fromData("not svg")).attempt
      _   <- Check(bad.isLeft, "bad SVG loaded")
    yield ()
