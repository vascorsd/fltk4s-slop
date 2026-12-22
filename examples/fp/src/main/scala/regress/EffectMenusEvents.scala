// Regression tests for the fltk-effect layer, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See docs/FP-VS-CORE.md, "Changes to fltk-effect".

package regress

import cats.effect.{IO, Resource}
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.*
import harness.Check

/** A window holding a Flex column with a SysMenuBar and a button. */
private final case class MenuWin(win: Window, col: Widget[fltk.Flex], menu: Widget[fltk.SysMenuBar], button: Button)

private object MenuWin:
  def apply(gui: Gui, title: String): Resource[IO, MenuWin] =
    for
      win    <- gui.window(240, 100, title)
      col    <- win.child(fltk.Flex(0, 0, 240, 100).column())
      menu   <- col.child(fltk.SysMenuBar())
      button <- col.button(0, 0, 0, 0, "button")
      _      <- Resource.eval(col.exec(_.fixed(menu.core, 30)) >> win.show)
    yield MenuWin(win, col, menu, button)

/** On macOS FLTK takes a `SysMenuBar` out of its parent group (its items live
  * in the system menu bar), so core code that builds one inside a Flex gets
  * no bar in the window. `child` used to add it back, and the Flex then gave
  * it 30 px: rs/editor's fp version drew a grey strip the core one hasn't.
  * Elsewhere it's an ordinary child.
  */
object EffectSysMenuBar extends harness.FpExample:
  def name    = "regress/effect_sys_menu_bar"
  def mirrors = None
  type Ui     = MenuWin
  def ui(gui: Gui): Resource[IO, MenuWin] = MenuWin(gui, name)
  def awaitDone(ui: MenuWin): IO[Unit]    = ui.win.closeRequested

  def selfTest(gui: Gui, ui: MenuWin): IO[Unit] =
    gui.exec((ui.menu.core.parent.isDefined, ui.col.core.childCount, ui.button.core.y, ui.col.core.pad)).flatMap {
      (hasParent, n, y, gap) =>
        if scala.util.Properties.isMac then
          Check(!hasParent && n == 1, s"the menu bar is in the window (parent $hasParent, ${n} children)") >>
            Check(y == 0, s"the button is at y=$y, below a menu bar that isn't there")
        // the 30 px bar, then the Flex's gap (5 px: Rust's default, which fltk.Flex takes)
        else Check(hasParent && n == 2 && y == 30 + gap, s"parent $hasParent, $n children, button y=$y, gap $gap")
    }

/** `subscribeItems` (menu items as a stream: each pick emits the item's
  * value, also `item.doCallback(menu)`, and the menu widget's own callback
  * isn't used) and `subscribeEventsWith` (a snapshot of the event state,
  * taken when the event arrives).
  */
object EffectMenusEvents extends harness.FpExample:
  def name    = "regress/effect_menus_events"
  def mirrors = None
  type Ui     = MenuWin
  def ui(gui: Gui): Resource[IO, MenuWin] = MenuWin(gui, name)
  def awaitDone(ui: MenuWin): IO[Unit]    = ui.win.closeRequested

  def selfTest(gui: Gui, ui: MenuWin): IO[Unit] =
    val items = List(MenuEntry("&File/&One", 1), MenuEntry("&File/&Two", 2))
    val picks = ui.menu.subscribeItems(items).use { picked =>
      for
        _  <- ui.menu.exec { m => m.findItem("&File/&Two").get.doCallback(m); m.findItem("&File/&One").get.doCallback(m) }
        vs <- picked.take(2).compile.toList.timeout(3.seconds)
        _  <- Check(vs == List(2, 1), s"picks $vs")
      yield ()
    }
    // the snapshot gets the EventInfo, and may read more event state (here the pointer)
    val events = ui.button.subscribeEventsWith(e => (e.event, App.eventXRoot)).use { evs =>
      for
        _  <- ui.button.exec(_.handleEvent(Event.Enter))
        e  <- evs.head.compile.lastOrError.timeout(3.seconds)
        _  <- Check(e._1 == Event.Enter, s"event $e")
      yield ()
    }
    picks >> events
