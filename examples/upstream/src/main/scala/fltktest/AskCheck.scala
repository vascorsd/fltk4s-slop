package fltktest

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[Ask]] from outside. A timer answers each dialog as it comes up,
  * noting its title, icon and text field: the buttons' input and password
  * dialogs rename them (Cancel doesn't); closing the window asks whether to
  * quit, and "Dunno" shows a message after; the popup timer (restarted
  * early, not after 5 s) counts its messages, changes the icon's color, and
  * stops at "Stop these funny popups", leaving the icon white.
  */
object AskCheck extends harness.Example:
  def source = harness.Source.fltk("test/ask.cxx")
  def run(): Unit = _root_.fltktest.Ask.main(Array.empty)

  /** What a dialog showed when it was answered. */
  case class Seen(title: String, icon: String, field: Option[(String, Boolean)])

  override def selfTest(): Unit =
    val answers = mutable.Queue.empty[WindowExt => Unit]
    val seen = mutable.ListBuffer.empty[Seen]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        if answers.isEmpty then w.hide() // not expected: the checks below fail
        else
          // Fl_Message's window: its message, its input (hidden unless
          // asked for), its own icon box (src/Fl_Message.cxx:151-160)
          val kids = w.children.toList
          val icon = kids.lift(2).map(_.label).getOrElse("")
          // a password field is an Fl_Input of type FL_SECRET_INPUT (5)
          val field = kids.collectFirst { case i: InputExt if i.visible => (i.value, i.typeCode == 5) }
          seen += Seen(w.label, icon, field)
          answers.dequeue()(w)
      }
    }
    def press(label: String)(w: WindowExt): Unit = Find.labelled[Widget](label).doCallback()
    def typeIn(text: String)(w: WindowExt): Unit =
      w.children.collectFirst { case i: InputExt if i.visible => i }.get.value = text
      press("OK")(w)
    def answering(as: (WindowExt => Unit)*)(body: => Unit): List[Seen] =
      seen.clear(); answers.enqueueAll(as)
      body
      assert(answers.isEmpty, s"${answers.size} dialogs didn't come up")
      assert(App.modal.isEmpty, "a dialog is left")
      seen.toList

    try
      val win = Find.window
      val b  = Find.labelled[ReturnButton]("Test text")
      val b2 = Find.labelled[fltk.Button]("MyPassword")

      // the buttons: a text input and a password input, starting at the label
      val s1 = answering(typeIn("Renamed"))(b.doCallback())
      assert(s1.map(s => (s.icon, s.field)) == List(("§", Some(("Test text", false)))), s1.toString)
      assert(b.label == "Renamed")
      answering(press("Cancel"))(b.doCallback())
      assert(b.label == "Renamed", "Cancel renamed the button")
      val s2 = answering(typeIn("hunter2"))(b2.doCallback())
      assert(s2.map(s => (s.icon, s.field)) == List(("€", Some(("MyPassword", true)))), s2.toString)
      assert(b2.label == "hunter2")

      // closing the window: Cancel keeps it; Dunno shows a message, titled
      val hotspot = Dialog.hotspot
      val s3 = answering(press("Cancel"))(win.doCallback())
      assert(s3.map(_.title) == List("note: no hotspot set for this dialog") && Dialog.hotspot == hotspot, s3.toString)
      val s4 = answering(press("Dunno"), press("Close"))(win.doCallback())
      assert(s4.map(_.title) == List("note: no hotspot set for this dialog",
        "This dialog must be centered over the main window"), s4.toString)
      assert(win.shown)

      // the popups: "Close" lets them go on, "Stop these funny popups" ends them
      val icon = Dialog.messageIcon.get
      def popup(answer: WindowExt => Unit): List[Seen] =
        val before = Ask.n
        val color = icon.color
        val s = answering(answer) {
          Ask.timer.restart(0.05)
          val deadline = System.nanoTime() + 3_000_000_000L
          while Ask.n == before && System.nanoTime() < deadline do App.waitFor(0.05)
        }
        assert(Ask.n == before + 1, s"popups: ${Ask.n}")
        assert(icon.color != color, s"icon color stayed ${icon.color.code}")
        s
      val p1 = popup(press("Close"))
      assert(p1.map(_.title) == List("Message #1") && !Ask.stop && Ask.timer.active, p1.toString)
      val p2 = popup(press("Stop these funny popups"))
      assert(p2.map(_.title) == List("Message #2") && Ask.stop, p2.toString)
      // the next tick shows nothing, whitens the icon and doesn't come back
      Ask.timer.restart(0.05)
      val deadline = System.nanoTime() + 3_000_000_000L
      while Ask.n == 2 && System.nanoTime() < deadline do App.waitFor(0.05)
      assert(Ask.n == 3 && icon.color == Color.White && !Ask.timer.active, s"popups ${Ask.n}, icon ${icon.color.code}")
    finally closer.cancel()
