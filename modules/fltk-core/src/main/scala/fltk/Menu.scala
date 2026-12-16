package fltk

import fltk.ops.MenuOps

/** Menus (Rust's `MenuExt`): MenuBar, MenuButton, Choice, SysMenuBar.
  * TODO: to be filled in (placeholder so the generated classes compile).
  */
trait MenuExt extends Widget:
  private[fltk] def menuOps: MenuOps
