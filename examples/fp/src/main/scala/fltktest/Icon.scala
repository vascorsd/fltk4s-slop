// Ported from FLTK `test/icon.cxx`
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/icon.cxx
//   Copyright 1998-2021 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// fp-style (cats-effect + fs2) version of the core-style port examples/upstream/src/main/scala/fltktest/Icon.scala,
// with the same UI, behaviour and self-checks. Compare them in docs/FP-VS-CORE.md.

package fltktest

import cats.effect.{IO, Resource}
import scala.util.Using

import fltk.effect.*
import harness.Check
import harness.Loop

/** FLTK test/icon.cxx: a menu that sets the window's icon (title bar, Dock,
  * task switcher) to a plain red, green or blue 32x32 RGB image, or none.
  * The menu's picks are a stream; the state is the last icon's color (read
  * back from the image) and the number of picks.
  */
object Icon extends harness.FpExample:
  def name    = "fltktest/icon"
  def mirrors = Some("examples/upstream/src/main/scala/fltktest/Icon.scala")

  val choices: Seq[(String, Color)] =
    Seq("None" -> Color.ForeGround, "Red" -> Color.Red, "Green" -> Color.Green, "Blue" -> Color.Blue)

  /** Color of the last icon image passed to `setIcon` (None: the icon was
    * removed), read back from the image itself, and how many picks there were.
    * The window's icon isn't read back: fltk-core has no icon getter, so the
    * checks cover the menu and the images it makes, not what the window shows.
    */
  final case class State(lastIcon: Option[(Int, Int, Int)], calls: Int)

  final case class Ui(win: Widget[fltk.DoubleWindow], choice: Widget[fltk.Choice], state: Loop[State])

  /** choice_cb: sets the icon. GUI thread. */
  def setIcon(win: fltk.DoubleWindow, c: Color): Option[(Int, Int, Int)] =
    if c != Color.ForeGround then // 0: "None"
      // choice was "Red", "Green"..
      val buffer = new Array[Byte](32 * 32 * 3)
      Using.resource(fltk.RgbImage(buffer, 32, 32, fltk.ColorDepth.Rgb8)) { rgbicon =>
        rgbicon.colorAverage(c, 0.0f)
        val px = rgbicon.toRgbData
        win.setIcon(Some(rgbicon)) // once assigned, 'rgbicon' can go out of scope
        Some((px(0) & 0xff, px(1) & 0xff, px(2) & 0xff))
      }
    else
      // choice was "None"..
      win.setIcon(None) // reset window icon
      None

  def ui(gui: Gui): Resource[IO, Ui] =
    for
      win    <- gui.window(fltk.DoubleWindow(400, 300, "FLTK Window Icon Test"))
      choice <- win.child {
                  val c = fltk.Choice(120, 100, 200, 25, "Window icon:")
                  choices.foreach((label, _) => c.addItem(label))
                  c.when = CallbackTrigger.Release | CallbackTrigger.NotChanged
                  c.tooltip = "Sets the application icon for window manager. " +
                    "Affects e.g. titlebar, toolbar, Dock, Alt-Tab.."
                  c
                }
      picks  <- choice.subscribeCallbacks(c => choices(math.max(0, c.value))._2)
      state  <- Loop(State(None, 0), picks)((s, c) => win.exec(setIcon(_, c)).map(icon => State(icon, s.calls + 1)))
      _      <- Resource.eval(win.show)
      _      <- Resource.eval(state.after(choice.trigger)) // make default take effect
    yield Ui(win, choice, state)

  def awaitDone(ui: Ui): IO[Unit] = IO.race(ui.win.closeRequested, ui.state.failed).void

  def selfTest(gui: Gui, ui: Ui): IO[Unit] =
    import ui.*
    def pick(i: Int) = state.after(choice.exec { c => c.value = i; c.doCallback() })
    // each pick runs the callback and builds an icon of the right color
    for
      s <- state.state
      _ <- Check(s.calls == 1 && s.lastIcon.isEmpty, "the initial do_callback() didn't clear the icon")
      s <- pick(1)
      red <- gui.exec(Color.Red.toRgb)
      _ <- Check(s.lastIcon.contains(red), s"red icon is ${s.lastIcon}")
      s <- pick(3)
      blue <- gui.exec(Color.Blue.toRgb)
      _ <- Check(s.lastIcon.contains(blue), s"blue icon is ${s.lastIcon}")
      s <- pick(0)
      _ <- Check(s.lastIcon.isEmpty && s.calls == 4)
    yield ()
