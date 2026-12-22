// Ported from FLTK `test/preferences.fl` (a FLUID file, translated by hand)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/preferences.fl
//   The file has no copyright line; FLTK is Copyright 1998-2025 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/ports/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package fltktest

import java.nio.file.{Files, Path}

import fltk.*

/** FLTK test/preferences.fl: a form of morning habits kept between runs
  * with Fl_Preferences, in English or German through a minimal gettext.
  * OK saves the form and closes it, Cancel only closes it; a new language
  * applies at the next start.
  *
  * Deviations: the preferences are kept in a temporary folder, deleted when
  * the program ends, not in the user's settings (`Fl_Preferences::USER_L`).
  * The input fields' context menu (Cut, Copy, Paste) isn't translated:
  * cfltk can't set `Fl_Input::cut_menu_text` and the others (FINDINGS §9).
  * The window is shown without the command line (the original passes argv
  * to `show`).
  */
object Preferences:
  /** Current languages are: 0 = English, 1 = German. */
  var gLanguage = 0
  val project = "fltk.org"
  val application = "test/preferences"
  /** Where the preferences go: a temporary folder (see the deviations). */
  var prefsDir: Path = null

  private def openPrefs(): fltk.Preferences = fltk.Preferences.fromPath(prefsDir.toString, project, application)

  /** This is a minimal implementation of the GNU gettext API for systems
    * that don't have GNU libintl library.
    */
  val translationTable: Vector[(String, String)] = Vector(
    "Alarm at:" -> "Wecken um:",
    "Bread:" -> "Brot:",
    "Breakfast:" -> "Frühstück:",
    "Cancel" -> "Abbrechen",
    "Copy" -> "Kopieren",
    "Cut" -> "Ausschneiden",
    "Drink:" -> "Getränk:",
    "English" -> "Englisch",
    "German" -> "Deutsch",
    "Get Up:" -> "Aufstehen:",
    "Language:" -> "Sprache:",
    "My Preferences" -> "Meine Vorlieben",
    "NY Times" -> "Der Spiegel",
    "Newspaper:" -> "Tageszeitung:",
    "OK" -> "OK",
    "Paste" -> "Einfügen",
    "Please restart the app to use your new language setting." ->
      "Bitte starten Sie die App erneut um Ihre Spracheinstellung zu nutzen.",
    "Wear:" -> "Schuhwerk:",
    "a.m." -> "früh",
    "bare foot" -> "barfuß",
    "brush teeth" -> "Zähne putzen",
    "coffee" -> "Kaffee",
    "eggs" -> "Eier",
    "flip flops" -> "Schlappen",
    "juice" -> "Saft",
    "left side" -> "linke Seite",
    "min." -> "Min.",
    "of the bed" -> "vom Bett",
    "p.m." -> "spät",
    "right side" -> "rechte Seite",
    "rye" -> "Roggen",
    "sandals" -> "Sandalen",
    "shave" -> "rasieren",
    "shoes" -> "Schuhe",
    "shower" -> "duschen",
    "sourdough" -> "Sauerteig",
    "tea" -> "Tee",
    "wheat" -> "Weizen",
    "white" -> "Weißbrot",
    "with butter" -> "mit Butter",
    "with milk" -> "mit Milch")

  def gettext(text: String): String =
    translationTable.find(_._1 == text) match
      case Some((en, de)) => if gLanguage == 0 then en else de
      case None           => text
  /** FLUID's `tr()`. */
  private def tr(text: String): String = gettext(text)

  var myWindow: DoubleWindow = null
  var wAlarm: Input = null
  var wAmPm, wWear, wDrink, wBread, wLanguage: Choice = null
  var wLeft, wRight: RoundButton = null
  var wShower, wShave, wBrush, wMilk, wButter: CheckButton = null
  var wEggs: IntInput = null
  var wMinutes: ValueSlider = null
  var wPaper: Input = null

  def closeWindowCB(): Unit = myWindow.delete()

  def saveAndCloseWindowCB(): Unit =
    writePrefs()
    myWindow.delete()

  /** The window, as FLUID makes it (labels through gettext). */
  def makeWindow(): DoubleWindow =
    val w = DoubleWindow(322, 355, tr("My Preferences"))
    w.setCallback(_ => closeWindowCB())
    Button(118, 316, 90, 24, tr("Cancel")).setCallback(_ => closeWindowCB())
    Button(217, 316, 90, 24, tr("OK")).setCallback(_ => saveAndCloseWindowCB())
    def frame(x: Int, label: String)(body: => Unit): Unit =
      val g = Group(x, 22, 144, 248, tr(label))
      g.box = BoxType.EngravedFrame
      g.align = Align.Top | Align.Left
      body
      g.end()
    def choice(x: Int, y: Int, w: Int, label: String | Null, items: String*): Choice =
      val c = if label == null then Choice(x, y, w, 20) else Choice(x, y, w, 20, tr(label))
      c.downBox = BoxType.BorderBox
      if label != null then c.align = Align.Top | Align.Left
      // FLUID translates a static menu's items when it is first used
      for i <- items do c.addItem(tr(i))
      c.value = 0
      c
    def check(x: Int, y: Int, w: Int, label: String): CheckButton =
      val b = CheckButton(x, y, w, 24, tr(label))
      b.downBox = BoxType.DownBox
      b
    frame(15, "Get Up:") {
      wAlarm = Input(25, 47, 60, 20, tr("Alarm at:"))
      wAlarm.align = Align.Top | Align.Left
      wAmPm = choice(85, 47, 60, null, "a.m.", "p.m.")
      wWear = choice(25, 92, 120, "Wear:", "shoes", "sandals", "flip flops", "bare foot")
      val side = Group(25, 112, 120, 76)
      def radio(y: Int, label: String): RoundButton =
        val b = RoundButton(35, y, 100, 24, tr(label)).withType(ButtonType.Radio.code)
        b.downBox = BoxType.RoundDownBox
        b
      wLeft = radio(112, "left side")
      wRight = radio(136, "right side")
      Frame(35, 160, 100, 24, tr("of the bed"))
      side.end()
      wShower = check(25, 188, 105, "shower")
      wShave = check(25, 212, 105, "shave")
      wBrush = check(25, 236, 105, "brush teeth")
    }
    frame(163, "Breakfast:") {
      wDrink = choice(173, 48, 120, "Drink:", "coffee", "tea", "juice")
      wMilk = check(173, 68, 100, "with milk")
      wBread = choice(173, 116, 120, "Bread:", "wheat", "white", "rye", "sourdough")
      wButter = check(173, 136, 100, "with butter")
      wEggs = IntInput(173, 168, 30, 20, tr("eggs"))
      wEggs.align = Align.Right
      wMinutes = ValueSlider(173, 196, 70, 20, tr("min.")).withType(SliderType.Horizontal.code)
      wMinutes.align = Align.Right
      wMinutes.minimum = 2
      wMinutes.maximum = 6
      wMinutes.value = 3.1
      wPaper = Input(173, 239, 120, 20, tr("Newspaper:"))
      wPaper.align = Align.Top | Align.Left
    }
    wLanguage = choice(185, 283, 105, null, "English", "German")
    wLanguage.label = tr("Language:")
    wLanguage.setCallback(_ => Dialog.message(tr("Please restart the app to use your new language setting.")))
    w.end()
    w

  /** Read the language setting before we create the UI. */
  def readLanguagePrefs(): Unit =
    val app = openPrefs()
    try gLanguage = app.getInt("language", 0)
    finally app.close()

  def readPrefs(): Unit =
    val app = openPrefs()
    try
      // (the original first asks FLTK where USER_L preferences would go, then
      // where these are; here both are the temporary folder's file)
      app.filename match
        case Some(path) =>
          println(s"Preferences file will be located at:\n$path")
          println(s"App Preferences file is actually located at:\n$path")
        case None =>
          println("Location of future Preferences file not found.")
          println("Location of app Preferences file not found.")
      app.userdataPath match
        case Some(path) => println(s"Preferences user data directory is located at:\n$path")
        case None       => println("Location of Preferences user data directory not found.")

      wLanguage.value = gLanguage

      val bed = app.group("Bed")
      wAlarm.value = bed.getString("alarm", "8:00").take(78) // a buffer of 79
      wAmPm.value = bed.getInt("ampm", 0)
      wWear.value = bed.getInt("wear", 1)
      val side = bed.getInt("side", 2)
      if side == 1 then wLeft.value = true
      if side == 2 then wRight.value = true
      val tasks = bed.getInt("taskFlags", 0x05)
      if (tasks & 0x01) != 0 then wShower.value = true
      if (tasks & 0x02) != 0 then wShave.value = true
      if (tasks & 0x04) != 0 then wBrush.value = true

      val eat = app.group("Breakfast")
      wDrink.value = eat.getInt("drink", 1)
      wMilk.value = eat.getInt("wMilk", 0) != 0
      wBread.value = eat.getInt("bread", 0)
      wButter.value = eat.getInt("wButter", 1) != 0
      wEggs.value = eat.getInt("nEggs", 2).toString
      wMinutes.value = eat.getDouble("minutes", 3.2)
      wPaper.value = eat.getString("newspaper", gettext("NY Times"))
      val _ = eat.getString("foo", "bar").take(79) // read, not used
    finally app.close()

  /** All the group searches in [[writePrefs]] found what they looked for. */
  var groupsFound = 0

  def writePrefs(): Unit =
    val app = openPrefs()
    try
      app.setInt("language", wLanguage.value)

      val bed = app.group("Bed")
      bed.setString("alarm", wAlarm.value)
      bed.setInt("ampm", wAmPm.value)
      bed.setInt("wear", wWear.value)
      var side = 0
      if wLeft.value then side = 1
      if wRight.value then side = 2
      bed.setInt("side", side)
      var tasks = 0
      if wShower.value then tasks |= 0x01
      if wShave.value then tasks |= 0x02
      if wBrush.value then tasks |= 0x04
      bed.setInt("taskFlags", tasks)

      val eat = app.group("Breakfast")
      eat.setInt("drink", wDrink.value)
      eat.setInt("wMilk", if wMilk.value then 1 else 0)
      eat.setInt("bread", wBread.value)
      eat.setInt("wButter", if wButter.value then 1 else 0)
      eat.setString("nEggs", wEggs.value)
      eat.setDouble("minutes", wMinutes.value)
      eat.setString("newspaper", wPaper.value)
      eat.setString("foo", "bar\nfly\rBackslash: \\ and bell: \u0007 and delete: \u007f\n")
      eat.setString("3", "Test3") // Fl_Preferences::Name(3)

      // sample: create a sub-sub-group
      val eatMore = eat.group("More")
      eatMore.setString("more", "stuff")

      // all the following searches should return 1
      var sum = 0
      def found(b: Boolean): Unit = if b then sum += 1
      found(app.groupExists("Breakfast"))        // find 'eat' relative to 'app'
      found(app.groupExists("Breakfast/More"))   // find 'eat.eatMore' relative to 'app'
      found(app.groupExists("./Breakfast/More")) // find 'eat.eatMore' relative to Preferences
      found(eat.groupExists("More"))             // find 'eatMore' relative to 'eat'
      found(eat.groupExists("./Breakfast/More")) // find 'eat.eatMore' relative to Preferences
      found(eat.groupExists("."))                // find myself ('eat')
      found(eat.groupExists("./"))               // find the topmost group ('app')
      groupsFound = sum
      if sum != 7 then Dialog.message("Assertion failed:\nNot all group entries were found!")
    finally app.close()

  /** What `main` does before running: language, window, settings, show. */
  def start(): Unit =
    readLanguagePrefs()
    myWindow = makeWindow()
    readPrefs()
    myWindow.show()

  def main(args: Array[String]): Unit =
    prefsDir = Files.createTempDirectory("fltk-preferences")
    try
      start()
      App.run()
    finally
      Files.walk(prefsDir).sorted(java.util.Comparator.reverseOrder()).forEach(Files.delete(_))
