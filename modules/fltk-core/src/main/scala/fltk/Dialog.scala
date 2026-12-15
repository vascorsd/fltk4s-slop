package fltk

import scala.scalanative.unsafe.*

import fltk.sys.dialog

/** Modal dialogs. Each call runs a nested event loop and returns when the
  * user answers (the rest of the UI keeps redrawing and work queued with
  * `App.execute` keeps running meanwhile). GUI thread only.
  */
object Dialog:
  def message(text: String): Unit = { App.checkThread(); Zone(dialog.Fl_message2(toCString(text))) }
  def alert(text: String): Unit   = { App.checkThread(); Zone(dialog.Fl_alert2(toCString(text))) }

  /** Up to three buttons; returns the index of the one clicked. Closing the
    * dialog (Esc / close button) counts as button 0.
    */
  def choice(text: String, button0: String, button1: String, button2: String = ""): Int =
    App.checkThread()
    Zone(dialog.Fl_choice2_n(toCString(text), toCString(button0), toCString(button1), toCString(button2)))

  /** A text prompt. None if cancelled. */
  def input(text: String, default: String = ""): Option[String] =
    App.checkThread()
    Zone {
      val r = dialog.Fl_input2(toCString(text), toCString(default))
      Option(r).map(fromCString(_))
    }
