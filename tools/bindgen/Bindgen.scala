//> using scala 3.10.1
//> using jvm 25

// Generates the Scala Native `fltk-sys` layer from the cfltk C headers.
// The Scala equivalent of fltk-sys' bind.sh (which runs Rust's bindgen).
//
//   scala-cli run tools/bindgen -- <cfltk include dir> <sys output dir> [<fltk-core source dir>]
//
// How: `clang -E` expands cfltk's macros (WIDGET_DECLARE(Fl_Box) & co) into
// plain C prototypes; each prototype becomes an `@extern` method, one Scala
// object per header (named like the fltk-sys Rust modules). Declarations
// using C types we can't map are listed as comments, not silently dropped.
//
// With a third argument it also writes, into fltk-core:
//  - ops/ops.scala (genOps): one Scala trait per cfltk macro family
//    (WIDGET_DECLARE, GROUP_DECLARE, ...) and one object per C++ type
//    implementing the families that type was declared with, forwarding to
//    that type's own functions;
//  - enums.scala (Enums.scala): FLTK's constants as lossless opaque types,
//    values computed by the C compiler and checked against FLTK's headers.

import java.nio.file.{Files, Path}
import scala.collection.mutable
import scala.jdk.CollectionConverters.*
import scala.sys.process.*

object Bindgen:

  /** cfl_<x>.h -> Scala object name. Default: <x>. */
  val moduleNames = Map("cfl" -> "fl", "cfl_box" -> "frame")

  /** Functions that can run an event loop (possibly nested, e.g. modal
    * dialogs) for an unbounded time. Marked `@blocking` so the Scala Native GC
    * doesn't wait for this thread to reach a safepoint (it would freeze the
    * whole app otherwise; see examples/stress).
    */
  val blocking = Set(
    "Fl_run", "Fl_wait", "Fl_wait_for",
    "Fl_message", "Fl_message2", "Fl_alert", "Fl_alert2",
    "Fl_choice", "Fl_choice_n", "Fl_choice2", "Fl_choice2_n",
    "Fl_input", "Fl_input2", "Fl_password", "Fl_password2",
    "Fl_dir_chooser", "Fl_file_chooser", "Fl_color_chooser", "Fl_show_colormap",
    "Fl_Native_File_Chooser_show", "Fl_Printer_begin_job",
    // FLTK's global lock. Worker threads must take it before calling FLTK
    // (lock; ...; awake; unlock), and wait while the GUI thread holds it. If
    // the GC stops the world meanwhile, a non-@blocking wait would never reach
    // a safepoint: deadlock. Nearly every cfltk function also takes the lock
    // internally (LOCK(...) in cfltk/src), but the lock is recursive, so with
    // the outer Fl_lock held those inner calls never wait.
    "Fl_lock", "Fl_mutex_lock"
  )
  def isBlocking(name: String) =
    blocking(name) || name == "Fl_dnd" // drag & drop: modal loop on X11/Windows
    || name.endsWith("_wait_for_expose")
    || name.endsWith("_popup") || name.endsWith("_pulldown") // menus loop on Fl::wait()
    // Sending an event by hand can start a nested loop (FL_PUSH on a menu
    // button or choice runs its pulldown), and loading a text file that isn't
    // UTF-8 shows a modal fl_alert (Fl_Text_Buffer::transcoding_warning_action).
    // Found by docs/research/gc-cpp-interop.md and fltk-docs.md.
    || name.endsWith("_handle_event") || name == "Fl_handle" || name == "Fl_handle_"
    || name == "Fl_Text_Buffer_load_file" || name == "Fl_Text_Buffer_insertfile"
    || name == "Fl_Text_Buffer_appendfile"

  // ---------------------------------------------------------------- C types --
  enum TypeDef:
    case Opaque                                  // typedef struct X X;
    case FnPtr(scala: String)                    // typedef R (*X)(A);   X  == fn pointer
    case FnType(scala: String)                   // typedef R (X)(A);    X* == fn pointer
    case Alias(scala: String, isPointer: Boolean)

  val typedefs = mutable.LinkedHashMap.empty[String, TypeDef]

  val primitives = Map(
    "void" -> "Unit", "char" -> "CChar", "signed char" -> "CSignedChar",
    "unsigned char" -> "CUnsignedChar", "short" -> "CShort", "short int" -> "CShort",
    "unsigned short" -> "CUnsignedShort", "int" -> "CInt", "signed" -> "CInt",
    "signed int" -> "CInt", "unsigned" -> "CUnsignedInt", "unsigned int" -> "CUnsignedInt",
    "long" -> "CLong", "long int" -> "CLong", "unsigned long" -> "CUnsignedLong",
    "long long" -> "CLongLong", "unsigned long long" -> "CUnsignedLongLong",
    "float" -> "CFloat", "double" -> "CDouble", "_Bool" -> "CBool", "bool" -> "CBool",
    "size_t" -> "CSize", "uintptr_t" -> "CSize", "intptr_t" -> "CSSize",
    "int8_t" -> "CSignedChar", "uint8_t" -> "CUnsignedChar", "int16_t" -> "CShort",
    "uint16_t" -> "CUnsignedShort", "int32_t" -> "CInt", "uint32_t" -> "CUnsignedInt",
    "int64_t" -> "CLongLong", "uint64_t" -> "CUnsignedLongLong"
  )
  val typeWords = primitives.keySet.flatMap(_.split(' ')) ++ Set("const", "struct", "enum", "*")

  def ptr(t: String, n: Int): String = (1 to n).foldLeft(t)((acc, _) => s"Ptr[$acc]")

  val FnPtrRe = """^(.+?)\(\s*\*\s*(\w*)\s*\)\s*\((.*)\)$""".r

  /** Maps a C type (no parameter name) to Scala, if we know how. */
  def mapType(raw: String): Option[String] =
    raw.trim match
      case FnPtrRe(ret, _, args) => fnPtr(ret, args)
      case t0 =>
        val t     = t0.replace("const", " ").replace("struct ", " ").replaceAll("\\s+", " ").trim
        val stars = t.count(_ == '*')
        val base  = t.replace("*", "").trim
        if base.startsWith("enum ") then Some(ptr("CInt", stars))
        else if base == "void" then Some(if stars == 0 then "Unit" else ptr("Byte", stars))
        else if base == "char" && stars > 0 then Some(ptr("CString", stars - 1))
        else primitives.get(base) match
          case Some(p) => Some(ptr(p, stars))
          case None => typedefs.get(base) match
            case Some(TypeDef.Opaque)              => Option.when(stars > 0)(ptr(base, stars))
            case Some(TypeDef.FnPtr(_))            => Some(ptr(base, stars))
            case Some(TypeDef.FnType(_))           => Option.when(stars > 0)(ptr(base, stars - 1))
            case Some(TypeDef.Alias(_, _))         => Some(ptr(base, stars))
            case None if base.startsWith("Fl_") && stars > 0 =>
              typedefs(base) = TypeDef.Opaque // struct only ever used by pointer
              Some(ptr(base, stars))
            case None => None

  def fnPtr(ret: String, args: String): Option[String] =
    val as = splitParams(args).filterNot(_ == "void").map(p => mapType(stripName(p)))
    val r  = mapType(ret)
    if r.isEmpty || as.exists(_.isEmpty) || as.size > 22 then None
    else Some(s"CFuncPtr${as.size}[${(as.flatten :+ r.get).mkString(", ")}]")

  // ------------------------------------------------------------- parsing ----
  def splitParams(s: String): List[String] =
    val out   = mutable.ListBuffer.empty[String]
    var depth = 0
    val cur   = StringBuilder()
    s.foreach {
      case '(' => depth += 1; cur += '('
      case ')' => depth -= 1; cur += ')'
      case ',' if depth == 0 => out += cur.toString.trim; cur.clear()
      case c => cur += c
    }
    if cur.toString.trim.nonEmpty then out += cur.toString.trim
    out.toList

  /** `const char *title` -> `const char *`; `int` stays `int`. */
  def stripName(p: String): String = p match
    case FnPtrRe(ret, _, args) => s"$ret(*)($args)"
    case _ =>
      val toks = p.replace("*", " * ").trim.split("\\s+").toList
      val last = toks.last
      if toks.size > 1 && !typeWords(last) && !typedefs.contains(last) then toks.init.mkString(" ")
      else toks.mkString(" ")

  def paramName(p: String, i: Int): String =
    val n = p match
      case FnPtrRe(_, name, _) => name
      case _ =>
        val toks = p.replace("*", " * ").trim.split("\\s+").toList
        if toks.size > 1 && !typeWords(toks.last) && !typedefs.contains(toks.last) then toks.last else ""
    if n.isEmpty then s"arg$i" else if scalaKeywords(n) || n.endsWith("_") then s"`$n`" else n

  val scalaKeywords = Set(
    "abstract", "case", "catch", "class", "def", "do", "else", "enum", "export", "extends",
    "false", "final", "finally", "for", "given", "if", "implicit", "import", "lazy", "match",
    "new", "null", "object", "override", "package", "private", "protected", "return",
    "sealed", "super", "then", "this", "throw", "trait", "true", "try", "type", "val",
    "var", "while", "with", "yield"
  )

  val OpaqueRe = """^typedef struct (\w+) (\w+)$""".r
  val FnTypedefPtrRe = """^typedef (.+?)\(\s*\*\s*(\w+)\s*\)\s*\((.*)\)$""".r
  val FnTypedefRe = """^typedef (.+?)\(\s*(\w+)\s*\)\s*\((.*)\)$""".r
  val AliasRe = """^typedef (.+?)\s*(\**)\s*(\w+)$""".r

  def collectTypedef(stmt: String): Boolean = stmt match
    case OpaqueRe(a, b) if a == b => typedefs.getOrElseUpdate(a, TypeDef.Opaque); true
    case FnTypedefPtrRe(ret, name, args) =>
      fnPtr(ret, args).foreach(s => typedefs.getOrElseUpdate(name, TypeDef.FnPtr(s))); true
    case FnTypedefRe(ret, name, args) =>
      fnPtr(ret, args).foreach(s => typedefs.getOrElseUpdate(name, TypeDef.FnType(s))); true
    case AliasRe(base, "", name) if base.trim == "void" => // `typedef void X;`: X* is a void*
      typedefs.getOrElseUpdate(name, TypeDef.Alias("Byte", false)); true
    case AliasRe(base, stars, name) =>
      mapType(base + stars).foreach(s => typedefs.getOrElseUpdate(name, TypeDef.Alias(s, stars.nonEmpty)))
      true
    case s if s.startsWith("typedef") => true
    case _ => false

  final case class Fn(name: String, ret: String, params: List[(String, String)])

  def parseFunction(stmt: String): Either[String, Fn] =
    val open = stmt.indexOf('(')
    val head = if open < 0 then "" else stmt.take(open).trim
    val name = """(\w+)$""".r.findFirstIn(head).getOrElse("")
    val ret  = head.dropRight(name.length)
    if open < 0 || !stmt.endsWith(")") || name.isEmpty || ret.contains('(') || ret.isBlank then
      Left(stmt)
    else
      val ps = splitParams(stmt.substring(open + 1, stmt.length - 1))
        .filterNot(_ == "void")
        .map(_.replaceAll("""(\w+)\s*\[\s*\]""", "*$1")) // `T name[]` is a `T *name`
      val mapped = ps.zipWithIndex.map((p, i) => mapType(stripName(p)).map(paramName(p, i) -> _))
      (mapType(ret), mapped) match
        case (Some(r), ms) if !ps.exists(_.contains("...")) && ms.forall(_.isDefined) =>
          val names = mutable.Set.empty[String]
          Right(Fn(name, r, ms.flatten.zipWithIndex.map { case ((n, t), i) =>
            val unique = if names.add(n) then n else s"${n}_$i"
            unique -> t
          }))
        case _ => Left(stmt)

  // ---------------------------------------------------------------- main ----
  def preprocess(includeDir: Path, header: Path): List[(String, String)] =
    // Returns (sourceFile, statement) pairs; keeps linemarkers to know which
    // header each declaration came from.
    val out  = Seq("clang", "-E", "-x", "c", "-I", includeDir.toString, header.toString).!!
    val Mark = """^# \d+ "([^"]+)".*""".r
    var file = ""
    val buf  = mutable.ListBuffer.empty[(String, String)]
    val cur  = StringBuilder()
    out.linesIterator.foreach {
      case Mark(f) => file = f
      case line if file.contains("cfltk/cfl") =>
        line.foreach { c =>
          if c == ';' then { buf += file -> cur.toString.replaceAll("\\s+", " ").trim; cur.clear() }
          else cur += c
        }
        cur += ' ' // a declaration can span lines: `unsigned int\nFl_get_rgb_color(...)`
      case _ => ()
    }
    buf.toList.filter(_._2.nonEmpty)

  // ------------------------------------------------------------- ops ------
  /** Families: `#define WIDGET_DECLARE(widget) ... widget##_x(...)` -> names,
    * and members: `WIDGET_DECLARE(Fl_Button)` lines, in header order.
    */
  def families(headers: List[Path]): (mutable.LinkedHashMap[String, List[String]], mutable.LinkedHashMap[String, List[String]]) =
    val fams    = mutable.LinkedHashMap.empty[String, List[String]]
    val members = mutable.LinkedHashMap.empty[String, List[String]]
    val Def     = """(?s)#define (\w+)_DECLARE\((\w+)\)(.*?)(?=\n#define|\n#endif|\z)""".r
    val Use     = """(?m)^\s*(\w+)_DECLARE\((\w+)\)""".r
    for h <- headers do
      val src = Files.readString(h)
      for m <- Def.findAllMatchIn(src) do
        val arg = m.group(2)
        fams(m.group(1)) = s"""\\b$arg##_(\\w+)\\s*\\(""".r.findAllMatchIn(m.group(3)).map(_.group(1)).toList.distinct
      for m <- Use.findAllMatchIn(src) do
        members(m.group(1)) = members.getOrElse(m.group(1), Nil) :+ m.group(2)
    (fams, members)

  def traitName(fam: String) = fam.toLowerCase.capitalize + "Ops" // WIDGET -> WidgetOps

  def genOps(headers: List[Path], fns: Map[String, (String, Fn)], out: Path): Unit =
    val (fams, members) = families(headers)
    val sb = StringBuilder()
    sb ++= "// GENERATED by tools/bindgen from the cfltk headers. Do not edit.\n"
    sb ++= "package fltk.ops\n\nimport scala.scalanative.unsafe.*\nimport fltk.sys.*\n\n"
    sb ++= "/** Any cfltk object pointer: every cfltk type is opaque (`CStruct0`). */\n"
    sb ++= "type Raw = Ptr[CStruct0]\n\n"
    def meth(n: String) = if scalaKeywords(n) then s"`$n`" else n
    // trait signature from a representative member, its own type replaced by Raw
    def sig(t: String, f: Fn): (String, String) =
      val own = s"Ptr[$t]"
      val ps  = f.params.map((n, ty) => s"$n: ${ty.replace(own, "Raw")}").mkString(", ")
      (ps, f.ret.replace(own, "Raw"))
    for (fam, names) <- fams do
      val rep = members(fam).find(t => t != "Fl_Widget" && t != "Fl_Image").get
      sb ++= s"/** cfltk's ${fam}_DECLARE family: `${rep}_<name>` for each member type. */\n"
      sb ++= s"trait ${traitName(fam)}:\n"
      if fam == "WIDGET" || fam == "IMAGE" then sb ++= "  /** The C++ class, e.g. \"Fl_Button\". */\n  def cName: String\n"
      for n <- names; (_, f) <- fns.get(s"${rep}_$n") do
        val (ps, r) = sig(rep, f)
        sb ++= s"  def ${meth(n)}($ps): $r\n"
      sb ++= "\n"
    // The prebuilt cfltk libraries are built without OpenGL: these types' 343
    // functions are declared but not linkable, so fltk-core must not use them.
    val needsOpenGL = Set("Fl_Gl_Window", "Fl_Glut_Window")
    val types: List[String] = members.values.toList.flatMap(identity).distinct.filterNot(needsOpenGL)
    for t <- types do
      val its = fams.keys.filter(f => members(f).contains(t)).toList
        .sortBy(f => (f != "WIDGET", f != "GROUP", f)) // Widget, Group, then the rest
      sb ++= s"object $t extends ${its.map(traitName).mkString(", ")}:\n"
      sb ++= s"  def cName = \"$t\"\n"
      for fam <- its; n <- fams(fam); (mod, f) <- fns.get(s"${t}_$n") do
        val (ps, r) = sig(t, f)
        val args    = f.params.map(_._1).mkString(", ")
        sb ++= s"  def ${meth(n)}($ps): $r = _root_.fltk.sys.$mod.${f.name}($args)\n"
      sb ++= "\n"
    // Most-derived first, so the first `from_dyn_ptr` (a dynamic_cast) that
    // succeeds names a widget's real type. Depth comes from the C++ classes.
    val parents = cxxParents(headers.head.getParent.getParent.getParent)
    def depth(t: String): Int = parents.get(t).fold(0)(depth(_) + 1)
    val widgets = types.filter(t => members("WIDGET").contains(t)).sortBy(t => (-depth(t), t))
    sb ++= "/** Widget types, most derived C++ class first. */\n"
    sb ++= s"val widgetTypes: List[WidgetOps] = List(${widgets.mkString(", ")})\n"
    val images = types.filter(t => members("IMAGE").contains(t)).sortBy(t => (-depth(t), t))
    sb ++= "/** Image types, most derived C++ class first. */\n"
    sb ++= s"val imageTypes: List[ImageOps] = List(${images.mkString(", ")})\n"
    Files.createDirectories(out.getParent)
    Files.writeString(out, sb.toString)
    println(s"ops: ${fams.size} families, ${types.size} types -> $out")

  // --------------------------------------------------------- classes ------
  /** Scala class names: Rust's (fltk crate) where it has one. */
  val classNames = Map("Fl_Box" -> "Frame", "Fl_Widget" -> "CustomWidget", "Fl_Window" -> "PlainWindow",
                       "Fl_Image" -> "PlainImage")
  def className(t: String): String = classNames.getOrElse(t,
    t.stripPrefix("Fl_").split('_').map(w => if w.forall(_.isUpper) then w.head + w.tail.toLowerCase else w).mkString)

  /** Family -> (Scala trait, ops accessor) for the families beyond WIDGET/IMAGE. */
  def familyTrait(f: String) = (f.toLowerCase.capitalize + "Ext", f.toLowerCase + "Ops")

  /** Hand-written `trait <Class>Methods` / `trait <Class>Statics` in the core
    * sources: mixed into the generated class / companion, so type-specific APIs
    * are plain members (no imports needed).
    */
  def handWritten(out: Path, suffix: String): Set[String] =
    val T = ("""\btrait\s+(\w+)""" + suffix + "\\b").r
    Files.list(out).iterator.asScala.filter(_.toString.endsWith(".scala"))
      .flatMap(f => T.findAllMatchIn(Files.readString(f)).map(_.group(1))).toSet

  /** One final class per widget type, mixing in its families' traits, plus a
    * companion with the constructors, and the table used to wrap widgets
    * FLTK created itself. Type-specific APIs are hand-written ([[handWritten]]).
    */
  def genClasses(headers: List[Path], out: Path): Unit =
    val (_, members) = families(headers)
    val methods      = handWritten(out, "Methods")
    val statics      = handWritten(out, "Statics")
    def extra(c: String, set: Set[String], suffix: String) = if set(c) then s", $c$suffix" else ""
    val needsOpenGL  = Set("Fl_Gl_Window", "Fl_Glut_Window")
    val widgets = members("WIDGET").filterNot(needsOpenGL)
    val sb = StringBuilder()
    sb ++= "// GENERATED by tools/bindgen from the cfltk headers. Do not edit.\n"
    sb ++= "// One class per cfltk widget type; type-specific APIs are hand-written\n"
    sb ++= "// (`<Class>Methods` / `<Class>Statics` traits in the core sources, mixed in).\n"
    sb ++= "package fltk\n\nimport fltk.ops.Raw\n\n"
    for t <- widgets do
      val c    = className(t)
      val fams = members.keys.filter(f => f != "WIDGET" && f != "IMAGE" && members(f).contains(t)).toList
        .sortBy(f => (f != "GROUP", f))
      val mix  = fams.map(f => ", " + familyTrait(f)._1).mkString + extra(c, methods, "Methods")
      val isWin = fams.contains("WINDOW")
      sb ++= s"/** FLTK's `$t`. */\n"
      sb ++= s"final class $c private[fltk] (r: Raw, created: Boolean) extends Widget(r, fltk.ops.$t, created)$mix"
      if fams.isEmpty then sb ++= "\n"
      else
        sb ++= ":\n"
        fams.foreach(f => sb ++= s"  private[fltk] def ${familyTrait(f)._2} = fltk.ops.$t\n")
      val comp = if isWin then "WindowCompanion" else "WidgetCompanion"
      sb ++= s"object $c extends $comp[$c](fltk.ops.$t, new $c(_, true))${extra(c, statics, "Statics")}\n\n"
    sb ++= "/** Wraps widgets FLTK created itself, by their C++ class. */\n"
    sb ++= "private[fltk] val foreignWidgets: Map[String, Raw => Widget] = Map(\n"
    sb ++= widgets.map(t => s"""  "$t" -> (new ${className(t)}(_, false))""").mkString(",\n")
    sb ++= "\n)\n"
    Files.writeString(out.resolve("widgets.scala"), sb.toString)

    val isb = StringBuilder()
    isb ++= "// GENERATED by tools/bindgen from the cfltk headers. Do not edit.\n"
    isb ++= "// One class per cfltk image type; constructors are hand-written (ImageTypes.scala).\n"
    isb ++= "package fltk\n\nimport fltk.ops.Raw\n\n"
    for t <- members("IMAGE") do
      val c = className(t)
      isb ++= s"/** FLTK's `$t`. */\n"
      isb ++= s"final class $c private[fltk] (r: Raw, owned: Boolean) extends Image(r, fltk.ops.$t, owned)${extra(c, methods, "Methods")}\n"
      isb ++= s"object $c extends ImageCompanion[$c](fltk.ops.$t, new $c(_, _))${extra(c, statics, "Statics")}\n\n"
    isb ++= "/** Wraps images by their C++ class. */\n"
    isb ++= "private[fltk] val imageClasses: Map[String, (Raw, Boolean) => Image] = Map(\n"
    isb ++= members("IMAGE").map(t => s"""  "$t" -> (new ${className(t)}(_, _))""").mkString(",\n")
    isb ++= "\n)\n"
    Files.writeString(out.resolve("images.scala"), isb.toString)
    println(s"classes: ${widgets.size} widgets, ${members("IMAGE").size} images -> $out")

  /** `class FL_EXPORT Fl_X : public Fl_Y` in FLTK's and cfltk's headers. */
  def cxxParents(cfltkDir: Path): Map[String, String] =
    val Cls = """class\s+(?:FL_EXPORT\s+)?(Fl_\w+)\s*:\s*public\s+(Fl_\w+)""".r
    List(cfltkDir.resolve("fltk/FL"), cfltkDir.resolve("src")).flatMap { d =>
      Files.list(d).iterator.asScala.filter(_.toString.endsWith(".H")).toList
        .flatMap(f => Cls.findAllMatchIn(Files.readString(f)).map(m => m.group(1) -> m.group(2)))
    }.toMap

  def main(args: Array[String]): Unit =
    val (inc, out) = (args(0), args(1))
    val coreOut    = args.lift(2).map(Path.of(_))
    val allFns     = mutable.Map.empty[String, (String, Fn)]
    val includeDir = Path.of(inc).toAbsolutePath
    val outDir     = Path.of(out)
    Files.createDirectories(outDir)

    val headers = Files.list(includeDir.resolve("cfltk")).iterator.asScala
      .filter(p => p.getFileName.toString.matches("cfl.*\\.h"))
      .toList.sortBy(_.getFileName.toString)

    val perHeader = headers.map(h => h -> preprocess(includeDir, h))

    // pass 1: typedefs from everywhere (order matters: struct typedefs first)
    for (_, stmts) <- perHeader; (_, s) <- stmts if s.startsWith("typedef struct") do collectTypedef(s)
    for (_, stmts) <- perHeader; (_, s) <- stmts do collectTypedef(s)

    // pass 2: functions declared in each header itself
    var total = 0
    for (h, stmts) <- perHeader do
      val base   = h.getFileName.toString.stripSuffix(".h")
      val module = moduleNames.getOrElse(base, base.stripPrefix("cfl_"))
      val own    = stmts.filter((f, _) => f.endsWith(s"/${h.getFileName}")).map(_._2)
      val parsed = own.filterNot(s => s.startsWith("typedef") || s.startsWith("enum") ||
                     s.startsWith("static") || s.contains("=") || s.startsWith("struct"))
                     .map(parseFunction)
      val fns     = parsed.collect { case Right(f) => f }.distinctBy(_.name)
      val skipped = parsed.collect { case Left(s) => s }
      if fns.nonEmpty || skipped.nonEmpty then
        total += fns.size
        fns.foreach(f => allFns(f.name) = module -> f)
        val sb = StringBuilder()
        sb ++= s"// GENERATED by tools/bindgen from cfltk/${h.getFileName}. Do not edit.\n"
        sb ++= "package fltk.sys\n\nimport scala.scalanative.unsafe.*\n\n"
        sb ++= s"@extern\nobject $module:\n"
        fns.foreach { f =>
          val ps = f.params.map((n, t) => s"$n: $t").mkString(", ")
          val ann = if isBlocking(f.name) then "@blocking " else ""
          sb ++= s"  ${ann}def ${f.name}($ps): ${f.ret} = extern\n"
        }
        if skipped.nonEmpty then
          sb ++= "\n  // Not bound (unsupported C types):\n"
          skipped.foreach(s => sb ++= s"  //   $s\n")
        Files.writeString(outDir.resolve(s"$module.scala"), sb.toString)
        println(f"${h.getFileName}%-18s -> $module%-10s ${fns.size}%5d fns, ${skipped.size} skipped")

    val tsb = StringBuilder()
    tsb ++= "// GENERATED by tools/bindgen from the cfltk headers. Do not edit.\n"
    tsb ++= "package fltk.sys\n\nimport scala.scalanative.unsafe.*\n\n"
    typedefs.toList.sortBy(_._1).foreach {
      case (n, TypeDef.Opaque)       => tsb ++= s"type $n = CStruct0\n"
      case (n, TypeDef.FnPtr(s))     => tsb ++= s"type $n = $s\n"
      case (n, TypeDef.FnType(s))    => tsb ++= s"/** C function type: `$n *` is mapped to this. */\ntype $n = $s\n"
      case (n, TypeDef.Alias(s, _))  => tsb ++= s"type $n = $s\n"
    }
    Files.writeString(outDir.resolve("types.scala"), tsb.toString)
    println(s"total: $total functions, ${typedefs.size} types -> $outDir")
    coreOut.foreach { dir =>
      genOps(headers, allFns.toMap, dir.resolve("ops/ops.scala"))
      genClasses(headers, dir)
      Enums.generate(includeDir, dir.resolve("enums.scala"))
    }
