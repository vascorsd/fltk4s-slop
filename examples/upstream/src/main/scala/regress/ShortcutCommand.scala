package regress

import scala.scalanative.unsafe.*

import fltk.*

/** FLTK's own `fl_command_modifier()` / `fl_control_modifier()` (C++ functions
  * behind the `FL_COMMAND` / `FL_CONTROL` macros; cfltk doesn't wrap them).
  */
@extern
private object ShortcutCommandFltk:
  @name("_Z19fl_command_modifierv") def fl_command_modifier(): CInt = extern
  @name("_Z19fl_control_modifierv") def fl_control_modifier(): CInt = extern

/** `Shortcut.Command` and `Shortcut.Control` must be what FLTK itself uses
  * for `FL_COMMAND` and `FL_CONTROL` (Cmd and Ctrl on macOS). Checked against
  * FLTK's functions (the window only gives the smoke test an event loop).
  */
object ShortcutCommand extends harness.Example:
  def source = harness.Source.regression(
    "Shortcut.Command / Shortcut.Control equal FLTK's FL_COMMAND / FL_CONTROL",
    harness.Ref("fl_command_modifier (FLTK 1.4.5)", harness.Project.Fltk.url("src/Fl_System_Driver.cxx")),
    harness.Ref("the macOS values", harness.Project.Fltk.url("src/drivers/Darwin/Fl_Darwin_System_Driver.cxx")),
  )

  def run(): Unit =
    val w = Window(200, 60, "Shortcut.Command")
    w.end()
    w.show()
    App.run()

  override def selfTest(): Unit =
    val cmd  = ShortcutCommandFltk.fl_command_modifier()
    val ctrl = ShortcutCommandFltk.fl_control_modifier()
    if Shortcut.Command.code != cmd then throw AssertionError(s"Shortcut.Command ${Shortcut.Command.code}, FLTK $cmd")
    if Shortcut.Control.code != ctrl then throw AssertionError(s"Shortcut.Control ${Shortcut.Control.code}, FLTK $ctrl")
    if scala.scalanative.meta.LinktimeInfo.isMac then
      if cmd != Shortcut.Meta.code then throw AssertionError(s"FL_COMMAND on macOS is $cmd, expected Meta")
    println(s"FL_COMMAND = $cmd (${Shortcut(cmd).name}), FL_CONTROL = $ctrl (${Shortcut(ctrl).name})")
