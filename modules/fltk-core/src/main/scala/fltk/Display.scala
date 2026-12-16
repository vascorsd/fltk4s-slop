package fltk

import fltk.ops.DisplayOps

/** Text views (Rust's `DisplayExt`): TextDisplay, TextEditor, SimpleTerminal.
  * TODO: to be filled in (placeholder so the generated classes compile).
  */
trait DisplayExt extends Widget:
  private[fltk] def displayOps: DisplayOps
