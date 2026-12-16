package rs

import fltk.*

/** fltk-rs examples/menubutton.rs: a right-click popup menu over a frame. */
object MenuButton extends harness.Example:
  def source = "fltk-rs/fltk/examples/menubutton.rs"

  private var menu: fltk.MenuButton = null
  private val picked = collection.mutable.ArrayBuffer.empty[Option[String]]

  def run(): Unit =
    val win = Window().withSize(400, 300)
    val frame = Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
    frame.box = BoxType.BorderFrame
    frame.color = Color.Red
    menu = fltk.MenuButton()
      .sizeOf(frame)
      .centerOf(frame)
      .withType(MenuButtonType.Popup3.code)
    menu.addChoice("1st menu item\t|2nd menu item\t|3rd menu item\t")
    menu.setCallback { m => picked += m.choice; println(m.choice) }
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    // 3 items plus the array terminator
    assert(menu.size == 4, s"size ${menu.size}")
    assert(menu.typeCode == MenuButtonType.Popup3.code)
    // add() takes what follows a tab as the shortcut: the labels lose the "\t"
    assert(menu.text(1).contains("2nd menu item"), s"text(1) = ${menu.text(1)}")
    // what picking the 2nd item does: value set, then the menu's callback
    assert(menu.setValue(1))
    menu.doCallback()
    assert(picked.toList == List(Some("2nd menu item")), s"picked $picked")
    assert(menu.findIndex("3rd menu item") == 2)
