package fltk

import fltk.ops.TableOps

/** Cell grids (Rust's `TableExt`): Table, TableRow.
  * TODO: to be filled in (placeholder so the generated classes compile).
  */
trait TableExt extends GroupExt:
  private[fltk] def tableOps: TableOps
