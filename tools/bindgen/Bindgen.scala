//> using scala 3.10.1
//> using jvm 25

// Generates the Scala Native `fltk-sys` layer from the cfltk C headers.
// The Scala equivalent of fltk-sys' bind.sh (which runs Rust's bindgen).
//
//   scala-cli run tools/bindgen -- <cfltk include dir> <output dir>
//
// How: `clang -E` expands cfltk's macros (WIDGET_DECLARE(Fl_Box) & co) into
// plain C prototypes; each prototype becomes an `@extern` method, one Scala
// object per header (named like the fltk-sys Rust modules). Declarations
// using C types we can't map are listed as comments, not silently dropped.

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
    "Fl_Native_File_Chooser_show", "Fl_Printer_begin_job"
  )
  def isBlocking(name: String) =
    blocking(name) || name == "Fl_dnd" // drag & drop: modal loop on X11/Windows
    || name.endsWith("_wait_for_expose")
    || name.endsWith("_popup") || name.endsWith("_pulldown") // menus loop on Fl::wait()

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

  def main(args: Array[String]): Unit =
    val Array(inc, out) = args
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
