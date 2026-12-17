// Ported from FLTK `test/symbols.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/symbols.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Symbols.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import cats.syntax.all.*

import fltk.effect.*
import harness.{Check, Mvu}

/** FLTK test/symbols.cxx: every built-in `@` label symbol in a grid, each
  * drawn in a box with its name below, and sliders that rotate and resize
  * all of them by rewriting the labels (`@4->` points left, `@+3->` is
  * bigger). Model: orientation and size; the label of every symbol is a
  * pure function of it.
  */
object Symbols extends harness.FpExample:
  def name    = "fltktest/symbols"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Symbols.scala")

  val W    = 70
  val H    = 70
  val Rows = 6
  val Cols = 7

  val names = Seq("@->", "@>", "@>>", "@>|", "@>[]", "@|>", "@<-", "@<", "@<<", "@|<", "@[]<", "@<|",
                  "@<->", "@-->", "@+", "@->|", "@||", "@arrow", "@returnarrow", "@square", "@circle",
                  "@line", "@menu", "@UpArrow", "@DnArrow", "@search", "@FLTK", "@filenew", "@fileopen",
                  "@filesave", "@filesaveas", "@fileprint", "@refresh", "@reload", "@undo", "@redo",
                  "@import", "@export")

  /** (orientation, size) */
  type Model = (Int, Int)

  /** The label of symbol `name` (the box's, or with `legend` the ascii
    * legend's, with "@@" for a literal "@") for slider values `v` and `sze`.
    */
  def label(name: String, v: Int, sze: Int, legend: Boolean): String =
    val l    = name.drop(1)
    val mods =
      if v != 0 && sze != 0 then f"$sze%+d$v%d"
      else if v != 0 then s"$v"
      else if sze != 0 then f"$sze%+d"
      else ""
    if legend then s"@@$mods$l" else s"@$mods$l"

  /** A symbol's two widgets: the legend (no box, label below) and the box. */
  final case class Symbol(name: String, legend: Frame, box: Frame)

  final case class Ui(window: Widget[fltk.DoubleWindow], symbols: Seq[Symbol], orientation: Widget[fltk.ValueSlider], size: Widget[fltk.ValueSlider], mvu: Mvu[Model])

  private def slider(x: Int, y: Int, w: Int, label: String, lo: Double, hi: Double) =
    val s = fltk.ValueSlider(x, y, w, 16, label)
    s.typeCode = fltk.SliderType.Horizontal.code
    s.setRange(lo, hi)
    s.value = 0.0
    s.setStep(1)
    s

  def ui(gui: Gui): Resource[IO, Ui] =
    val (ww, wh) = (Cols * W, Rows * H + 60)
    for
      window  <- gui.window(fltk.DoubleWindow(ww, wh, ""))
      symbols <- names.zipWithIndex.toList.traverse { (name, n) => // bt()
                   val (x, y) = ((n % Cols) * W + 10, (n / Cols) * H + 10)
                   for
                     a <- window.child {
                            val a = fltk.Frame(x, y, W - 20, H - 20)
                            a.box = BoxType.NoBox
                            a.label = s"@$name"
                            a.align = Align.Bottom
                            a.labelSize = 11
                            a
                          }
                     b <- window.child {
                            val b = fltk.Frame(x, y, W - 20, H - 20)
                            b.box = BoxType.UpBox
                            b.label = name
                            b.labelColor = Color.Dark3
                            b
                          }
                   yield Symbol(name, a, b)
                 }
      orientation <- window.child(slider((ww * .05 + .5).toInt, wh - 40, (ww * .42 + .5).toInt, "Orientation", 0.0, 9.0))
      size        <- window.child(slider((ww * .53 + .5).toInt, wh - 40, (ww * .42 + .5).toInt, "Size", -3.0, 9.0))
      _           <- Resource.eval(window.exec(_.makeResizable(true)) >> window.show)
      os          <- orientation.subscribeCallbacks(_.value.toInt)
      ss          <- size.subscribeCallbacks(_.value.toInt)
      msgs         = os.map(v => (m: Model) => (v, m._2)).merge(ss.map(z => (m: Model) => (m._1, z)))
      mvu         <- Mvu[Model, Model => Model]((0, 0), msgs)((m, f) => f(m)) { (prev, m) =>
                       if prev.isEmpty then IO.unit // the labels start that way
                       else gui.exec {
                         symbols.foreach { s =>
                           s.box.core.label = label(s.name, m._1, m._2, legend = false)
                           s.legend.core.label = label(s.name, m._1, m._2, legend = true)
                         }
                         window.core.redraw()
                       }
                     }
    yield Ui(window, symbols, orientation, size, mvu)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.mvu.failed).void

  /** The inside of `w` (without the box's bevel), drawn offscreen, as rows of RGB. */
  private def pixels(w: Frame): IO[IndexedSeq[IndexedSeq[Int]]] = w.exec { w =>
    val (px, iw, ih) = Support.rgb(w)
    for y <- 4 until ih - 4 yield
      for x <- 4 until iw - 4 yield
        val i = (y * iw + x) * 3
        ((px(i) & 0xff) << 16) | ((px(i + 1) & 0xff) << 8) | (px(i + 2) & 0xff)
  }

  /** Which way an arrow drawn in `img` points: its tip is the end whose
    * outermost column of ink is shorter than the other end's (the shaft).
    */
  private def pointsRight(img: IndexedSeq[IndexedSeq[Int]]): Boolean =
    val bg   = img(0)(0)
    def ink(p: Int) = Seq(16, 8, 0).map(s => math.abs(((p >> s) & 0xff) - ((bg >> s) & 0xff))).sum > 120
    val cols = img.head.indices.filter(x => img.exists(row => ink(row(x))))
    def height(x: Int) = img.count(row => ink(row(x)))
    assert(cols.nonEmpty, "nothing drawn")
    height(cols.head) > height(cols.last)

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    val arrow  = symbols.find(_.name == "@->").get
    def labels = gui.exec((arrow.box.core.label, arrow.legend.core.label))
    def slide(s: Widget[fltk.ValueSlider], v: Double) = mvu.after(s.exec { s => s.value = v; s.doCallback() })
    def ink(img: IndexedSeq[IndexedSeq[Int]]) = img.flatten.count(_ != img(0)(0))
    for
      kinds <- gui.exec(symbols.map(s => (s.box.core.box, s.legend.core.box)))
      _ <- Check(symbols.size == 38 && kinds.forall(_ == (BoxType.UpBox, BoxType.NoBox)), s"${symbols.size} symbols")
      l <- labels
      _ <- Check(l == ("@->", "@@->"), s"labels $l")
      img0 <- pixels(arrow.box)
      _ <- Check(pointsRight(img0), "@-> doesn't point right")

      // orientation 4 turns every symbol by 180 degrees
      _ <- slide(orientation, 4)
      l <- labels
      _ <- Check(l == ("@4->", "@@4->"), s"labels $l")
      img4 <- pixels(arrow.box)
      _ <- Check(!pointsRight(img4), "@4-> doesn't point left")

      // size +2 together with the orientation, and back to plain
      _ <- slide(size, 2)
      l <- labels
      _ <- Check(l == ("@+24->", "@@+24->"), s"labels $l")
      big <- pixels(arrow.box)
      _ <- Check(ink(big) > ink(img4), s"bigger symbol not bigger: ${ink(big)} vs ${ink(img4)}")
      _ <- slide(orientation, 0)
      l <- labels
      _ <- Check(l._1 == "@+2->", l._1)
      _ <- slide(size, 0)
      l <- labels
      _ <- Check(l == ("@->", "@@->"), s"labels $l")
    yield ()
