// A recipe from the scala-native-fltk manual (docs/manual/recipes.md). CC0-1.0: copy freely.

package recipes

import fltk.*

/** A few widgets under one of FLTK's schemes (the shapes and shading of boxes)
  * and a light or dark palette (the colours), both chosen while the window is
  * open.
  */
object ThemeSwitcher:
  type Rgb = (Int, Int, Int)

  /** The colours most widgets are drawn with. */
  final case class Palette(background: Rgb, background2: Rgb, foreground: Rgb, selection: Rgb):
    /** Makes these the app's colours and redraws every window. */
    def use(): Unit =
      def set(f: (Int, Int, Int) => Unit, rgb: Rgb): Unit = f.tupled(rgb)
      set(App.setBackground, background)       // windows, buttons, menus
      set(App.setBackground2, background2)     // inside text fields and lists
      set(App.setForeground, foreground)       // labels and text
      set(App.setSelectionColor, selection)    // selected text and items
      App.reloadScheme() // redraws every window (and redoes the plastic scheme's background)

  val darkPalette = Palette((45, 45, 48), (30, 30, 30), (230, 230, 230), (38, 79, 120))

  /** The colours in use now: read them before changing them, to go back later. */
  def currentPalette: Palette =
    Palette(Color.Background.toRgb, Color.Background2.toRgb, Color.Foreground.toRgb, Color.Selection.toRgb)

  def main(args: Array[String]): Unit =
    val light = currentPalette // FLTK's own colours, before anything changes them
    App.setScheme(Scheme.Gtk)

    val window = Window(360, 250, "Themes")
    val scheme = Choice(90, 20, 140, 30, "Scheme")
    val dark   = CheckButton(250, 20, 90, 30, "Dark")
    val name   = Input(90, 70, 250, 30, "Name")
    val volume = HorNiceSlider(90, 120, 250, 25, "Volume")
    val news   = CheckButton(90, 160, 220, 30, "Send me the newsletter")
    ReturnButton(240, 205, 100, 30, "OK")
    window.end()

    name.value = "Ada"
    volume.align = Align.Left
    volume.value = 0.7
    news.setChecked(true)
    scheme.addChoice(Scheme.values.mkString("|")) // Base|Gtk|Gleam|Plastic|Oxy
    scheme.value = Scheme.values.indexOf(App.scheme)

    scheme.setCallback(c => App.setScheme(Scheme.values(c.value)))
    dark.setCallback(d => (if d.isChecked then darkPalette else light).use())

    window.show()
    App.run()
