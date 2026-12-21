// Generates fltk-core's enums.scala from cfltk's cfl_enums.h, and checks every
// value it can match against FLTK's own FL/Enumerations.H and FL/fl_draw.H.
//
// Values are never evaluated by hand: a generated C program prints them, so
// `0xffbd + 1` or `Fl_Align_Top | Fl_Align_Left` mean exactly what C says.
//
// Why the cross-check: cfl_enums.h (and so the Rust fltk crate's enums) stops
// the box types at FLTK 1.3's list. FLTK 1.4 added 12 "oxy" boxes at 56..67, so
// cfltk's `FreeBoxType = 56` is really _FL_OXY_UP_BOX (FL_FREE_BOXTYPE is 68).
// The patch below fixes that, and the check makes sure nothing else is off.
// It found one more: cfltk's line cap and join styles are decimal (100, 1000)
// where FLTK's fl_draw.H has hex (0x100, 0x1000); FLTK's values are used.

import java.nio.file.{Files, Path}
import scala.collection.mutable
import scala.sys.process.*

object Enums:
  final case class Entry(name: String, value: Long)
  final case class CEnum(cName: String, entries: List[Entry]):
    def scalaName: String = cName.stripPrefix("Fl_").replace("_", "")

  /** Enums whose companion mixes in a hand-written `<Name>Extras` trait. */
  val withExtras = Set("BoxType", "Color", "Font", "Event", "Key", "Shortcut")

  /** Bitflag-style enums (documented as combinable with `|`). */
  val flags = Set("Align", "Shortcut", "Damage", "Mode", "CallbackTrigger", "MenuFlag",
                  "FileDialogOptions", "TableResizeFlag")

  /** FLTK name for a cfltk entry: per-enum prefix/suffix around the name. */
  val fltkAffix = Map(
    "Align" -> ("ALIGN", ""), "CallbackTrigger" -> ("WHEN", ""), "Cursor" -> ("CURSOR", ""),
    "Damage" -> ("DAMAGE", ""), "LabelType" -> ("", "LABEL"), "MenuFlag" -> ("MENU", "")
  )
  /** Entries FLTK spells differently: name -> (FLTK constant, offset). */
  val fltkAliases: Map[String, (String, Long)] = Map(
    "Event.None" -> ("FL_NO_EVENT", 0L), "Event.Released" -> ("FL_RELEASE", 0L),
    "Event.ScreenConfigChanged" -> ("FL_SCREEN_CONFIGURATION_CHANGED", 0L),
    "LabelType.None" -> ("FL_NO_LABEL", 0L), "LabelType.FreeType" -> ("FL_FREE_LABELTYPE", 0L),
    "BoxType.GtkRoundUpFrame" -> ("_FL_GTK_ROUND_UP_BOX", 0L),
    "BoxType.GtkRoundDownFrame" -> ("_FL_GTK_ROUND_DOWN_BOX", 0L),
    "Color.ForeGround" -> ("FL_FOREGROUND_COLOR", 0L), "Color.Foreground" -> ("FL_FOREGROUND_COLOR", 0L),
    "Color.BackGround2" -> ("FL_BACKGROUND2_COLOR", 0L), "Color.Background2" -> ("FL_BACKGROUND2_COLOR", 0L),
    "Color.BackGround" -> ("FL_BACKGROUND_COLOR", 0L), "Color.Background" -> ("FL_BACKGROUND_COLOR", 0L),
    "Color.FrameDefault" -> ("FL_BACKGROUND_COLOR", 0L), "Color.Inactive" -> ("FL_INACTIVE_COLOR", 0L),
    "Color.Selection" -> ("FL_SELECTION_COLOR", 0L)
  ) ++ (1 to 12).map(i => s"Key.F$i" -> ("FL_F", i.toLong))

  /** Enums mirrored from FL/Enumerations.H or FL/fl_draw.H (the others are widget-specific). */
  val checked = Set("BoxType", "Event", "Color", "Font", "Align", "CallbackTrigger", "Cursor",
                    "Damage", "LabelType", "Mode", "Key", "Shortcut", "LineStyle")

  /** FLTK's headers whose constants the check reads. */
  val fltkHeaders = List("FL/Enumerations.H", "FL/fl_draw.H")

  // ------------------------------------------------------------------ parse --
  def parse(src: String): List[(String, List[String])] =
    val noComments = src.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\n]*", "")
    """(?s)enum\s+(Fl_\w+)\s*\{(.*?)\}\s*;""".r.findAllMatchIn(noComments).map { m =>
      m.group(1) -> m.group(2).split(",").map(_.trim).filter(_.nonEmpty)
        .map(_.takeWhile(c => c != '=' && !c.isWhitespace)).toList
    }.toList

  /** Compiles `program` with `compiler` and returns stdout lines, or the errors. */
  def compileRun(compiler: Seq[String], ext: String, program: String): Either[String, List[String]] =
    val dir = Files.createTempDirectory("fltk-enums")
    val src = dir.resolve(s"p.$ext"); val exe = dir.resolve("p")
    Files.writeString(src, program)
    val err = StringBuilder()
    val rc  = (compiler ++ Seq(src.toString, "-o", exe.toString)).!(ProcessLogger(_ => (), l => err ++= l + "\n"))
    if rc != 0 then Left(err.toString) else Right(Seq(exe.toString).!!.linesIterator.toList)

  // ---------------------------------------------------------------- values ---
  def values(includeDir: Path, names: List[String]): Map[String, Long] =
    val prog = names.map(n => s"""  printf("%s %lld\\n", "$n", (long long)($n));""").mkString(
      s"#include <stdio.h>\n#include \"${includeDir.resolve("cfltk/cfl_enums.h")}\"\nint main(void) {\n", "\n", "\n  return 0;\n}\n")
    compileRun(Seq("clang", "-x", "c", "-w"), "c", prog) match
      case Left(e)   => sys.error(s"cannot evaluate cfl_enums.h:\n$e")
      case Right(ls) => ls.map { l => val Array(n, v) = l.split(" "); n -> v.toLong }.toMap

  /** All integer constants [[fltkHeaders]] define, as FLTK computes them. */
  def fltkValues(fltkDir: Path): Map[String, Long] =
    val hdr   = fltkHeaders.map(h => Files.readString(fltkDir.resolve(h))).mkString("\n")
    var names = """\b_?FL_[A-Za-z0-9_]+\b""".r.findAllIn(hdr).toList.distinct
    val stub  = Files.createTempDirectory("fltk-stub")
    Files.createDirectories(stub.resolve("FL"))
    Files.writeString(stub.resolve("FL/fl_config.h"), "#pragma once\n#define FLTK_USE_STD 0\n")
    val cxx = Seq("clang++", "-std=c++17", "-w", "-ferror-limit=0", s"-I$stub", s"-I$fltkDir")
    // Drop names that aren't integer constant expressions (types, functions,
    // runtime-defined box types...) by compiling until clean.
    var result: Option[List[String]] = None
    while result.isEmpty do
      val lines = names.map(n => s"""  { constexpr long long v = (long long)($n); printf("%s %lld\\n", "$n", v); }""")
      val head  = fltkHeaders.map(h => s"#include <$h>\n").mkString + "#include <cstdio>\nint main() {\n"
      compileRun(cxx, "cpp", lines.mkString(head, "\n", "\n}\n")) match
        case Right(out) => result = Some(out)
        case Left(err) =>
          val bad = """p\.cpp:(\d+):""".r.findAllMatchIn(err).map(_.group(1).toInt - head.count(_ == '\n') - 1).toSet
          require(bad.nonEmpty, s"unexpected C++ errors:\n$err")
          names = names.zipWithIndex.filterNot((_, i) => bad(i)).map(_._1)
    result.get.map { l => val Array(n, v) = l.split(" "); n -> v.toLong }.toMap

  // ------------------------------------------------------------------ fixes --
  def fixBoxTypes(e: CEnum): CEnum =
    val keep = e.entries.filter(_.value < 56).flatMap {
      case Entry("EngraveBox", v)        => List(Entry("EngravedBox", v)) // cfltk typo
      case Entry("GtkRoundUpFrame", v)   => List(Entry("GtkRoundUpBox", v), Entry("GtkRoundUpFrame", v))
      case Entry("GtkRoundDownFrame", v) => List(Entry("GtkRoundDownBox", v), Entry("GtkRoundDownFrame", v))
      case x                             => List(x)
    }
    val oxy = List("OxyUpBox", "OxyDownBox", "OxyUpFrame", "OxyDownFrame", "OxyThinUpBox",
      "OxyThinDownBox", "OxyThinUpFrame", "OxyThinDownFrame", "OxyRoundUpBox", "OxyRoundDownBox",
      "OxyButtonUpBox", "OxyButtonDownBox").zipWithIndex.map((n, i) => Entry(n, 56L + i))
    e.copy(entries = keep ++ oxy :+ Entry("FreeBoxType", 68))

  // ----------------------------------------------------------------- check ---
  def norm(s: String) = s.toLowerCase.filter(_.isLetterOrDigit)

  final case class Report(ok: Int, corrected: List[String], unmatched: List[String])

  /** Matches each entry to FLTK's constant by name and returns the enums with
    * FLTK's values. Ties (FL_ENTER the event vs FL_Enter the key) are broken by
    * FLTK's naming style: keys are mixed case (FL_Escape), the rest upper case.
    * Throws if a name still matches several different values.
    */
  def check(enums: List[CEnum], fltk: Map[String, Long]): (List[CEnum], Report) =
    val byNorm = fltk.toList.groupMap((n, _) => norm(n.stripPrefix("_").stripPrefix("FL_")))(identity)
    var ok = 0
    val corrected, unmatched, ambiguous = mutable.ListBuffer.empty[String]
    val fixed = enums.map { e =>
      if !checked(e.scalaName) then e
      else e.copy(entries = e.entries.map { en =>
        val (pre, suf) = fltkAffix.getOrElse(e.scalaName, ("", ""))
        val all = fltkAliases.get(s"${e.scalaName}.${en.name}") match
          case Some((n, off)) => fltk.get(n).map(v => (n, v + off)).toList
          case None           => byNorm.getOrElse(norm(pre + en.name + suf), Nil)
        val mixed      = all.filter((n, _) => n.exists(_.isLower))
        val styled     = if all.map(_._2).distinct.size <= 1 then all
                         else if e.scalaName == "Key" then mixed else all.diff(mixed)
        styled.map(_._2).distinct match
          case Nil => unmatched += s"${e.scalaName}.${en.name}"; en
          case List(v) if v == en.value => ok += 1; en
          case List(v) =>
            corrected += s"${e.scalaName}.${en.name}: cfltk ${en.value} -> FLTK $v (${styled.head._1})"
            en.copy(value = v)
          case vs => ambiguous += s"${e.scalaName}.${en.name}: ${styled.mkString(", ")}"; en
      })
    }
    if ambiguous.nonEmpty then sys.error(s"ambiguous FLTK matches:\n  ${ambiguous.mkString("\n  ")}")
    (fixed, Report(ok, corrected.toList, unmatched.toList))

  // -------------------------------------------------------------- generate ---
  /** Enums whose entries don't start with the enum's name: C prefix to drop
    * (the rest is UPPER_SNAKE, turned into CamelCase like Rust's names).
    */
  val entryPrefixes = Map(
    "Fl_Table_ResizeFlag" -> "Fl_Table_RESIZE_",
    "Fl_WrapMode"         -> "Fl_Wrap_",
    "Fl_DragType"         -> "Fl_Drag_"
  )
  def entryName(enumName: String, entry: String): String = entryPrefixes.get(enumName) match
    case Some(pre) => entry.stripPrefix(pre).toLowerCase.split('_').map(_.capitalize).mkString
    case None      => entry.stripPrefix(enumName + "_")

  def generate(includeDir: Path, out: Path): Unit =
    val parsed = parse(Files.readString(includeDir.resolve("cfltk/cfl_enums.h")))
    val vals   = values(includeDir, parsed.flatMap(_._2))
    val raw    = parsed.map((n, es) => CEnum(n, es.map(e => Entry(entryName(n, e), vals(e)))))
      .map(e => if e.scalaName == "BoxType" then fixBoxTypes(e) else e)
    val (enums, report) = check(raw, fltkValues(includeDir.getParent.resolve("fltk")))
    val ok              = report.ok + report.corrected.size

    val sb = StringBuilder()
    sb ++= "// GENERATED by tools/bindgen from cfltk/cfl_enums.h (values computed by the C\n"
    sb ++= s"// compiler; $ok of them checked against FLTK's FL/Enumerations.H and FL/fl_draw.H). Do not edit.\n"
    sb ++= "package fltk\n"
    for e <- enums do
      val t = e.scalaName
      sb ++= s"\n/** FLTK's `${e.cName}`. An opaque Int: any value FLTK returns is kept as is."
      if flags(t) then sb ++= " Combine with `|`."
      sb ++= " */\nopaque type " + t + " = Int\n"
      sb ++= s"object $t${if withExtras(t) then s" extends ${t}Extras" else ""}:\n"
      sb ++= s"  inline def apply(code: Int): $t = code\n"
      if t == "Shortcut" then // here, not in ShortcutExtras: see charOverloads
        sb ++= "  /** A plain character key as shortcut: `Shortcut('s')`. */\n"
        sb ++= "  inline def apply(c: Char): Shortcut = c.toInt\n"
      for en <- e.entries do sb ++= s"  val ${en.name}: $t = ${en.value.toInt}\n"
      val known = e.entries.distinctBy(_.value).map(en => s"""${en.value.toInt} -> "${en.name}"""").mkString(", ")
      sb ++= s"  private val names: Map[Int, String] = Map($known)\n"
      sb ++= s"  extension (v: $t)\n"
      sb ++= s"    inline def code: Int = v\n"
      sb ++= s"    inline def |(o: $t): $t = v | o\n"
      if t == "Shortcut" then
        // Overloads must be declared next to the Int ones: an overload
        // inherited from the Extras trait loses to (or ties with) the
        // object's own member and `Shortcut.Ctrl | 's'` wouldn't compile.
        sb ++= "    /** `Shortcut.Ctrl | 's'`, as in Rust. */\n"
        sb ++= "    @annotation.targetName(\"orChar\") inline def |(c: Char): Shortcut = v | c.toInt\n"
      sb ++= s"    inline def &(o: $t): $t = v & o\n"
      sb ++= s"    /** True if all bits of `o` are set in this value. */\n"
      sb ++= s"    inline def has(o: $t): Boolean = (v & o) == o\n"
      sb ++= s"    /** The constant's name, or `$t(<code>)` for values without one. */\n"
      sb ++= s"    def name: String = names.getOrElse(v, s\"$t($$v)\")\n"
    Files.writeString(out, sb.toString)
    println(s"enums: ${enums.size} types, ${enums.map(_.entries.size).sum} values -> $out")
    println(s"  checked against FLTK: ${report.ok} agree, ${report.corrected.size} corrected to FLTK's value:")
    report.corrected.foreach(c => println("    " + c))
    println(s"  ${report.unmatched.size} have no FLTK counterpart by name (kept as cfltk defines them):")
    report.unmatched.grouped(8).foreach(g => println("    " + g.mkString(", ")))
