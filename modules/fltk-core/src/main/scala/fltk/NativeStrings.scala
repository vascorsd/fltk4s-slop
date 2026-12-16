package fltk

import java.nio.charset.StandardCharsets.UTF_8
import scala.scalanative.libc.stdlib
import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

/** C strings that must outlive a call: for the few C functions that keep the
  * pointer instead of copying it (menu item labels, macOS app-menu texts...).
  * GUI thread only.
  */
private[fltk] object NativeStrings:
  /** A `malloc`ed NUL-terminated UTF-8 copy of `s`. FLTK may `free()` it
    * itself (menu labels of menus built with `add`), so it must come from
    * malloc.
    */
  def strdup(s: String): CString =
    val bytes = s.getBytes(UTF_8)
    val c     = stdlib.malloc((bytes.length + 1).toCSize).asInstanceOf[CString]
    if c == null then throw OutOfMemoryError("malloc")
    var i = 0
    while i < bytes.length do { c(i) = bytes(i); i += 1 }
    c(bytes.length) = 0.toByte
    c

  def free(c: CString): Unit = if c != null then stdlib.free(c.asInstanceOf[Ptr[Byte]])

  /** Copies a C string FLTK `malloc`ed for us and frees it (cfltk's
    * `Fl_free_str`). None for null.
    */
  def takeMalloced(c: CString): Option[String] =
    if c == null then None
    else
      val s = fromCString(c)
      fltk.sys.term.Fl_free_str(c)
      Some(s)

  /** Copies a borrowed C string right away. None for null. */
  def borrowed(c: CString): Option[String] = if c == null then None else Some(fromCString(c))

  /** Bytes [0, len) of a C buffer as UTF-8 (lenient). */
  def fromBytes(c: CString, len: Int): String =
    if c == null || len <= 0 then ""
    else
      val a = new Array[Byte](len)
      var i = 0
      while i < len do { a(i) = c(i); i += 1 }
      new String(a, UTF_8)
