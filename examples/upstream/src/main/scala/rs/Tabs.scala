// Ported from fltk-rs `fltk/examples/tabs.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tabs.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/tabs.rs: a widget gallery in a Tabs, laid out with Flex
  * and `Tabs.autoLayout`.
  */
object Tabs extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/tabs.rs")

  private var tab: fltk.Tabs  = null
  private var grp1: fltk.Flex = null
  private var grp2: fltk.Flex = null
  private var col: fltk.Flex  = null
  private var menu: MenuButton = null

  private def drawGallery(): Unit =
    tab = fltk.Tabs.defaultFill()

    grp1 = fltk.Flex.defaultFill().withLabel("Tab1\t\t").row()
    col = fltk.Flex().column()
    grp1.fixed(col, 160)
    col.setPad(10)
    col.setMargin(10)
    Button().withLabel("Button")
    RoundButton().withLabel("Round")
    CheckButton().withLabel("Check")
    LightButton().withLabel("Light")
    menu = MenuButton().withLabel("Menu")
    menu.addChoice("Hello|World|From|Rust")
    ReturnButton().withLabel("Return")
    val chce = Choice()
    chce.addChoice("Hello")
    Input()
    val out = Output()
    out.value = "output"
    col.end()
    grp1.end()

    grp2 = fltk.Flex.defaultFill().withLabel("Tab2\t\t").row()
    grp2.end()
    tab.end()
    tab.autoLayout()

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    App.background(221, 221, 221)
    val wind = Window().withSize(500, 450).withLabel("Tabs")
    wind.centerScreen()
    drawGallery()
    wind.makeResizable(true)
    wind.end()
    wind.show()
    App.run()

  override def selfTest(): Unit =
    assert(tab.value.contains(grp1), "first tab not selected")
    assert(grp1.y == 30 && grp1.h == 420 && grp2.h == 420, s"tab groups at y=${grp1.y} h=${grp1.h}/${grp2.h}")
    assert(col.w == 160 && col.childCount == 9, s"column w=${col.w} children=${col.childCount}")
    assert(menu.size == 5, "menu items (4 + terminator)")
    tab.value = grp2
    assert(tab.value.contains(grp2) && grp2.visible && !grp1.visible, "switching tabs")
    // Resizing the window re-runs the auto layout.
    tab.topWindow.get.resize(tab.topWindow.get.x, tab.topWindow.get.y, 600, 500)
    assert(grp2.h == 470 && grp2.w == 600, s"after resize ${grp2.w}x${grp2.h}")
