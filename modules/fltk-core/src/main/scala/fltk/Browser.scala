package fltk

import fltk.ops.BrowserOps

/** Line lists (Rust's `BrowserExt`): Browser, HoldBrowser, SelectBrowser, MultiBrowser, FileBrowser.
  * TODO: to be filled in (placeholder so the generated classes compile).
  */
trait BrowserExt extends Widget:
  private[fltk] def browserOps: BrowserOps
