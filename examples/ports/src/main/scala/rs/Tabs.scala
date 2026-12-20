// Ported from fltk-rs `fltk/examples/tabs.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/tabs.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/tabs.rs: a widget gallery in a Tabs, laid out with Flex
  * and `Tabs.autoLayout`.
  */
object Tabs:
  private def drawGallery(): Unit =
    val tab = fltk.Tabs.defaultFill()

    val grp1 = fltk.Flex.defaultFill().withLabel("Tab1\t\t").row()
    val col = fltk.Flex().column()
    grp1.fixed(col, 160)
    col.setPad(10)
    col.setMargin(10)
    Button().withLabel("Button")
    RoundButton().withLabel("Round")
    CheckButton().withLabel("Check")
    LightButton().withLabel("Light")
    val menu = MenuButton().withLabel("Menu")
    menu.addChoice("Hello|World|From|Rust")
    ReturnButton().withLabel("Return")
    val chce = Choice()
    chce.addChoice("Hello")
    Input()
    val out = Output()
    out.value = "output"
    col.end()
    grp1.end()

    val grp2 = fltk.Flex.defaultFill().withLabel("Tab2\t\t").row()
    grp2.end()
    tab.end()
    tab.autoLayout()

  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    App.background(221, 221, 221)
    val wind = Window().withSize(500, 450).withLabel("Tabs")
    wind.centerScreen()
    drawGallery()
    wind.makeResizable(true)
    wind.end()
    wind.show()
    App.run()
