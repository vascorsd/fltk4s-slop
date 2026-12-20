// Ported from FLTK `test/scroll.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/scroll.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Scroll.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}

import fltk.effect.*
import fltk.{App, Draw, ScrollType}
import harness.{Check, Mvu}

/** FLTK test/scroll.cxx: an Fl_Scroll holding 80 coloured buttons and a
  * line drawing, with controls below for the scroll's box, its type()
  * (which scrollbars show, and when) and the side its scrollbars go on.
  * Model: those three settings; the view puts them on the scroll.
  */
object Scroll extends harness.FpExample:
  def name    = "fltktest/scroll"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Scroll.scala")

  /** Drawing: lines between 20 points on a circle, scaled to the widget. */
  def makeDrawing(x: Int, y: Int, w: Int, h: Int): fltk.CustomWidget =
    val d = fltk.CustomWidget(x, y, w, h)
    d.align = Align.Top
    d.box = BoxType.FlatBox
    d.color = Color.White
    d.draw({ d =>
      Draw.drawBox(d.box, d.x, d.y, d.w, d.h, d.color) // draw_box()
      Draw.withMatrix {
        Draw.translate(d.x + d.w / 2, d.y + d.h / 2)
        Draw.scale(d.w / 2, d.h / 2)
        Draw.setDrawColor(Color.Black)
        for i <- 0 until 20; j <- i + 1 until 20 do
          Draw.beginLine()
          Draw.vertex(math.cos(math.Pi * i / 10 + .1), math.sin(math.Pi * i / 10 + .1))
          Draw.vertex(math.cos(math.Pi * j / 10 + .1), math.sin(math.Pi * j / 10 + .1))
          Draw.endLine()
      }
    }, superDraw = false)
    d

  val choices = Seq(
    "0" -> ScrollType.None, "HORIZONTAL" -> ScrollType.Horizontal, "VERTICAL" -> ScrollType.Vertical,
    "BOTH" -> ScrollType.Both, "HORIZONTAL_ALWAYS" -> ScrollType.HorizontalAlways,
    "VERTICAL_ALWAYS" -> ScrollType.VerticalAlways, "BOTH_ALWAYS" -> ScrollType.BothAlways)

  val alignChoices = Seq(
    "left+top" -> (Align.Left | Align.Top), "left+bottom" -> (Align.Left | Align.Bottom),
    "right+top" -> (Align.Right | Align.Top), "right+bottom" -> (Align.Right | Align.Bottom))

  /** None: not set by the user yet (the scroll keeps FLTK's defaults). */
  final case class Model(box: Option[Boolean], scrollType: Option[ScrollType], align: Option[Align])

  enum Msg:
    case BoxSet(on: Boolean)
    case TypePicked(index: Int)
    case AlignPicked(index: Int)

  def update(m: Model, msg: Msg): Model = msg match
    case Msg.BoxSet(on)     => m.copy(box = Some(on))
    case Msg.TypePicked(i)  => m.copy(scrollType = Some(choices(i)._2))
    case Msg.AlignPicked(i) => m.copy(align = Some(alignChoices(i)._2))

  final case class Ui(window: Widget[fltk.PlainWindow], thescroll: Widget[fltk.Scroll], but1: Widget[fltk.LightButton],
      choice: Widget[fltk.Choice], achoice: Widget[fltk.Choice], mvu: Mvu[Model])

  private def menu(x: Int, y: Int, label: String, items: Seq[String], v: Int) =
    val c = fltk.Choice(x, y, 200, 25, label)
    items.foreach(c.addItem(_))
    c.value = v
    c

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window { val w = fltk.PlainWindow(5 * 75, 400, ""); w.box = BoxType.NoBox; w }
      scroll <- window.child(fltk.Scroll(0, 0, 5 * 75, 300))
      // its contents, created inside it as in the original
      _      <- Resource.eval(scroll.exec { s =>
                  fltk.Group.unparented { // (restores the current group after)
                    fltk.Group.setCurrent(Some(s))
                    var n = 0
                    for y <- 0 until 16; x <- 0 until 5 do
                      val b = fltk.Button(x * 75, y * 25 + (if y >= 8 then 5 * 75 else 0), 75, 25)
                      b.label = n.toString
                      n += 1
                      b.color = Color.byIndex(n)
                      b.labelColor = Color.White
                    makeDrawing(0, 8 * 25, 5 * 75, 5 * 75)
                    s.end()
                  }
                })
      _      <- Resource.eval(window.exec(_.resizable(scroll.core)))
      _      <- window.child { val b = fltk.Frame(0, 300, 5 * 75, 400 - 300); b.box = BoxType.FlatBox; b } // gray area below the scroll
      but1   <- window.child(fltk.LightButton(150, 310, 200, 25, "box"))
      choice <- window.child(menu(150, 335, "type():", choices.map(_._1), 3))
      achoice <- window.child(menu(150, 360, "scrollbar.align():", alignChoices.map(_._1), 3))
      _      <- Resource.eval(window.show)
      boxes  <- but1.subscribeCallbacks(b => Msg.BoxSet(b.value))
      types  <- choice.subscribeCallbacks(c => Msg.TypePicked(c.value))
      aligns <- achoice.subscribeCallbacks(c => Msg.AlignPicked(c.value))
      mvu    <- Mvu(Model(None, None, None), boxes.merge(types).merge(aligns))(update) { (prev, m) =>
                  scroll.exec { s =>
                    if prev.exists(_.box != m.box) then m.box.foreach(on => s.box = if on then BoxType.DownFrame else BoxType.NoBox)
                    if prev.exists(_.scrollType != m.scrollType) then m.scrollType.foreach(s.scrollType = _)
                    if prev.exists(_.align != m.align) then m.align.foreach(s.scrollbar.align = _)
                    s.redraw()
                  }
                }
    yield Ui(window, scroll, but1, choice, achoice, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    /** Picks item `i` of a Choice as the user would, and lets the scroll lay out. */
    def pick(c: Widget[fltk.Choice], i: Int) =
      mvu.after(c.exec { c => c.value = i; c.doCallback() }) >>
        thescroll.exec { s => s.window.foreach(_.redraw()); App.flush() }
    def check(cond: fltk.Scroll => Boolean, msg: fltk.Scroll => String) =
      thescroll.exec(s => (cond(s), msg(s))).flatMap((ok, m) => Check(ok, m))
    def sb(s: fltk.Scroll) = s.scrollbarSize match { case 0 => App.scrollbarSize; case z => z }
    def vs(s: fltk.Scroll) = s.scrollbar
    def hs(s: fltk.Scroll) = s.hscrollbar
    for
      _ <- check(s => s.contents.size == 81 && s.scrollType == ScrollType.Both, s => s"${s.contents.size} children, type ${s.scrollType}")
      c <- gui.exec((choice.core.choice, achoice.core.choice))
      _ <- Check(c._1.contains("BOTH") && c._2.contains("right+bottom"), c.toString)
      // the contents are taller than the scroll, so the vertical scrollbar
      // shows (on the right); it narrows the view below the contents' width,
      // so the horizontal one shows too (at the bottom)
      _ <- gui.exec(App.flush())
      _ <- check(s => vs(s).visible && hs(s).visible && vs(s).x == s.x + s.w - sb(s) && hs(s).y == s.y + s.h - sb(s),
             s => s"v ${vs(s).visible} at x ${vs(s).x}, h ${hs(s).visible} at y ${hs(s).y}")

      _ <- thescroll.exec(_.scrollTo(0, 100))
      _ <- check(s => s.yposition == 100 && s.contents.head.label == "0" && s.contents.head.y == -100,
             s => s"y ${s.yposition}, button 0 at ${s.contents.head.y}")

      _ <- pick(choice, 6) // BOTH_ALWAYS
      _ <- check(s => s.scrollType == ScrollType.BothAlways && vs(s).visible && hs(s).visible, s => s"type ${s.scrollType}, h ${hs(s).visible}")
      _ <- check(s => hs(s).y == s.y + s.h - sb(s), s => s"horizontal scrollbar at y ${hs(s).y}")
      _ <- pick(achoice, 0) // left+top
      _ <- check(s => vs(s).x == s.x && hs(s).y == s.y, s => s"scrollbars at x ${vs(s).x}, y ${hs(s).y}")
      _ <- pick(choice, 0) // no scrollbars
      _ <- check(s => !vs(s).visible && !hs(s).visible, _ => "scrollbars shown with type 0")
      _ <- pick(choice, 2) // VERTICAL
      _ <- pick(achoice, 3)
      _ <- check(s => vs(s).visible && !hs(s).visible && vs(s).x == s.x + s.w - sb(s), s => s"v ${vs(s).visible} at ${vs(s).x}, h ${hs(s).visible}")

      _ <- mvu.after(but1.exec { b => b.value = true; b.doCallback() })
      _ <- check(_.box == BoxType.DownFrame, s => s"box ${s.box}")
      _ <- mvu.after(but1.exec { b => b.value = false; b.doCallback() })
      _ <- check(_.box == BoxType.NoBox, s => s"box ${s.box}")
    yield ()
