// Ported from fltk-rs `fltk/examples/custom_choice.rs`
//   https://github.com/fltk-rs/fltk-rs/blob/fbc13b491ac5a4d2030cefde61d6659f714cedc4/fltk/examples/custom_choice.rs
//   Copyright (c) 2021 The fltk-rs Authors. MIT: examples/upstream/licenses/fltk-rs-MIT.txt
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
object CustomChoice extends harness.Example:
  def source = harness.Source.fltkRs("fltk/examples/custom_choice.rs")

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
    val buttons: Seq[Button] = for (choice, i) <- choices.zipWithIndex yield
      val but = PopupButton(choice).widget
      but.visibleFocus = false
      but.setCallback { b =>
        value = b.label
        idx = i
        win.hide()
      }
      pack.add(but)
      but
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
    /** The popup currently open, if any (for tests). */
    var openPopup: Option[MyPopup] = None
    button.setCallback { b =>
      val btnWin = b.window.get
      val menu   = MyPopup(choices)
      openPopup = Some(menu)
      val (s, _) = menu.popup(b.x + btnWin.x - frame.w, b.y + btnWin.y + b.h)
      openPopup = None
      menu.win.delete()
      if s.nonEmpty then frame.label = s // "": closed without a pick (upstream cleared the label)
    }

    def addChoices(cs: Seq[String]): Unit = choices = cs
    def setCurrentChoice(idx: Int): Unit  = frame.label = choices(idx)
    def choice: String                    = frame.label
    def value: Int                        = choices.indexOf(choice)

  private var choice: MyChoice = null

  def run(): Unit =
    val win = Window().withSize(400, 300)
    choice = MyChoice(160, 200, 100, 30)
    choice.addChoices(Seq("choice1", "choice2", "choice3"))
    choice.setCurrentChoice(1)
    choice.button.box = BoxType.BorderBox
    choice.frame.box = BoxType.BorderBox
    win.end()
    win.show()
    App.run()

  override def selfTest(): Unit =
    assert(choice.choice == "choice2" && choice.value == 1, s"initial ${choice.choice} / ${choice.value}")
    // open the popup and pick the 3rd entry from a timer while its loop runs
    def pick(): Unit =
      App.addTimeout(0.05)(_ => choice.openPopup.foreach(_.buttons(2).doCallback()))
      choice.button.doCallback()
    // closing the popup without a pick (it closes itself when it loses
    // focus) keeps the current choice
    App.addTimeout(0.05)(_ => choice.openPopup.foreach(_.win.hide()))
    choice.button.doCallback()
    assert(choice.choice == "choice2" && choice.value == 1, s"after dismissing: ${choice.choice} / ${choice.value}")
    pick()
    // If something else took focus before the timer fired (another app, a
    // loaded machine), the popup closed without a pick: try once more.
    if choice.value != 2 then pick()
    assert(choice.choice == "choice3" && choice.value == 2, s"after picking: ${choice.choice} / ${choice.value}")
