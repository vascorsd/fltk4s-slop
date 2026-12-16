package rs

import fltk.*

/** fltk-rs examples/custom_popup.rs: a popup menu made of a borderless
  * modal window of buttons, run with a nested event loop. Pack's
  * `auto_layout` goes through [[RawLayout]].
  */
object CustomPopup extends harness.Example:
  def source = "fltk-rs/fltk/examples/custom_popup.rs"

  final class PopupButton(label: String) extends WidgetWrapper[Button]:
    val widget: Button = Button().withLabel(label)
    widget.box = BoxType.FlatBox
    widget.handle { (b, ev) =>
      ev match
        case Event.Enter =>
          b.color = Color.Blue
          b.topWindow.foreach(_.redraw())
          true
        case Event.Leave =>
          b.color = Color.Background
          b.topWindow.foreach(_.redraw())
          true
        case _ => false
    }

  final class MyPopup(choices: Seq[String]):
    private var value = ""
    val win: Window   = Window().withSize(120, choices.length * 25)
    private val pack  = Pack().sizeOfParent()
    pack.box = BoxType.ThinUpFrame
    pack.color = Color.Black
    win.border = false
    win.makeModal(true)
    win.end()
    val buttons: Seq[Button] = for choice <- choices yield
      val but = PopupButton(choice).widget
      but.visibleFocus = false
      but.setCallback { b =>
        value = b.label
        win.hide()
      }
      pack.add(but)
      but
    RawLayout.autoLayout(pack)

    def popup(x: Int, y: Int): String =
      win.show()
      win.setPos(x, y)
      win.redraw()
      while win.shown do App.waitFor(1e6) // a nested event loop, like Rust's app::wait()
      value

  private var frame: Frame   = null
  private var menu: MyPopup  = null

  def run(): Unit =
    val win = Window().withSize(400, 300)
    frame = Frame().withSize(200, 100).withLabel("Right click me!").centerOfParent()
    frame.box = BoxType.BorderFrame
    frame.color = Color.Red
    win.end()
    win.show()
    menu = MyPopup(Seq("1st item", "2nd item", frame.box.name))
    frame.handle { (_, ev) =>
      ev match
        case Event.Push if App.eventButton == 3 => // the right button
          println(menu.popup(App.eventXRoot, App.eventYRoot))
          true
        case _ => false
    }
    App.run()

  override def selfTest(): Unit =
    // pick the 3rd item from a timer while the nested loop runs
    App.addTimeout(0.05)(_ => menu.buttons(2).doCallback())
    val v = menu.popup(100, 100)
    assert(v == "BorderFrame", s"popup returned '$v'")
    assert(!menu.win.shown, "popup still shown")
    assert(menu.buttons.forall(b => b.h == 25), s"button heights ${menu.buttons.map(_.h)}")
