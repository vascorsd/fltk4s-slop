package learn.recipes

import fltk.*
import harness.Find

/** Schemes and a dark palette, switched while the window is open. Each scheme
  * sets its own scrollbar width (`Fl::reload_scheme`, src/Fl_get_system_colors.cxx:
  * 16 px for base and plastic, 15 for the others), which shows the scheme was
  * really loaded. FLTK's default colours are in src/fl_cmap.h (foreground 0:
  * black, background2 7: white, selection 15: navy, background 49: #c0c0c0);
  * `Fl::background` rebuilds the gray ramp so that it ends on the colour
  * asked for, give or take rounding.
  */
object ThemeSwitcher extends harness.Example:
  def source = harness.Source.recipe(
    "recipes/ThemeSwitcher.scala",
    "I want a more modern look, or a dark theme",
    harness.Ref("TkDocs: styles and themes", "https://tkdocs.com/tutorial/styles.html"),
    harness.Ref("fltk-rs book: style", "https://fltk-rs.github.io/fltk-book/"),
  )
  def run(): Unit = _root_.recipes.ThemeSwitcher.main(Array.empty)

  override def selfTest(): Unit =
    val scheme = Find.labelled[Choice]("Scheme")
    val dark   = Find.labelled[CheckButton]("Dark")
    assert(App.scheme == Scheme.Gtk && scheme.choice.contains("Gtk"), s"${App.scheme}, choice ${scheme.choice}")

    for (s, i) <- Scheme.values.zipWithIndex do
      scheme.value = i
      scheme.doCallback()
      assert(App.scheme == s, s"picked $s, scheme is ${App.scheme}")
      val bar = if s == Scheme.Base || s == Scheme.Plastic then 16 else 15
      assert(App.scrollbarSize == bar, s"$s: scrollbars ${App.scrollbarSize} px")

    def near(c: Color, want: (Int, Int, Int)): Boolean =
      val (r, g, b) = c.toRgb
      (r - want._1).abs <= 1 && (g - want._2).abs <= 1 && (b - want._3).abs <= 1
    def lightColours(): Unit =
      assert(Color.Foreground.toRgb == (0, 0, 0) && Color.Background2.toRgb == (255, 255, 255), "foreground/background2")
      assert(Color.Selection.toRgb == (0, 0, 128) && near(Color.Background, (192, 192, 192)), s"background ${Color.Background.toRgb}")
    lightColours()
    dark.setChecked(true)
    dark.doCallback()
    assert(Color.Foreground.toRgb == (230, 230, 230) && Color.Background2.toRgb == (30, 30, 30), "dark foreground/background2")
    assert(Color.Selection.toRgb == (38, 79, 120) && near(Color.Background, (45, 45, 48)), s"dark background ${Color.Background.toRgb}")
    dark.setChecked(false)
    dark.doCallback()
    lightColours() // back to what it was

    // The screenshot: the gtk+ scheme, dark.
    scheme.value = Scheme.values.indexOf(Scheme.Gtk)
    scheme.doCallback()
    dark.setChecked(true)
    dark.doCallback()
    assert(App.scheme == Scheme.Gtk && Color.Foreground.toRgb == (230, 230, 230), "final state")
