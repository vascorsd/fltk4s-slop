package fltk.effect.testkit

import cats.effect.IO
import scala.concurrent.duration.*

import fltk.App
import fltk.effect.{Gui, Widget}

/** What a person does, done through the widgets' API, from any fiber.
  *
  * cfltk can't make the event data FLTK's handlers read (the key, the mouse
  * position), so a test can't send real clicks and keys. These do what
  * FLTK's own handlers do in the end: an input edits its text as typing
  * would (which calls its callback, if it's `when = Changed`), a menu item
  * runs its callback, a dialog's button is pressed. Each leads to the
  * messages the real action would.
  */
object User:
  /** Types `text` at the end of `input`: an edit FLTK can undo, which calls
    * the input's callback when it's `when = Changed`, as each keystroke does.
    */
  def typeAtEnd[I <: fltk.InputExt](input: Widget[I], text: String): IO[Unit] =
    input.exec { i => i.position = i.value.length; i.insert(text) }

  /** Replaces the text of `input`, as selecting it all and typing does. */
  def replace[I <: fltk.InputExt](input: Widget[I], text: String): IO[Unit] =
    input.exec { i => i.position = 0; i.mark = i.value.length; i.insert(text) }

  /** Picks the item at `path` ("&File/&Save") of `menu`, as choosing it
    * does, without opening the menu: what `Fl_Menu_::picked` and
    * `Fl_Menu_::setonly` do (src/Fl_Menu_.cxx). A toggle item flips; a radio
    * item turns on and the radio items next to it (up to a divider) turn
    * off; the item becomes the menu's value; then the item's own callback
    * runs (cfltk runs nothing for an item without one). Fails if there's no
    * such item.
    */
  def pick[M <: fltk.MenuExt](menu: Widget[M], path: String): IO[Unit] =
    menu.exec { m =>
      val i    = m.findIndex(path)
      val item = m.at(i).getOrElse(throw AssertionError(s"no menu item '$path'"))
      def radioAt(j: Int) = m.at(j).exists(it => it.label.isDefined && it.isRadio)
      def divider(j: Int) = m.mode(j).has(fltk.MenuFlag.MenuDivider)
      if item.isRadio then
        if !item.value then
          var j = i
          while !divider(j) && radioAt(j + 1) do { j += 1; m.at(j).foreach(_.clear()) }
          j = i - 1
          while j >= 0 && radioAt(j) && !divider(j) do { m.at(j).foreach(_.clear()); j -= 1 }
          item.set()
      else if item.isCheckbox then (if item.value then item.clear() else item.set())
      m.setItem(item)
      item.doCallback(m)
    }

  /** Selects line `line` (1-based) of `browser` and calls its callback, as a
    * click on that line does.
    */
  def select[B <: fltk.BrowserExt](browser: Widget[B], line: Int): IO[Unit] =
    browser.exec { b => b.select(line); b.doCallback() }

  /** Presses the button labelled `label` in the modal dialog that opens
    * next (`gui.choice`, `gui.choice2`, `gui.message`...). Returns at once: a
    * fiber waits for the dialog, then presses the button on the GUI thread
    * (`gui.exec` runs inside the dialog's own event loop). Only the dialog's
    * widgets are searched, so a button with the same label in another
    * window isn't pressed. Call it before the action that opens the dialog.
    * The fiber gives up after `within`.
    */
  def answer(gui: Gui, label: String, within: FiniteDuration = 5.seconds): IO[Unit] =
    def tree(w: fltk.Widget): List[fltk.Widget] = w :: (w match
      case g: fltk.GroupExt => g.children.toList.flatMap(tree)
      case _                => Nil)
    val press = gui.exec {
      App.modal.toList.flatMap(tree).find(_.label == label).exists { w => w.doCallback(); true }
    }
    (IO.sleep(20.millis) >> press).iterateUntil(identity).timeout(within).start.void
