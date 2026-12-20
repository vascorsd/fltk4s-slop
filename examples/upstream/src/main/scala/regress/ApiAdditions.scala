package regress

import fltk.*

/** Small typed additions asked for while writing the recipes:
  *
  *  - `Valuator.step = s`, FLTK's `step(double)`: stored as a fraction
  *    A / 10^n, so a step of 0.1 rounds to exact tenths. (cfltk binds only
  *    `step(a, b)`; `setStep(0.1)` stores A = 0.1, B = 1 and rounds through
  *    a division by 0.1.)
  *  - `MenuButton.popupType`, instead of writing the type code.
  *  - `Tile.sizeRangeByIndex/ByChild` with FLTK's default maximum.
  */
object ApiAdditions extends harness.Example:
  def source = harness.Source.regression(
    "Valuator.step_=, MenuButton.popupType, Tile size range defaults",
    harness.Ref("Fl_Valuator::step(double)", harness.Project.Fltk.url("src/Fl_Valuator.cxx")),
    harness.Ref("Fl_Menu_Button::handle and draw", harness.Project.Fltk.url("src/Fl_Menu_Button.cxx")),
  )

  private var slider: HorValueSlider = null
  private var menu: MenuButton       = null
  private var tile: Tile             = null

  def run(): Unit =
    val win = Window(320, 160, "api additions")
    slider = HorValueSlider(10, 10, 300, 25)
    menu = MenuButton(10, 45, 300, 25, "menu")
    menu.add("one")(_ => ())
    tile = Tile(10, 80, 300, 70)
    Frame(10, 80, 150, 70, "left").box = BoxType.DownBox
    Frame(160, 80, 150, 70, "right").box = BoxType.DownBox
    tile.end()
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    slider.setRange(0, 10)
    slider.step = 0.1
    assert(slider.step == 0.1, s"step ${slider.step}")
    // 0.1 + 0.2 is 0.30000000000000004; FLTK's fraction 1/10 rounds it to 0.3 exactly
    assert(slider.round(0.1 + 0.2) == 0.3, s"round ${slider.round(0.1 + 0.2)}")
    // what step_= avoids: A = 0.1, B = 1 rounds through a division by 0.1
    slider.setStep(0.1)
    assert(slider.round(0.1 + 0.2) != 0.3, "setStep(0.1) rounded exactly: the test no longer shows the difference")
    slider.step = 5
    assert(slider.step == 5.0 && slider.round(7.4) == 5.0 && slider.round(7.6) == 10.0, s"step 5: ${slider.step}")
    slider.step = -0.25 // FLTK takes the absolute value
    assert(slider.step == 0.25, s"step ${slider.step}")

    assert(menu.popupType == MenuButtonType(0), s"a new menu button is a normal one: ${menu.popupType}")
    menu.popupType = MenuButtonType.Popup3
    assert(menu.popupType == MenuButtonType.Popup3 && menu.typeCode == 4, s"type ${menu.typeCode}")
    menu.popupType = MenuButtonType(0)

    // With a 140 px minimum, the border can't be dragged further than 150 px in.
    for i <- 0 until 2 do tile.sizeRangeByIndex(i, 140, 30)
    tile.moveIntersection(160, 100, 40, 100)
    val left = tile.child(0).get
    assert(left.w == 140, s"left pane ${left.w} wide")
