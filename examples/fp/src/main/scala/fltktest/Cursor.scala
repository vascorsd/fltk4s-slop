// Ported from FLTK `test/cursor.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/cursor.cxx
//   Copyright 1998-2010 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Cursor.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import fltk.Draw
import harness.Check
import harness.Loop

/** FLTK test/cursor.cxx: pick the mouse cursor from a menu of every
  * `Fl_Cursor` (or a custom one made from an XPM), or by number with a
  * slider. The menu picks and slider moves are one stream of messages; the
  * state is the current cursor and whether a custom one was set.
  */
object Cursor extends harness.FpExample:
  def name    = "fltktest/cursor"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Cursor.scala")

  val choices: Seq[(String, Option[fltk.Cursor])] = Seq(
    "FL_CURSOR_DEFAULT" -> Some(fltk.Cursor.Default),
    "FL_CURSOR_ARROW"   -> Some(fltk.Cursor.Arrow),
    "FL_CURSOR_CROSS"   -> Some(fltk.Cursor.Cross),
    "FL_CURSOR_WAIT"    -> Some(fltk.Cursor.Wait),
    "FL_CURSOR_INSERT"  -> Some(fltk.Cursor.Insert),
    "FL_CURSOR_HAND"    -> Some(fltk.Cursor.Hand),
    "FL_CURSOR_HELP"    -> Some(fltk.Cursor.Help),
    "FL_CURSOR_MOVE"    -> Some(fltk.Cursor.Move),
    "FL_CURSOR_NS"      -> Some(fltk.Cursor.NS),
    "FL_CURSOR_WE"      -> Some(fltk.Cursor.WE),
    "FL_CURSOR_NWSE"    -> Some(fltk.Cursor.NWSE),
    "FL_CURSOR_NESW"    -> Some(fltk.Cursor.NESW),
    "FL_CURSOR_N"       -> Some(fltk.Cursor.N),
    "FL_CURSOR_NE"      -> Some(fltk.Cursor.NE),
    "FL_CURSOR_E"       -> Some(fltk.Cursor.E),
    "FL_CURSOR_SE"      -> Some(fltk.Cursor.SE),
    "FL_CURSOR_S"       -> Some(fltk.Cursor.S),
    "FL_CURSOR_SW"      -> Some(fltk.Cursor.SW),
    "FL_CURSOR_W"       -> Some(fltk.Cursor.W),
    "FL_CURSOR_NW"      -> Some(fltk.Cursor.NW),
    "FL_CURSOR_NONE"    -> Some(fltk.Cursor.None),
    "custom cursor"     -> None
  )

  enum Msg:
    case Picked(index: Int)  // a menu item
    case Slid(value: Double) // the slider

  final case class State(cursor: fltk.Cursor, customSet: Boolean)

  final case class Ui(window: Widget[fltk.DoubleWindow], choice: Widget[fltk.Choice], slider: Widget[fltk.HorValueSlider], state: Loop[State])

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      window <- gui.window(fltk.DoubleWindow(400, 300, "cursor"))
      choice <- window.child {
                  val c = fltk.Choice(80, 100, 200, 25, "Cursor:")
                  choices.foreach((label, _) => c.addItem(label))
                  c.when = CallbackTrigger.Release | CallbackTrigger.NotChanged
                  c
                }
      slider <- window.child {
                  val s = fltk.HorValueSlider(80, 180, 310, 30, "Cursor:")
                  s.align = Align.Left
                  s.setStep(1)
                  s.setPrecision(0)
                  s.setBounds(0, 255)
                  s.value = 0
                  s.value = fltk.Cursor.Default.code
                  s
                }
      // (the `#if 0` block drawing the manual's cursor diagram is left out)
      _      <- Resource.eval(window.exec(w => w.resizable(w)) >> window.show)
      picks  <- choice.subscribeCallbacks(c => Msg.Picked(c.value))
      slides <- slider.subscribeCallbacks(s => Msg.Slid(s.value))
      state  <- Loop(State(fltk.Cursor.Default, false), picks.merge(slides)) { (st, msg) =>
                  gui.exec {
                    msg match
                      case Msg.Picked(i) =>
                        choices(i)._2 match
                          case Some(c) => // choice_cb
                            slider.core.value = c.code
                            Draw.setCursor(c) // fl_cursor: the cursor of Fl::first_window()
                            st.copy(cursor = c)
                          case None => // custom_cb
                            Using.resource(fltk.XpmImage.load(Support.Assets("compressed.xpm"))) { pxm =>
                              Using.resource(fltk.RgbImage.fromPixmap(pxm)) { rgb =>
                                rgb.scale(16, 16, proportional = true, canExpand = false)
                                choice.core.topWindow.foreach(_.setCursorImage(rgb, rgb.w / 2, rgb.h / 2))
                              }
                            }
                            st.copy(customSet = true)
                      case Msg.Slid(v) => // setcursor
                        val c = fltk.Cursor(v.toInt)
                        Draw.setCursor(c)
                        st.copy(cursor = c)
                  }
                }
    yield Ui(window, choice, slider, state)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.window.closeRequested, ui.state.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    /** Picks menu item `i` as a click would. */
    def pick(i: Int) = state.after(choice.exec { c => c.value = i; c.doCallback() })
    def sliderValue = slider.exec(_.value)
    for
      n <- choice.exec(_.size)
      _ <- Check(n == choices.size + 1, s"$n menu entries") // + the end marker
      s <- pick(5) // FL_CURSOR_HAND
      v <- sliderValue
      _ <- Check(s.cursor == fltk.Cursor.Hand && v == 31.0, s"cursor ${s.cursor}, slider $v")
      _ <- pick(20) // FL_CURSOR_NONE
      v <- sliderValue
      _ <- Check(v == 255.0)
      s <- state.after(slider.exec { s => s.value = 66; s.doCallback() })
      _ <- Check(s.cursor == fltk.Cursor.Cross)
      s <- pick(21) // custom cursor: an XPM scaled to 16x16
      // only shows that the callback ran and setCursorImage didn't throw: the
      // window's cursor can't be read back
      _ <- Check(s.customSet, "custom cursor not set")
      s <- pick(0)
      v <- sliderValue
      _ <- Check(s.cursor == fltk.Cursor.Default && v == 0.0)
    yield ()
