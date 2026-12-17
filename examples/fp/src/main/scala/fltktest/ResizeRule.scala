// Ported from FLTK `src/Fl_Group.cxx` (the resize rule of `Fl_Group::resize`, recomputed as a test oracle)
//   https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/src/Fl_Group.cxx
//   Copyright 1998-2024 by Bill Spitzak and others. LGPL-2.0 with the FLTK exceptions: examples/upstream/licenses/FLTK-COPYING.txt
// Translated to Scala mechanically by AI agents. No copyright is claimed on the translation;
// the notices above apply. Anything original in it is CC0-1.0 (LICENSE). See NOTICE.md.
// Copied from examples/upstream/src/main/scala/fltktest/ResizeRule.scala (the fp project doesn't depend on it).
package fltktest

import fltk.*

/** FLTK's group resize rule (`Fl_Group::resize`, FLTK 1.4), recomputed in
  * Scala so the resize examples can check what FLTK did.
  *
  * `snapshot` records a widget tree's layout before any resize. FLTK keeps
  * the same record (`Fl_Group::bounds()`, taken on a group's first resize)
  * and lays children out from it every time, so the layout for any later
  * size depends only on that record: `check` recomputes it for the window's
  * current size and compares every widget.
  *
  * The rule, per edge of each child: an edge at or beyond the resizable's
  * far edge moves by the size change; an edge inside the resizable moves in
  * proportion; an edge before it stays. Without a resizable, children only
  * move with the group. Windows don't move their children.
  */
private[fltktest] object ResizeRule:
  final case class Rect(x: Int, y: Int, w: Int, h: Int):
    def r: Int = x + w
    def b: Int = y + h
    override def toString = s"($x,$y ${w}x$h)"

  final case class Node(widget: Widget, rect: Rect, isWindow: Boolean, resizable: Option[Widget], kids: Seq[Node])

  private def key(w: Widget): Long = w.widgetPtr.toLong
  def rectOf(w: Widget): Rect = Rect(w.x, w.y, w.w, w.h)

  /** Records the layout under `root`. `resizables` gives each group's
    * resizable (`None`: none); groups not in it have FLTK's default, the
    * group itself.
    */
  def snapshot(root: Widget, resizables: Map[Widget, Option[Widget]]): Node =
    val rs = resizables.map((g, r) => key(g) -> r)
    def go(w: Widget): Node =
      val kids  = w.asGroup.fold(Seq.empty[Node])(_.children.map(go))
      val isWin = w.asWindow.isDefined
      Node(w, rectOf(w), isWin, rs.getOrElse(key(w), Some(w)), kids)
    go(root)

  /** Where FLTK puts every widget under `n` when `n` is resized to `to`. */
  def layout(n: Node, to: Rect): List[(Widget, Rect)] =
    val init = if n.isWindow then Rect(0, 0, n.rect.w, n.rect.h) else n.rect
    val kids = n.kids.flatMap { k =>
      val kr = k.rect
      n.resizable match
        case None =>
          val (dx, dy) = if n.isWindow then (0, 0) else (to.x - init.x, to.y - init.y)
          layout(k, Rect(kr.x + dx, kr.y + dy, kr.w, kr.h))
        case Some(r) =>
          val (dx, dy) = if n.isWindow then (0, 0) else (to.x - init.x, to.y - init.y)
          val (dw, dh) = (to.w - init.w, to.h - init.h)
          // the resizable's initial bounds, clipped to the group
          val rr0 = if key(r) == key(n.widget) then init else n.kids.find(c => key(c.widget) == key(r)).fold(init)(_.rect)
          val (rl, rt) = (math.max(init.x, rr0.x), math.max(init.y, rr0.y))
          val (rrr, rb) = (math.min(init.r, rr0.r), math.min(init.b, rr0.b))
          def edge(v: Int, lo: Int, hi: Int, d: Int): Int =
            if v >= hi then v + d else if v > lo then v + d * (v - lo) / (hi - lo) else v
          val l  = edge(kr.x, rl, rrr, dw)
          val rt2 = edge(kr.r, rl, rrr, dw)
          val t  = edge(kr.y, rt, rb, dh)
          val b  = edge(kr.b, rt, rb, dh)
          layout(k, Rect(l + dx, t + dy, rt2 - l, b - t))
    }
    (n.widget -> to) :: kids.toList

  def describe(w: Widget): String =
    val l = w.label
    s"${w.getClass.getSimpleName}${if l == null || l.isEmpty then "" else s" '${l.replace("\n", "\\n")}'"}"

  /** Throws unless every widget under the window `n` is where FLTK's rule
    * puts it for the window's current size.
    */
  def check(n: Node): Unit =
    val win = n.widget
    val bad = layout(n, Rect(0, 0, win.w, win.h)).drop(1).collect {
      case (w, e) if rectOf(w) != e => s"${describe(w)} at ${rectOf(w)}, expected $e"
    }
    assert(bad.isEmpty, s"window ${win.w}x${win.h}: ${bad.size} widget(s) off: ${bad.take(5).mkString("; ")}")

  /** Resizes a shown window and lets the system catch up (the window
    * manager may report the new size asynchronously).
    */
  def resizeWindow(win: Widget, w: Int, h: Int): Unit =
    win.setSize(w, h)
    var n = 0
    while (win.w != w || win.h != h) && n < 100 do
      App.waitFor(0.02)
      n += 1
    assert(win.w == w && win.h == h, s"window is ${win.w}x${win.h}, wanted ${w}x$h")

  /** The usual check: the size `run()` left, a bigger one, and back to the
    * original size, where everything must be exactly where it was built.
    */
  def checkSizes(n: Node, sizes: (Int, Int)*): Unit =
    check(n)
    for (w, h) <- sizes do
      resizeWindow(n.widget, w, h)
      check(n)
