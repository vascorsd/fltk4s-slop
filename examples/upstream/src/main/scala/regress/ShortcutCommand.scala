package regress

import fltk.*

/** `Shortcut.Command` and `Shortcut.Control` must be what FLTK itself uses
  * for `FL_COMMAND` and `FL_CONTROL`: on macOS, Meta (the Cmd key) and Ctrl
  * (`command_key` and `control_key` in Fl_Darwin_System_Driver.cxx#L55-L56;
  * the macros call `fl_command_modifier()` and `fl_control_modifier()`,
  * src/Fl_System_Driver.cxx#L40-L50). cfltk doesn't wrap those functions,
  * so this compares with the values in FLTK's source; it used to call them
  * through their C++ symbols, which only cfltk may do. The window only
  * gives the smoke test an event loop.
  */
object ShortcutCommand extends harness.Example:
  def source = harness.Source.regression(
    "Shortcut.Command / Shortcut.Control equal FLTK's FL_COMMAND / FL_CONTROL",
    harness.Ref("fl_command_modifier (FLTK 1.4.5)", harness.Project.Fltk.url("src/Fl_System_Driver.cxx#L40-L50")),
    harness.Ref("the macOS values", harness.Project.Fltk.url("src/drivers/Darwin/Fl_Darwin_System_Driver.cxx#L55-L56")),
  )

  def run(): Unit =
    val w = Window(200, 60, "Shortcut.Command")
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    // FL_META and FL_CTRL in FL/Enumerations.H
    assert(Shortcut.Meta.code == 0x00400000 && Shortcut.Ctrl.code == 0x00040000, "Meta/Ctrl changed")
    if scala.scalanative.meta.LinktimeInfo.isMac then
      assert(Shortcut.Command == Shortcut.Meta, s"Shortcut.Command is ${Shortcut.Command.name}, FLTK uses Meta on macOS")
      assert(Shortcut.Control == Shortcut.Ctrl, s"Shortcut.Control is ${Shortcut.Control.name}, FLTK uses Ctrl on macOS")
