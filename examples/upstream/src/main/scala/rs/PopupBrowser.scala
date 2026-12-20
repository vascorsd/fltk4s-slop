// Ported from fltk-rs `fltk/examples/popup_browser.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/popup_browser.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import scala.scalanative.libc.stdlib
import scala.scalanative.unsigned.*

import fltk.*

/** fltk-rs examples/popup_browser.rs: a HoldBrowser with columns and a
  * right-click popup menu.
  */
object PopupBrowser extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/popup_browser.rs")

  private val widths = Seq(50, 50, 50, 70, 70, 40, 40, 70, 70, 50)
  private var b: HoldBrowser = null
  private var menu: MenuItem = null
  private var handled        = 0 // callbacks run

  def run(): Unit =
    App.setScheme(Scheme.Gtk)
    App.setBackground(211, 211, 211)

    val win = Window().withSize(900, 300)
    b = HoldBrowser().withSize(900 - 10, 300 - 10).centerOf(win)

    b.columnWidths = widths
    b.columnChar = '\t'
    b.add("USER\tPID\t%CPU\t%MEM\tVSZ\tRSS\tTTY\tSTAT\tSTART\tTIME\tCOMMAND")
    b.add("root\t2888\t0.0\t0.0\t1352\t0\ttty3\tSW\tAug15\t0:00\t@b@f/sbin/mingetty tty3")
    b.add("erco\t2889\t0.0\t13.0\t221352\t0\ttty3\tR\tAug15\t1:34\t@b@f/usr/local/bin/render a35 0004")
    b.add("uucp\t2892\t0.0\t0.0\t1352\t0\tttyS0\tSW\tAug15\t0:00\t@b@f/sbin/agetty -h 19200 ttyS0 vt100")
    b.add("root\t13115\t0.0\t0.0\t1352\t0\ttty2\tSW\tAug30\t0:00\t@b@f/sbin/mingetty tty2")
    b.add("root\t13464\t0.0\t0.0\t1352\t0\ttty1\tSW\tAug30\t0:00\t@b@f/sbin/mingetty tty1 --noclear")

    menu = MenuItem("1st menu item\t", "2nd menu item\t", "3rd menu item\t")
    b.select(2)

    b.setCallback { _ =>
      handled += 1
      if App.eventButton == 3 then // right button
        val (x, y) = App.eventCoords
        menu.popup(x, y) match
          case None    => println("No value was chosen!")
          case Some(i) => println(i.label.getOrElse(""))
    }

    win.makeResizable(true)
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(b.size == 6, s"size ${b.size}")
    assert(b.value == 2 && b.selected(2), s"value ${b.value}")
    assert(b.columnWidths == widths, s"widths ${b.columnWidths}")
    assert(b.columnChar == '\t' && b.formatChar == '@')
    assert(b.selectedText.exists(_.startsWith("root\t2888")), s"selected ${b.selectedText}")
    assert(menu.label.contains("1st menu item\t"), s"label ${menu.label}")
    b.doCallback() // not a right click: no popup
    assert(handled == 1, s"$handled callbacks handled")
