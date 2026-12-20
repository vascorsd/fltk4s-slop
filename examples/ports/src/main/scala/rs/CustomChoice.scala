// Ported from fltk-rs `fltk/examples/custom_choice.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/custom_choice.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/ports/licenses/fltk-rs-MIT.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.

package rs

import fltk.*

/** fltk-rs examples/custom_choice.rs: a choice widget made of a frame and a
  * button that opens a popup window of buttons (run with a nested event
  * loop).
  *
  * Deviation: closing the popup without a pick (it closes when it loses
  * focus) keeps the current choice; upstream set the frame's label to "".
  */
object CustomChoice:
  final class PopupButton(label: String) extends WidgetWrapper[Button]:
    val widget: Button = Button().withLabel(label)
    widget.box = BoxType.FlatBox
    widget.color = Color.White
    widget.handle { (b, ev) =>
      ev match
        case Event.Enter =>
          b.color = Color.Blue
          b.topWindow.foreach(_.redraw())
          true
        case Event.Leave =>
          b.color = Color.White
          b.topWindow.foreach(_.redraw())
          true
        case _ => false
    }

  final class MyPopup(choices: Seq[String]):
    private var value = ""
    private var idx   = 0
    val win: Window   = Window().withSize(120, choices.length * 25)
    win.color = Color.White
    win.box = BoxType.BorderBox
    private val pack = Pack(1, 1, win.w - 2, win.h - 2)
    win.border = false
    win.end()
    for (choice, i) <- choices.zipWithIndex do
      val but = PopupButton(choice).widget
      but.visibleFocus = false
      but.setCallback { b =>
        value = b.label
        idx = i
        win.hide()
      }
      pack.add(but)
    pack.autoLayout()

    def popup(x: Int, y: Int): (String, Int) =
      win.show()
      win.handle { (w, ev) =>
        ev match
          case Event.Unfocus => w.hide(); true
          case _             => false
      }
      win.forcePosition(true)
      win.setPos(x, y)
      while win.shown do App.waitFor(1e6) // a nested event loop, like Rust's app::wait()
      (value, idx)

  final class MyChoice(x: Int, y: Int, w: Int, h: Int, label: String = "") extends WidgetWrapper[Group]:
    val widget: Group = Group(x, y, w, h, label).withAlign(Align.Left)
    val frame         = Frame(x, y, w - w / 4, h)
    frame.box = BoxType.DownBox
    frame.color = Color.Background2
    val button = Button(x + w - w / 4, y, w / 4, h, "@2>")
    button.visibleFocus = false
    widget.end()
    private var choices: Seq[String] = Nil
    button.setCallback { b =>
      val btnWin = b.window.get
      val menu   = MyPopup(choices)
      val (s, _) = menu.popup(b.x + btnWin.x - frame.w, b.y + btnWin.y + b.h)
      menu.win.delete()
      if s.nonEmpty then frame.label = s // "": closed without a pick (upstream cleared the label)
    }

    def addChoices(cs: Seq[String]): Unit = choices = cs
    def setCurrentChoice(idx: Int): Unit  = frame.label = choices(idx)
    def choice: String                    = frame.label
    def value: Int                        = choices.indexOf(choice)

  def main(args: Array[String]): Unit =
    val win = Window().withSize(400, 300)
    val choice = MyChoice(160, 200, 100, 30)
    choice.addChoices(Seq("choice1", "choice2", "choice3"))
    choice.setCurrentChoice(1)
    choice.button.box = BoxType.BorderBox
    choice.frame.box = BoxType.BorderBox
    win.end()
    win.show()
    App.run()
