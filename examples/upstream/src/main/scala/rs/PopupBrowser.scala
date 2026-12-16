package rs

import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.*
import fltk.sys.{menu as sysMenu, Fl_Menu_Item}

/** fltk-rs examples/popup_browser.rs: a HoldBrowser with columns and a
  * right-click popup menu.
  *
  * The menu API isn't in fltk-core yet, so the popup uses the raw cfltk
  * `Fl_Menu_Item` calls. `Fl_Menu_Item_new` keeps the label pointers: they're
  * allocated once and live as long as the program.
  */
object PopupBrowser extends harness.Example:
  def source = "fltk-rs/fltk/examples/popup_browser.rs"

  private val widths = Seq(50, 50, 50, 70, 70, 40, 40, 70, 70, 50)
  private var b: HoldBrowser = null
  private var menu: Ptr[Fl_Menu_Item] = null

  private def menuItems(labels: Seq[String]): Ptr[Fl_Menu_Item] =
    val arr = stdlib.malloc(sizeof[CString] * labels.size.toUSize).asInstanceOf[Ptr[CString]]
    labels.zipWithIndex.foreach { (l, i) =>
      val bytes = l.getBytes("UTF-8")
      val c     = stdlib.malloc((bytes.length + 1).toUSize)
      bytes.indices.foreach(k => c(k) = bytes(k))
      c(bytes.length) = 0.toByte
      arr(i) = c
    }
    sysMenu.Fl_Menu_Item_new(arr, labels.size)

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

    menu = menuItems(Seq("1st menu item\t", "2nd menu item\t", "3rd menu item\t"))
    b.select(2)

    b.setCallback { _ =>
      if App.eventButton == 3 then // right button
        val (x, y) = App.eventCoords
        val picked = sysMenu.Fl_Menu_Item_popup(menu, x, y)
        if picked == null then println("No value was chosen!")
        else println(fromCString(sysMenu.Fl_Menu_Item_label(picked)))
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
    assert(fromCString(sysMenu.Fl_Menu_Item_label(menu)) == "1st menu item\t")
    b.doCallback() // not a right click: no popup
