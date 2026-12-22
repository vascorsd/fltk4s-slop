package fltktest

import scala.collection.mutable

import fltk.*
import harness.Find

/** Checks [[Preferences]] from outside: the window; the defaults read from
  * empty preferences and where they are said to be; writing every setting
  * and reading the file back (with a fresh `fltk.Preferences`: values,
  * groups, a string with control characters); reading them into the form
  * again; the language message; Cancel and the window's close button
  * keeping the file as it was, OK saving it; starting again (as a new run
  * would) in German, then in English. Dialogs are answered by a timer.
  */
object PreferencesCheck extends harness.Example:
  def source = harness.Source.fltk("test/preferences.fl")
  def run(): Unit = Find.keepingOutput(_root_.fltktest.Preferences.main(Array.empty))

  override def selfTest(): Unit =
    import _root_.fltktest.Preferences as P
    def geom(w: Widget) = (w.x, w.y, w.w, w.h)
    def items(c: Choice) = (0 until c.size - 1).flatMap(i => c.at(i).flatMap(_.label)).toList
    def turns(n: Int): Unit = for _ <- 1 to n do App.waitFor(0.02)

    // dialogs answered by a timer, as in AskCheck
    val answers = mutable.Queue.empty[WindowExt => Unit]
    val seen = mutable.ListBuffer.empty[List[String]]
    val closer = App.repeat(0.02) { _ =>
      App.modal.filter(_.shown).foreach { w =>
        seen += w.children.toList.map(_.label)
        if answers.isEmpty then w.hide() // not expected: the checks below fail
        else answers.dequeue()(w)
      }
    }
    def press(label: String)(w: WindowExt): Unit = Find.labelled[Widget](label).doCallback()
    def answering(as: (WindowExt => Unit)*)(body: => Unit): List[List[String]] =
      seen.clear(); answers.enqueueAll(as)
      body
      assert(answers.isEmpty, s"${answers.size} dialogs didn't come up")
      assert(App.modal.isEmpty, "a dialog is left")
      assert(seen.size == as.size, s"${seen.size} dialogs for ${as.size} answers: $seen")
      seen.toList
    /** The settings as the form shows them. */
    def form = (P.wAlarm.value, P.wAmPm.value, P.wWear.value, P.wLeft.value, P.wRight.value,
      (P.wShower.value, P.wShave.value, P.wBrush.value), P.wDrink.value, P.wMilk.value, P.wBread.value,
      P.wButter.value, P.wEggs.value, P.wMinutes.value, P.wPaper.value, P.wLanguage.value)
    /** The preferences file, read with a fresh object. */
    def stored[A](f: fltk.Preferences => A): A =
      val app = fltk.Preferences.fromPath(P.prefsDir.toString, P.project, P.application)
      try f(app) finally app.close()
    /** Picks a language as a click would: the items have no callback of their own, so the choice's runs. */
    def pickLanguage(l: String): Unit = { Find.pickMenuItem(P.wLanguage, l); P.wLanguage.doCallback() }
    def button(label: String) = Find.all[Button].find(b => b.label == label && b.window.exists(_.widgetPtr == P.myWindow.widgetPtr)).get

    try
      // the window
      val win = P.myWindow
      assert(win.w == 322 && win.h == 355 && win.label == "My Preferences", "line 59")
      assert(geom(button("Cancel")) == (118, 316, 90, 24) && geom(button("OK")) == (217, 316, 90, 24), "line 60")
      for (l, x) <- List("Get Up:" -> 15, "Breakfast:" -> 163) do
        val g = Find.labelled[Group](l)
        assert(geom(g) == (x, 22, 144, 248) && g.box == BoxType.EngravedFrame && g.align == (Align.Top | Align.Left), s"line 63: $l")
      assert(items(P.wAmPm) == List("a.m.", "p.m.") && items(P.wWear) == List("shoes", "sandals", "flip flops", "bare foot"), "line 64")
      assert(items(P.wDrink) == List("coffee", "tea", "juice") && items(P.wBread) == List("wheat", "white", "rye", "sourdough"), "line 65")
      assert(items(P.wLanguage) == List("English", "German") && P.wLanguage.label == "Language:", "line 66")
      assert(List(P.wLeft, P.wRight).forall(b => b.typeCode == ButtonType.Radio.code && b.downBox == BoxType.RoundDownBox), "line 67")
      assert(P.wLeft.parent == P.wRight.parent && geom(P.wLeft.parentWidget.get) == (25, 112, 120, 76), "line 68")
      assert((P.wMinutes.minimum, P.wMinutes.maximum) == (2.0, 6.0) && P.wMinutes.align == Align.Right, "line 69")
      assert(geom(P.wEggs) == (173, 168, 30, 20) && P.wEggs.label == "eggs" && P.wEggs.align == Align.Right, "line 70")
      assert(Find.labelled[Frame]("of the bed").parent == P.wLeft.parent, "line 71")

      // the first run: the defaults, and where the preferences are
      assert(form == ("8:00", 0, 1, false, true, (true, false, true), 1, false, 0, true, "2", 3.2, "NY Times", 0), s"line 74: $form")
      // (a folder's preferences are $(path)/$(application).prefs: src/Fl_Preferences.cxx#L397)
      val file = s"${P.prefsDir}/test/preferences.prefs"
      val out = Find.printed
      assert(out.take(4) == List("Preferences file will be located at:", file, "App Preferences file is actually located at:", file), s"line 78: $out")
      assert(out(4) == "Preferences user data directory is located at:" && out(5) == s"${P.prefsDir}/test/preferences/", s"line 79: $out")

      // writing: every setting, and the file read back
      P.wAlarm.value = "6:45"; P.wAmPm.value = 1; P.wWear.value = 3
      P.wLeft.value = true; P.wRight.value = false
      P.wShower.value = false; P.wShave.value = true; P.wBrush.value = true
      P.wDrink.value = 2; P.wMilk.value = true; P.wBread.value = 3; P.wButter.value = false
      P.wEggs.value = "4"; P.wMinutes.value = 5.25; P.wPaper.value = "Le Monde"
      val written = form
      answering() { P.writePrefs() }
      assert(P.groupsFound == 7, "line 89")
      stored { app =>
        val (bed, eat) = (app.group("Bed"), app.group("Breakfast"))
        assert(app.getInt("language") == Some(0) && bed.getString("alarm") == Some("6:45"), "line 92")
        assert(List("ampm", "wear", "side", "taskFlags").map(bed.getInt) == List(1, 3, 1, 6).map(Some(_)), "line 93")
        assert(List("drink", "wMilk", "bread", "wButter").map(eat.getInt) == List(2, 1, 3, 0).map(Some(_)), "line 94")
        assert(eat.getString("nEggs") == Some("4") && eat.getDouble("minutes") == Some(5.25), "line 95")
        assert(eat.getString("newspaper") == Some("Le Monde") && eat.getString("3") == Some("Test3"), "line 96")
        assert(eat.getString("foo") == Some("bar\nfly\rBackslash: \\ and bell: \u0007 and delete: \u007f\n"), s"line 97: ${eat.getString("foo")}")
        assert(eat.group("More").getString("more") == Some("stuff") && app.groupNames.toSet == Set("Bed", "Breakfast"), s"line 98: ${app.groupNames}")
      }

      // in the file, control characters, \ and DEL are escaped (src/Fl_Preferences.cxx#L1009-L1031)
      val text = String(java.nio.file.Files.readAllBytes(java.nio.file.Path.of(file)), "UTF-8")
      assert(text.linesIterator.contains("""foo:bar\nfly\rBackslash: \\ and bell: \007 and delete: \177\n"""), s"line 103: $text")

      // reading them back into the form (radio and check buttons are only
      // ever turned on, as in the original)
      P.wAlarm.value = "x"; P.wAmPm.value = 0; P.wWear.value = 0; P.wLeft.value = false; P.wRight.value = true
      P.wShower.value = true; P.wShave.value = false; P.wBrush.value = false
      P.wDrink.value = 0; P.wMilk.value = false; P.wBread.value = 0; P.wButter.value = true
      P.wEggs.value = ""; P.wMinutes.value = 2; P.wPaper.value = ""
      P.readPrefs()
      assert(form == written.copy(_5 = true, _6 = (true, true, true)), s"line 112: $form")
      P.wRight.value = false; P.wShower.value = false

      // the language: a message, and German saved with OK, which closes the window
      val msg = answering(press("Close")) { pickLanguage("German") }
      assert(msg.head.contains("Please restart the app to use your new language setting."), s"line 117: $msg")
      answering() { Find.press(button("OK")) }
      turns(2)
      assert(win.isDeleted && stored(_.getInt("language")) == Some(1), "line 120")

      // started again: in German, with what was saved; with no newspaper
      // saved, the default is the German one
      assert(stored(_.group("Breakfast").deleteEntry("newspaper")), "line 124")
      P.start()
      val de = P.myWindow
      assert(de.label == "Meine Vorlieben" && P.wLanguage.label == "Sprache:" && P.wLanguage.value == 1, "line 127")
      assert(items(P.wAmPm) == List("früh", "spät") && items(P.wLanguage) == List("Englisch", "Deutsch"), "line 128")
      assert(items(P.wBread) == List("Weizen", "Weißbrot", "Roggen", "Sauerteig") && P.wEggs.label == "Eier", "line 129")
      assert(List("Abbrechen", "OK", "Aufstehen:", "Frühstück:", "vom Bett", "barfuß").forall(l => Find.all[Widget].exists(_.label == l) || items(P.wWear).contains(l)), "line 130")
      assert(form == written.copy(_13 = "Der Spiegel", _14 = 1), s"line 131: $form")
      assert(P.gettext("NY Times") == "Der Spiegel" && P.gettext("not in the table") == "not in the table", "line 132")
      // the close button and Cancel don't save
      P.wAlarm.value = "7:00"
      de.doCallback()
      turns(2)
      assert(de.isDeleted && stored(_.group("Bed").getString("alarm")) == Some("6:45"), "line 137")
      P.start()
      P.wAlarm.value = "7:00"
      Find.press(button("Abbrechen"))
      turns(2)
      assert(stored(_.group("Bed").getString("alarm")) == Some("6:45"), "line 142")
      // back to English (the message in German first)
      P.start()
      val msgDe = answering(press("Close")) { pickLanguage("Englisch") }
      assert(msgDe.head.contains("Bitte starten Sie die App erneut um Ihre Spracheinstellung zu nutzen."), s"line 146: $msgDe")
      answering() { Find.press(button("OK")) }
      turns(2)
      P.start()
      assert(P.myWindow.label == "My Preferences" && P.gLanguage == 0 && form == written.copy(_13 = "Der Spiegel"), s"line 150: $form")
    finally closer.cancel()
