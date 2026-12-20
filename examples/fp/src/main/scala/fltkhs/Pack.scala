// Ported from fltkhs-demos `src/Examples/pack.hs`
//   https://github.com/deech/fltkhs-demos/blob/64ed6dfd281d309535ea94d6396c0260395b37d0/src/Examples/pack.hs
//   Copyright (c) 2015 Aditya Siram. MIT: examples/upstream/licenses/fltkhs-demos-MIT.txt
// which was itself ported from FLTK `test/pack.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pack.cxx
//   Copyright 1998-2022 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltkhs/Pack.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltkhs

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import fltk.PackType
import harness.{Check, Mvu}

/** fltkhs-demos src/Examples/pack.hs (MIT, Aditya Siram), itself FLTK's
  * test/pack.cxx: 24 buttons in a Pack inside a Scroll; radio light buttons
  * switch the pack direction, a slider sets the spacing. The model is the
  * direction (with a count of type changes: each click lays the buttons out
  * again, as in the original) and the spacing.
  */
object Pack extends harness.FpExample:
  def name    = "fltkhs/pack"
  def mirrors = Some("examples/upstream/src/main/scala/fltkhs/Pack.scala")

  final case class Model(packType: PackType, typeChanges: Int, spacing: Int)

  enum Msg:
    case SetType(t: PackType)
    case Spacing(px: Int)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.SetType(t)  => m.copy(packType = t, typeChanges = m.typeChanges + 1)
    case Msg.Spacing(px) => m.copy(spacing = px)

  final case class Ui(win: Widget[fltk.DoubleWindow], scrolled: Widget[fltk.Scroll], pack: Widget[fltk.Pack],
                      lb1: Widget[fltk.LightButton], vs: Widget[fltk.HorValueSlider], mvu: Mvu[Model])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      w        <- gui.window(fltk.DoubleWindow(360, 370, ""))
      scrolled <- w.child(fltk.Scroll(10, 10, 340, 285))
      pack     <- scrolled.child { val p = fltk.Pack(10, 10, 340, 285); p.box = BoxType.DownFrame; p }
      _        <- (1 to 24).toList.traverse(i => pack.child(fltk.Button(25 + i * 10, 25 + i * 10, 25, 25, s"b$i")))
      // pack.hs's `setResizable w (Just w)`; FLTK's pack.cxx makes the pack the resizable
      _        <- Resource.eval(w.exec(x => x.resizable(x)))
      lb1      <- w.child(fltk.LightButton(10, 305, 165, 25, "HORIZONTAL").withType(fltk.ButtonType.Radio.code))
      lb2      <- w.child {
                    val b = fltk.LightButton(185, 305, 165, 25, "VERTICAL").withType(fltk.ButtonType.Radio.code)
                    b.value = true
                    b
                  }
      vs       <- w.child {
                    val s = fltk.HorValueSlider(100, 335, 250, 25, "Spacing: ")
                    s.align = Align.Left
                    s.setRange(0, 30)
                    s.setStep(1)
                    s
                  }
      _        <- Resource.eval(w.show)
      horiz    <- lb1.subscribeCallbacks(_ => Msg.SetType(PackType.Horizontal))
      vert     <- lb2.subscribeCallbacks(_ => Msg.SetType(PackType.Vertical))
      spacing  <- vs.subscribeCallbacks(s => Msg.Spacing(s.value.toInt))
      init     <- Resource.eval(pack.exec(p => Model(p.packType, 0, p.spacing)))
      mvu      <- Mvu(init, horiz.merge(vert).merge(spacing))(update) {
                    case (Some(prev), m) =>
                      gui.exec {
                        val (sc, pk) = (scrolled.core, pack.core)
                        if m.typeChanges != prev.typeChanges then
                          pk.children.foreach(_.resize(0, 0, 25, 25))
                          pk.resize(sc.x, sc.y, sc.w, sc.h)
                          pk.parent.foreach { p =>
                            p.redraw()
                            pk.packType = m.packType
                            pk.redraw()
                          }
                        if m.spacing != prev.spacing then
                          pk.spacing = m.spacing
                          sc.redraw()
                      }
                    case (None, _) => IO.unit
                  }
    yield Ui(w, scrolled, pack, lb1, vs, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    for
      // Vertical: full width, stacked 25px apart; the Pack grows to fit (24 * 25).
      _ <- gui.exec {
             val cs = pack.core.children
             assert(cs.forall(_.w == cs(0).w) && cs(0).w > 300 && cs(1).y - cs(0).y == 25, s"${cs(0).w} ${cs(1).y - cs(0).y}")
             assert(pack.core.h >= 600, s"pack h=${pack.core.h}")
             assert(scrolled.core.contents == Seq(pack.core), "Scroll.contents should hide the scrollbars")
           }
      m <- mvu.after(vs.exec { s => s.value = 5; s.doCallback() })
      _ <- pack.exec(p => assert(p.spacing == 5 && m.spacing == 5))
      _ <- mvu.after(lb1.exec { b => b.value = true; b.doCallback() })
      // Packs lay out at draw time; force one now.
      _ <- pack.exec { pack =>
             pack.window.foreach(_.redraw())
             fltk.App.flush()
             val cs = pack.children
             assert(pack.packType == PackType.Horizontal && cs(1).x - cs(0).x == 30 && cs(0).h == cs(1).h && cs(0).h > 200,
               s"type ${pack.packType.code}, dx ${cs(1).x - cs(0).x}, h ${cs(0).h}")
           }
    yield ()
