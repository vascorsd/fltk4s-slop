package upstreambugs

import scala.scalanative.unsafe.*
import scala.scalanative.libc.stdlib
import scala.scalanative.unsigned.*

import fltk.*
import fltk.sys.{Fl_Browser, Fl_Box, Fl_Callback, Fl_Image, Fl_Menu_Bar, Fl_Surface_Device, Fl_Tree, Fl_Widget}
import fltk.sys.{browser as br, draw as dr, fl, frame, image as im, menu as mn, surface as sf, tree as tr}

// Tests showing that upstream bugs and surprising behaviours documented in
// docs/FINDINGS.md are still present in the cfltk/FLTK version we link.
// Each one calls the raw C API directly, asserts the *buggy* behaviour, and
// fails if it is gone, so an upgrade that fixes the bug is noticed (then
// update FINDINGS and drop the workaround). Only bugs that can be shown
// safely in-process are here: the crashing ones (NULL to Fl_draw5 or to
// Fl_choice's third button, Fl_Menu_Item_new overflows, ...) are not.

/** Shared plumbing: a small window so the smoke run has an event loop. */
private def smallWindow(title: String): Unit =
  val win = Window(220, 60, title)
  win.end()
  win.show()
  App.run()

private val noCallback: Fl_Callback = null.asInstanceOf[Fl_Callback]

/** cfltk `Fl_Menu_Bar_set_mode(i, fl)` calls the getter `mode(fl)` instead of
  * `mode(i, fl)`, so it never changes anything (FINDINGS 5.1).
  */
object MenuSetModeNoop extends harness.Example:
  def source = harness.Source.regression(
    "cfltk *_set_mode calls the getter: setting a menu item's mode does nothing",
    harness.Ref("cfltk set_mode calls mode(fl)", harness.Project.Cfltk.url("src/cfl_menu.cpp#L104-L106")),
    harness.Ref("FINDINGS 5.1", "docs/FINDINGS.md#51-fl_menu_x_set_mode-calls-the-getter-cfltk-bug"),
  )
  def run(): Unit = smallWindow("set_mode")
  override def selfTest(): Unit =
    val mb = Zone(mn.Fl_Menu_Bar_new(0, 0, 10, 10, null))
    // Four items, so that mode(2), the index the bug actually reads, exists.
    for n <- List("a", "b", "c", "d") do Zone(mn.Fl_Menu_Bar_add(mb, toCString(n), 0, noCallback, null, 0))
    assert(mn.Fl_Menu_Bar_mode(mb, 0) == 0)
    mn.Fl_Menu_Bar_set_mode(mb, 0, MenuFlag.Toggle.code) // Toggle = 2
    assert(mn.Fl_Menu_Bar_mode(mb, 0) == 0, "set_mode works now: cfltk fixed it, update FINDINGS 5.1")
    mn.Fl_Menu_Bar_delete(mb)

/** cfltk `Fl_Tree_close(path, docallback)` ignores `docallback`: it always
  * calls `close(path, 1)` (FINDINGS 7.3).
  */
object TreeCloseIgnoresDocallback extends harness.Example:
  def source = harness.Source.regression(
    "cfltk Fl_Tree_close always runs the callback",
    harness.Ref("cfltk close(path, 1)", harness.Project.Cfltk.url("src/cfl_tree.cpp#L199-L202")),
  )
  private var calls = 0
  private val cb: Fl_Callback = CFuncPtr2.fromScalaFunction[Ptr[Fl_Widget], Ptr[Byte], Unit]((_, _) => calls += 1)
  def run(): Unit = smallWindow("tree close")
  override def selfTest(): Unit =
    val t = Zone(tr.Fl_Tree_new(0, 0, 100, 100, null))
    Zone(tr.Fl_Tree_add(t, c"a/b"))
    tr.Fl_Tree_set_callback(t, cb, null)
    calls = 0
    tr.Fl_Tree_close(t, c"a", 0) // docallback = 0
    assert(tr.Fl_Tree_is_open(t, c"a") == 0, "not closed")
    assert(calls > 0, "callback not called: cfltk fixed Fl_Tree_close, update FINDINGS 7.3")
    tr.Fl_Tree_delete(t)

/** cfltk `Fl_Tree_item_pathname` copies with `strncpy(dst, src, strlen(src))`:
  * no terminator, and the caller's buffer length is ignored (FINDINGS 2.6).
  */
object TreePathnameUnterminated extends harness.Example:
  def source = harness.Source.regression(
    "cfltk Fl_Tree_item_pathname writes no terminator and ignores the length",
    harness.Ref("cfltk strncpy without terminator", harness.Project.Cfltk.url("src/cfl_tree.cpp#L609-L619")),
  )
  def run(): Unit = smallWindow("pathname")
  override def selfTest(): Unit =
    val t = Zone(tr.Fl_Tree_new(0, 0, 100, 100, null))
    val item = Zone(tr.Fl_Tree_add(t, c"ab/cd"))
    val buf = stdlib.malloc(64).asInstanceOf[Ptr[CChar]]
    try
      for i <- 0 until 64 do buf(i) = 'X'.toByte
      // Say the buffer holds 2 bytes: cfltk still writes the whole path
      // ("ROOT/ab/cd", 10 bytes; the root label is part of it), unterminated.
      assert(tr.Fl_Tree_item_pathname(t, buf, 2, item) == 0)
      val written = (0 until 11).map(i => buf(i).toChar).mkString
      assert(written == "ROOT/ab/cdX", s"got '$written': cfltk fixed item_pathname, update FINDINGS 2.6")
    finally stdlib.free(buf)
    tr.Fl_Tree_delete(t)

/** cfltk `Fl_Surface_Device_pop_current` drops the result of
  * `pop_current()` and always returns NULL (FINDINGS 4.2).
  */
object PopCurrentReturnsNull extends harness.Example:
  def source = harness.Source.regression(
    "cfltk Fl_Surface_Device_pop_current always returns NULL",
    harness.Ref("cfltk pop_current", harness.Project.Cfltk.url("src/cfl_surface.cpp#L28-L32")),
  )
  def run(): Unit = smallWindow("pop_current")
  override def selfTest(): Unit =
    val s = sf.Fl_Image_Surface_new(8, 8, 0)
    sf.Fl_Surface_Device_push_current(s.asInstanceOf[Ptr[Fl_Surface_Device]])
    val popped = sf.Fl_Surface_Device_pop_current()
    assert(popped == null, "pop_current returned the surface: cfltk fixed it, update FINDINGS 4.2")
    sf.Fl_Image_Surface_delete(s)

/** FLTK `Fl_Image::fail()` reports failure for any depth-0 image, so a
  * perfectly good XBM bitmap or tiled image "fails" (FINDINGS 3.3). fltk-rs
  * `XbmImage::load` checks `fail()` and so always errors.
  */
object DepthZeroImagesFail extends harness.Example:
  def source = harness.Source.regression(
    "FLTK fail() is non-zero for valid XBM and tiled images",
    harness.Ref("FLTK Fl_Image::fail", harness.Project.Fltk.url("src/Fl_Image.cxx#L203-L212")),
    harness.Ref("fltk-rs XbmImage::load checks fail()", harness.Project.FltkRs.url("fltk/src/image.rs#L720")),
  )
  def run(): Unit = smallWindow("depth 0")
  override def selfTest(): Unit =
    val xbm = Zone(im.Fl_XBM_Image_new(toCString(harness.Assets("ew.xbm"))))
    assert(im.Fl_XBM_Image_width(xbm) > 0, "ew.xbm did not load")
    assert(im.Fl_XBM_Image_fail(xbm) != 0, "a loaded XBM no longer fails: FLTK changed fail(), update FINDINGS 3.3")
    val tiled = im.Fl_Tiled_Image_new(xbm.asInstanceOf[Ptr[Fl_Image]], 50, 50)
    assert(im.Fl_Tiled_Image_fail(tiled) != 0, "a tiled image no longer fails: update FINDINGS 3.3")
    im.Fl_Tiled_Image_delete(tiled) // its copy of the XBM leaks (FINDINGS 3.4)
    im.Fl_XBM_Image_delete(xbm)

/** FLTK keeps the caller's pointer for widget labels given to constructors
  * and for browser column widths (FINDINGS 2.1, 2.2). A binding that passes
  * a temporary gets a dangling pointer.
  */
object PointersKept extends harness.Example:
  def source = harness.Source.regression(
    "constructor labels and Browser column_widths keep the caller's pointer",
    harness.Ref("cfltk set_column_widths", harness.Project.Cfltk.url("src/cfl_browser.cpp#L124-L126")),
  )
  def run(): Unit = smallWindow("pointers kept")
  override def selfTest(): Unit =
    val label = stdlib.malloc(4).asInstanceOf[CString]
    label(0) = 'a'.toByte; label(1) = 'b'.toByte; label(2) = 'c'.toByte; label(3) = 0.toByte
    val box = frame.Fl_Box_new(0, 0, 10, 10, label)
    label(0) = 'z'.toByte // the box sees the change: it never copied
    assert(fromCString(frame.Fl_Box_label(box)) == "zbc", "constructor labels are copied now: update FINDINGS 2.1")
    frame.Fl_Box_delete(box)
    stdlib.free(label.asInstanceOf[Ptr[Byte]])

    val widths = stdlib.malloc(12).asInstanceOf[Ptr[CInt]]
    widths(0) = 10; widths(1) = 20; widths(2) = 0
    val b = Zone(br.Fl_Browser_new(0, 0, 100, 100, null))
    br.Fl_Browser_set_column_widths(b, widths)
    assert(br.Fl_Browser_column_widths(b) == widths, "column widths are copied now: update FINDINGS 2.2")
    br.Fl_Browser_delete(b)
    stdlib.free(widths.asInstanceOf[Ptr[Byte]])

/** FLTK `Fl::remove_timeout(cb, NULL)` removes every timeout using `cb`,
  * whatever its data (FINDINGS 1.4).
  */
object RemoveTimeoutWildcard extends harness.Example:
  def source = harness.Source.regression(
    "FLTK remove_timeout(cb, NULL) removes all timeouts with cb",
    harness.Ref("FLTK Fl_Timeout::remove_timeout", harness.Project.Fltk.url("src/Fl_Timeout.cxx#L291-L300")),
  )
  private val cb: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction((_: Ptr[Byte]) => ())
  def run(): Unit = smallWindow("remove_timeout")
  override def selfTest(): Unit =
    val d1 = stdlib.malloc(1); val d2 = stdlib.malloc(1)
    fl.Fl_add_timeout(100.0, cb, d1)
    fl.Fl_add_timeout(100.0, cb, d2)
    assert(fl.Fl_has_timeout(cb, d1) != 0 && fl.Fl_has_timeout(cb, d2) != 0)
    fl.Fl_remove_timeout(cb, null)
    assert(fl.Fl_has_timeout(cb, d1) == 0 && fl.Fl_has_timeout(cb, d2) == 0, "NULL is no longer a wildcard: update FINDINGS 1.4")
    stdlib.free(d1); stdlib.free(d2)

/** FLTK's awake ring has 1024 slots, of which 1023 are usable (one stays
  * empty to tell full from empty); `Fl::awake(cb, data)` returns -1 and drops
  * the call when it is full (FINDINGS 1.3).
  */
object AwakeRingLimit extends harness.Example:
  def source = harness.Source.regression(
    "FLTK awake ring: 1023 usable entries, further awakes fail",
    harness.Ref("FLTK AWAKE_RING_SIZE", harness.Project.Fltk.url("src/Fl_lock.cxx#L67")),
  )
  private var ran = 0
  private val cb: CFuncPtr1[Ptr[Byte], Unit] = CFuncPtr1.fromScalaFunction((_: Ptr[Byte]) => ran += 1)
  private var accepted = 0
  def run(): Unit = smallWindow("awake ring")
  override def selfTest(): Unit =
    // On the GUI thread, nothing drains the ring until we return to the loop.
    val results = (1 to 1100).map(_ => fl.Fl_awake_callback(cb, null))
    accepted = results.count(_ == 0)
    assert(results.count(_ != 0) > 0, s"all 1100 awakes accepted: the ring grew, update FINDINGS 1.3")
    assert(accepted == 1023, s"$accepted accepted, not 1023: update FINDINGS 1.3")
  override def finalCheck(): Unit =
    assert(ran == accepted, s"$ran of $accepted accepted awakes ran")

/** On macOS, `fl_read_image(..., alpha)` from an image surface leaves the
  * alpha bytes at 0 instead of the requested value (FINDINGS 3.7).
  */
object ReadImageAlpha extends harness.Example:
  def source = harness.Source.regression(
    "macOS: fl_read_image ignores the alpha argument on RGBA surfaces",
    harness.Ref("FLTK fl_read_image", harness.Project.Fltk.url("src/fl_read_image.cxx")),
  )
  def run(): Unit = smallWindow("read alpha")
  override def selfTest(): Unit =
    val s = sf.Fl_Image_Surface_new(4, 4, 0)
    sf.Fl_Surface_Device_push_current(s.asInstanceOf[Ptr[Fl_Surface_Device]])
    dr.Fl_rectf_with_color(0, 0, 4, 4, 0xff000000.toUInt) // red
    val buf = stdlib.malloc(4 * 4 * 4).asInstanceOf[Ptr[CUnsignedChar]]
    val r = dr.Fl_read_image(buf, 0, 0, 4, 4, 255)
    sf.Fl_Surface_Device_pop_current()
    try
      assert(r != null, "read failed")
      val px = (0 until 4).map(i => buf(i).toInt & 0xff)
      assert(px(0) > 200 && px(1) < 50, s"not red: $px")
      if scala.scalanative.meta.LinktimeInfo.isMac then
        assert(px(3) != 255, s"alpha is ${px(3)} as requested: FLTK fixed it, update FINDINGS 3.7")
      else assert(px(3) == 255, s"alpha is ${px(3)}: on X11 FLTK writes the alpha asked for (FINDINGS 3.7)")
    finally
      stdlib.free(buf.asInstanceOf[Ptr[Byte]])
      sf.Fl_Image_Surface_delete(s)
