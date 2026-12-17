package fltk

import scala.scalanative.unsafe.*
import scala.scalanative.unsigned.*

import fltk.sys.{prefs as P, Fl_Preferences}

/** Where a preferences database lives (FLTK's `Fl_Preferences::Root`). */
opaque type PrefsRoot = Int
object PrefsRoot:
  inline def apply(code: Int): PrefsRoot = code
  /** Shared by all users (may not be writable). */
  val System: PrefsRoot = 0
  /** The user's preferences folder. */
  val User: PrefsRoot = 1
  /** Not stored at all. */
  val Memory: PrefsRoot = 2
  /** Flag: numbers are written in the C locale (portable files). */
  val CLocale: PrefsRoot = 0x1000
  /** Flag: FLTK's own preferences (vendor "fltk.org"). */
  val Core: PrefsRoot = 0x0100
  val SystemL: PrefsRoot = System | CLocale
  val UserL: PrefsRoot   = User | CLocale
  extension (r: PrefsRoot)
    inline def code: Int = r
    inline def |(o: PrefsRoot): PrefsRoot = r | o

/** A preferences database or one of its groups (FLTK's `Fl_Preferences`,
  * Rust's `app::Preferences`): typed values under string keys, in nested
  * groups, written to a text file.
  *
  * The file is written when the root is [[close]]d (cfltk has no
  * `flush()`). Closing the root closes its groups too; using a closed
  * object throws. Thread-safe: calls on a database and its groups are
  * serialised (it doesn't touch the GUI).
  *
  * {{{
  * val prefs = Preferences(PrefsRoot.UserL, "example.org", "myapp")
  * val opts  = prefs.group("Options")
  * opts.setInt("winsize", 400)
  * val size  = opts.getInt("winsize", 300)
  * prefs.close()   // writes ~/.../example.org/myapp.prefs
  * }}}
  */
final class Preferences private (private var ptr: Ptr[Fl_Preferences], parent: Preferences | Null):
  private val root: Preferences = if parent == null then this else parent.root
  private var groupsOpen: List[Preferences] = Nil // of a root: every open group below it

  private def p: Ptr[Fl_Preferences] =
    if ptr == null then throw IllegalStateException("Preferences already closed")
    ptr
  private inline def locked[A](inline body: A): A = root.synchronized(body)
  private def ok(c: CChar): Boolean = c != 0

  /** The group `name` of this one (created if needed; `"a/b"` for nested). */
  def group(name: String): Preferences = locked {
    val q = p
    val g = new Preferences(Zone(P.Fl_Preferences_from_parent_group(q, toCString(name))), this)
    root.groupsOpen ::= g
    g
  }
  /** Group number `index` (see [[groupNames]]). */
  def group(index: Int): Preferences = locked {
    val g = new Preferences(P.Fl_Preferences_from_parent_idx(p, index), this)
    root.groupsOpen ::= g
    g
  }
  /** Rust's `new_group`. */
  def newGroup(name: String): Preferences = group(name)

  /** This group's name ("." for the root). */
  def name: Option[String] = locked(str(P.Fl_Preferences_name(p)))
  /** The full path of this group in the database. */
  def path: String = locked(str(P.Fl_Preferences_path(p)).getOrElse(""))
  /** The file it's stored in (may not exist until written). None for memory. */
  def filename: Option[String] = locked {
    val q = p
    Zone {
      val buf = alloc[CChar](4096)
      val r   = P.Fl_Preferences_filename(q, buf, 4096.toUSize)
      if r < 0 || buf(0) == 0 then None else Some(fromCString(buf))
    }
  }
  /** A folder for the application's own data files, next to the preferences. */
  def userdataPath: Option[String] = locked {
    val q = p
    Zone { val buf = alloc[CChar](4096); if ok(P.Fl_Preferences_get_userdata_path(q, buf, 4096)) then Some(fromCString(buf)) else None }
  }

  // --- groups and entries ---
  def groupCount: Int = locked(P.Fl_Preferences_groups(p))
  def groupNames: IndexedSeq[String] = locked((0 until P.Fl_Preferences_groups(p)).flatMap(i => str(P.Fl_Preferences_group(p, i))))
  def groupExists(name: String): Boolean = locked { val q = p; ok(Zone(P.Fl_Preferences_group_exists(q, toCString(name)))) }
  def deleteGroup(name: String): Boolean = locked { val q = p; ok(Zone(P.Fl_Preferences_delete_group(q, toCString(name)))) }
  def deleteAllGroups(): Boolean = locked(ok(P.Fl_Preferences_delete_all_groups(p)))
  def entryCount: Int = locked(P.Fl_Preferences_entries(p))
  def entries: IndexedSeq[String] = locked((0 until P.Fl_Preferences_entries(p)).flatMap(i => str(P.Fl_Preferences_entry(p, i))))
  def entryExists(key: String): Boolean = locked { val q = p; ok(Zone(P.Fl_Preferences_entry_exists(q, toCString(key)))) }
  def deleteEntry(key: String): Boolean = locked { val q = p; ok(Zone(P.Fl_Preferences_delete_entry(q, toCString(key)))) }
  def deleteAllEntries(): Boolean = locked(ok(P.Fl_Preferences_delete_all_entries(p)))
  /** Deletes all entries and groups of this group. */
  def clear(): Boolean = locked(ok(P.Fl_Preferences_clear(p)))

  // --- values (setters return false on failure) ---
  def setInt(key: String, v: Int): Boolean = locked { val q = p; ok(Zone(P.Fl_Preferences_seti(q, toCString(key), v))) }
  def setFloat(key: String, v: Float): Boolean = locked { val q = p; ok(Zone(P.Fl_Preferences_setf(q, toCString(key), v))) }
  def setFloat(key: String, v: Float, precision: Int): Boolean =
    locked { val q = p; ok(Zone(P.Fl_Preferences_setfp(q, toCString(key), v, precision))) }
  def setDouble(key: String, v: Double): Boolean = locked { val q = p; ok(Zone(P.Fl_Preferences_setd(q, toCString(key), v))) }
  def setDouble(key: String, v: Double, precision: Int): Boolean =
    locked { val q = p; ok(Zone(P.Fl_Preferences_setdp(q, toCString(key), v, precision))) }
  def setString(key: String, v: String): Boolean =
    locked { val q = p; ok(Zone(P.Fl_Preferences_sets(q, toCString(key), toCString(v)))) }
  /** Stores raw bytes (hex-encoded in the file). */
  def setBytes(key: String, v: Array[Byte]): Boolean = locked {
    val q = p
    Zone {
      val buf = alloc[Byte](math.max(1, v.length))
      for i <- v.indices do buf(i) = v(i)
      ok(P.Fl_Preferences_setv(q, toCString(key), buf, v.length))
    }
  }

  /** The value, if the entry exists (and parses). */
  def getInt(key: String): Option[Int] = locked {
    val q = p
    Zone { val a = alloc[CInt](1); if ok(P.Fl_Preferences_geti(q, toCString(key), a, 0)) then Some(a(0)) else None }
  }
  def getInt(key: String, default: Int): Int = getInt(key).getOrElse(default)
  def getFloat(key: String): Option[Float] = locked {
    val q = p
    Zone { val a = alloc[CFloat](1); if ok(P.Fl_Preferences_getf(q, toCString(key), a, 0f)) then Some(a(0)) else None }
  }
  def getFloat(key: String, default: Float): Float = getFloat(key).getOrElse(default)
  def getDouble(key: String): Option[Double] = locked {
    val q = p
    Zone { val a = alloc[CDouble](1); if ok(P.Fl_Preferences_getd(q, toCString(key), a, 0.0)) then Some(a(0)) else None }
  }
  def getDouble(key: String, default: Double): Double = getDouble(key).getOrElse(default)
  def getString(key: String): Option[String] = locked {
    val q = p
    Zone {
      val k = toCString(key)
      if !ok(P.Fl_Preferences_entry_exists(q, k)) then None
      else
        val n   = P.Fl_Preferences_size(q, k) + 1
        val buf = alloc[CChar](n)
        if ok(P.Fl_Preferences_gets(q, k, buf, c"", n)) then Some(fromCString(buf)) else None
    }
  }
  def getString(key: String, default: String): String = getString(key).getOrElse(default)
  def getBytes(key: String): Option[Array[Byte]] = locked {
    val q = p
    Zone {
      val k = toCString(key)
      if !ok(P.Fl_Preferences_entry_exists(q, k)) then None
      else
        val max = P.Fl_Preferences_size(q, k)
        val buf = alloc[Byte](math.max(1, max))
        val got = alloc[CInt](1)
        got(0) = max // in: buffer size (the hex text is longer than the bytes); out: bytes read
        if !ok(P.Fl_Preferences_getv2(q, k, buf, null, 0, got)) then None
        else Some(Array.tabulate(math.min(got(0), max))(i => buf(i)))
    }
  }
  /** Size in bytes of a value. */
  def size(key: String): Int = locked { val q = p; Zone(P.Fl_Preferences_size(q, toCString(key))) }

  /** Closes this group, or for the root: closes its groups and writes the
    * file. Idempotent.
    */
  def close(): Unit = locked {
    if ptr != null then
      if root eq this then
        groupsOpen.foreach(_.closeGroup()) // before the root: they point into its nodes
        groupsOpen = Nil
      else root.groupsOpen = root.groupsOpen.filterNot(_ eq this)
      P.Fl_Preferences_delete(ptr)
      ptr = null
  }
  def isClosed: Boolean = locked(ptr == null)
  private def closeGroup(): Unit = if ptr != null then { P.Fl_Preferences_delete(ptr); ptr = null }

  private def str(c: CString): Option[String] = if c == null then None else Some(fromCString(c))

object Preferences:
  /** Opens (or starts) `vendor`/`application`'s database under `root`. */
  def apply(root: PrefsRoot, vendor: String, application: String): Preferences =
    Zone(new Preferences(P.Fl_Preferences_new(root.code, toCString(vendor), toCString(application)), null))
  /** A database in folder `path`: the file is `path/application.prefs` (`vendor` is only written into its header). */
  def fromPath(path: String, vendor: String, application: String): Preferences =
    Zone(new Preferences(P.Fl_Preferences_from_path(toCString(path), toCString(vendor), toCString(application)), null))
  /** Which roots may be read/written (FLTK's `Fl_Preferences::file_access`). */
  def fileAccess: Int = P.Fl_Preferences_file_access().toInt
  def fileAccess_=(flags: Int): Unit = setFileAccess(flags)
  def setFileAccess(flags: Int): Unit = P.Fl_Preferences_set_file_access(flags.toUInt)
