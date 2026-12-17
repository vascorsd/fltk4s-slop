// Ported from fltk-rs `fltk/examples/frames.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/frames.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/rs/Frames.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package rs

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.Check

/** fltk-rs examples/frames.rs: one frame per box type, labelled with its
  * name; six Flex rows of them, each a list of child resources.
  */
object Frames extends harness.FpExample:
  def name    = "rs/frames"
  def mirrors = Some("examples/upstream/src/main/scala/rs/Frames.scala")

  /** Rust's `MyFrame`: a frame showing box type `idx`. */
  def myFrame(idx: Int): fltk.Frame =
    val f = fltk.Frame()
    // normally a constant, e.g. `f.box = BoxType.DownBox`
    f.box = BoxType(idx)
    f.color = Color.fromHex(0x7fffd4)
    f.label = f.box.name
    f.labelSize = 12
    f

  final case class Ui(win: Window, frames: List[Frame])

  val Ranges = List(0 until 8, 8 until 17, 17 until 26, 26 until 35, 35 until 44, 44 until 53)

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window { val w = fltk.Window().withSize(1000, 800).withLabel("Frames"); w.centerScreen(); w }
      // Rust's Flex::default_fill(): a 5 px-pad row the window's size, made a column
      col    <- win.child { val c = fltk.Flex(0, 0, 1000, 800).column(); c.margin = 20; c }
      frames <- Ranges.flatTraverse { r =>
                  for
                    row <- col.child(fltk.Flex())
                    _   <- Resource.eval(col.exec(_.fixed(row.core, 75)))
                    fs  <- r.toList.traverse(i => row.child(myFrame(i)))
                    _   <- Resource.eval(row.exec(_.pad = 10))
                  yield fs
                }
      _      <- Resource.eval(col.exec(_.pad = 30))
      _      <- Resource.eval(win.show >> win.exec(_.color = Color.White))
    yield Ui(win, frames)

  def awaitDone(ui: Ui): IO[Unit] = ui.win.closeRequested

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      _      <- Check(frames.length == 53, s"${frames.length} frames")
      l3     <- frames(3).label
      _      <- Check(l3 == "DownBox", s"frame 3 is '$l3'")
      sizes  <- gui.exec(frames.map(f => (f.core.w, f.core.h)))
      _      <- Check(sizes.forall((w, h) => w > 0 && h == 75), s"a frame wasn't laid out: $sizes")
    yield ()
