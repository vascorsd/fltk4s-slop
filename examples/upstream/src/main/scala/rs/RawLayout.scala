package rs

import scala.scalanative.unsafe.*

import fltk.*
import fltk.sys.{group as g, Fl_Flex, Fl_Pack}

/** The few Rust `Flex`/`Pack` methods the image/drawing ports use, over raw
  * cfltk calls. (The typed layout API is another area's; these go away once
  * it lands.)
  */
private[rs] object RawLayout:
  private def fp(f: Flex) = f.raw.asInstanceOf[Ptr[Fl_Flex]]

  /** Rust's `Flex::default()`: fltk-rs 1.x makes it a row with a 5 px pad. */
  def flex(): Flex =
    val f = Flex()
    row(f); pad(f, 5)
    f
  /** Rust's `Flex::default_fill()`. */
  def flexFill(): Flex = flex().sizeOfParent()

  def row(f: Flex): f.type    = { g.Fl_Flex_set_type(fp(f), 1); f } // Fl_Flex::HORIZONTAL
  def column(f: Flex): f.type = { g.Fl_Flex_set_type(fp(f), 0); f } // Fl_Flex::VERTICAL
  def fixed(f: Flex, w: Widget, size: Int): Unit = { g.Fl_Flex_set_size(fp(f), w.widgetPtr, size) }
  def margin(f: Flex, m: Int): Unit = { g.Fl_Flex_set_margin(fp(f), m) }
  def pad(f: Flex, p: Int): Unit    = { g.Fl_Flex_set_pad(fp(f), p) }

  /** Rust's `Pack::auto_layout`: children share the pack's length equally. */
  def autoLayout(p: Pack): Unit =
    val n = p.childCount
    if n > 0 then
      val spacing  = g.Fl_Pack_spacing(p.raw.asInstanceOf[Ptr[Fl_Pack]]) * (n - 1)
      val vertical = p.typeCode == 0
      val (cw, ch) = ((p.w - spacing) / n, (p.h - spacing) / n)
      for c <- p.children do
        if vertical then c.setSize(p.w, ch) else c.setSize(cw, p.h)
