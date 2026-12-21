import scala.scalanative.build.*

// Toolchain (checked against Maven Central, 2026-12-15):
//   Scala Native 0.5.13 (project/plugins.sbt) is the latest release; 3.10.1 is
//   the newest stable Scala it publishes a scalalib for. sbt 2.1.3 runs on
//   the JVM 25 LTS; the JVM only runs the build, the apps are native binaries.
ThisBuild / scalaVersion := "3.10.1"
ThisBuild / organization := "fltk.scalanative"
ThisBuild / version      := "0.1.0-SNAPSHOT"
ThisBuild / scalacOptions ++= Seq("-deprecation", "-feature")

val catsEffectVersion = "3.7.1"
val fs2Version        = "3.16.0"

// Helpers used by both example binaries (screenshots, PNG writing, fltktest's
// resize-rule oracle and arrows, the scheme chooser), kept once.
lazy val sharedExamples = Seq(
  Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "examples" / "shared" / "src" / "main" / "scala"
)

// Code ported once and used by both the ported programs and their fp
// versions (FLTK's test helpers such as ResizeArrows, the terminal port's
// checks). A source directory of both, not a dependency: ports and fp
// define programs with the same names.
lazy val commonExamples = Seq(
  Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "examples" / "common" / "src" / "main" / "scala"
)

// ---------------------------------------------------------------------------
// How cfltk (and FLTK) get into the binaries: FLTK_LINK
//
//  - bundled (default): cfltk's prebuilt static libraries, which
//    native/fetch.sh downloads for this machine (or for FLTK_TARGET), linked
//    into the binary, so FLTK needn't be installed where it runs. Mirrors
//    fltk-sys' build/link.rs (static, bundled) for macOS and Linux.
//  - system: a shared libcfltk installed on the system (a distribution
//    package, built against the system's FLTK), found with pkg-config
//    (cfltk.pc, which cfltk's CMake build installs), else plain -lcfltk;
//    CFLTK_LIB_DIR points at another directory (and is put in the rpath).
//    It must be cfltk 1.5.24's C API, which fltk-sys is generated from.
// ---------------------------------------------------------------------------
lazy val fltkLink: String = scala.sys.env.getOrElse("FLTK_LINK", "bundled") match
  case m @ ("bundled" | "system") => m
  case other                      => scala.sys.error(s"FLTK_LINK=$other: expected bundled or system")

lazy val fltkTarget: String = scala.sys.env.getOrElse("FLTK_TARGET", {
  val os   = System.getProperty("os.name").toLowerCase
  val arm  = Set("aarch64", "arm64").contains(System.getProperty("os.arch"))
  if os.contains("mac") then (if arm then "aarch64-apple-darwin" else "x86_64-apple-darwin")
  else if os.contains("linux") then (if arm then "aarch64-unknown-linux-gnu" else "x86_64-unknown-linux-gnu")
  else scala.sys.error(s"no prebuilt cfltk libraries for $os (macOS and Linux only)")
})

lazy val fltkLinking = Def.setting {
  if fltkLink == "system" then systemCfltk
  else bundledCfltk((ThisBuild / baseDirectory).value / s"native/lib/static-$fltkTarget")
}

def bundledCfltk(libDir: File): Seq[String] =
  val fltk = Seq("-lcfltk", "-lfltk_images", "-lfltk_png", "-lfltk_jpeg", "-lfltk_z", "-lfltk")
  if fltkTarget.contains("apple-darwin") then
    Seq(s"-L$libDir") ++ fltk ++ Seq(
      "-framework", "Carbon", "-framework", "Cocoa", "-framework", "ApplicationServices",
      "-framework", "UniformTypeIdentifiers", "-framework", "ScreenCaptureKit",
      "-lc++"
    )
  else
    // The Linux bundles are FLTK for X11, drawing with cairo and pango (no
    // Wayland). --gc-sections drops unused functions, as Rust's linker does:
    // cfltk's Fl_gc refers to fl_x11_gc(), which that build of FLTK doesn't
    // define (docs/FINDINGS.md 15.1). Scala Native links with -rdynamic,
    // which would export (and so keep) every function of the static
    // libraries: --exclude-libs keeps their symbols out of the export list.
    // The group lets the static libraries refer to each other in any order.
    // The C++ runtime is linked in too (Scala Native links with clang, which
    // doesn't add it), so the binary needs only the desktop's own libraries
    // (libc, X11, cairo, pango, fontconfig, glib).
    Seq(s"-L$libDir", "-Wl,--gc-sections", "-Wl,--exclude-libs,ALL", "-Wl,--start-group") ++ fltk ++ Seq("-Wl,--end-group",
      "-lX11", "-lXcursor", "-lXinerama", "-lXfixes", "-lfontconfig",
      "-lpangocairo-1.0", "-lpango-1.0", "-lcairo", "-lgobject-2.0",
      "-Wl,-Bstatic", "-lstdc++", "-Wl,-Bdynamic", "-static-libgcc",
      "-ldl", "-lpthread", "-lm"
    )

def systemCfltk: Seq[String] =
  scala.sys.env.get("CFLTK_LIB_DIR") match
    case Some(dir) => Seq(s"-L$dir", s"-Wl,-rpath,$dir", "-lcfltk")
    case None =>
      import scala.sys.process.*
      val pc = scala.util.Try(Seq("pkg-config", "--libs", "cfltk").!!(ProcessLogger(_ => ()))).toOption
      pc.map(_.trim.split("\\s+").toSeq.filter(_.nonEmpty)).getOrElse(Seq("-lcfltk"))

lazy val native = Seq(
  nativeConfig := {
    val c = nativeConfig.value
    c.withMode(Mode.debug)
      .withMultithreading(true)
      .withLinkingOptions(c.linkingOptions ++ fltkLinking.value)
  }
)

// Layer 1: raw C bindings, generated from the cfltk headers (tools/bindgen).
// Like Rust's fltk-sys: unsafe, 1:1 with C, no dependencies.
lazy val sys = project
  .in(file("modules/fltk-sys"))
  .enablePlugins(ScalaNativePlugin)
  .settings(native, name := "fltk-sys")

// Layer 2: idiomatic, synchronous Scala API (like Rust's fltk crate).
// Safe memory/ownership, but GUI-thread-confined. No effect library.
lazy val core = project
  .in(file("modules/fltk-core"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(sys)
  .settings(native, name := "fltk-core")

// Layer 3: cats-effect + fs2. Thread-safe IO API, Resources, event Streams.
lazy val effect = project
  .in(file("modules/fltk-effect"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(core)
  .settings(
    native,
    name := "fltk-effect",
    libraryDependencies ++= Seq(
      "org.typelevel" %% "cats-effect" % catsEffectVersion,
      "co.fs2"        %% "fs2-core"    % fs2Version
    )
  )

// Layer 3's test kit: assertions, offscreen pixels, and what a person does
// (type, pick, answer a dialog) for tests of fltk-effect UIs, plus
// cats-effect's TestControl for logic with timers. The fp examples' checks
// use it.
lazy val effectTestkit = project
  .in(file("modules/fltk-effect-testkit"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(effect)
  .settings(
    native,
    name := "fltk-effect-testkit",
    // TestControl only: scalacheck (its generators) brings a test-interface
    // that conflicts with Scala Native's own.
    libraryDependencies += ("org.typelevel" %% "cats-effect-testkit" % catsEffectVersion)
      .excludeAll(ExclusionRule("org.scalacheck"))
  )

// --- runnable examples --------------------------------------------------------
lazy val demo = project // the FP version: streams + model/update/view
  .in(file("examples/demo"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(effect)
  .settings(native, publish / skip := true)

lazy val plain = project // the same kind of app with callbacks + mutable state
  .in(file("examples/plain"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(core)
  .settings(native, publish / skip := true)

lazy val soak = project // 5-minute leak/stability test of fltk-core
  .in(file("examples/soak"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(core)
  .settings(native, sharedExamples, publish / skip := true)

lazy val stress = project // threading/GC torture test
  .in(file("examples/stress"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(effect)
  .settings(native, publish / skip := true)

// fp-style ports (cats-effect + fs2 over fltk-effect) of some of the
// core-style examples below, to compare the two side by side
// (docs/FP-VS-CORE.md).
//   sbt "fp/run --list"   sbt "fp/run sevenguis/counter"   examples/fp/smoke.sh
lazy val fp = project
  .in(file("examples/fp"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(effect, effectTestkit, learn) // learn: checks of the fp tutorial programs
  .settings(
    native,
    sharedExamples,
    commonExamples,
    publish / skip := true,
    // registers every `object X extends FpExample` (like `upstream` does)
    Compile / sourceGenerators += Def.task {
      val src = (Compile / scalaSource).value
      val Obj = """(?m)^object\s+(\w+)\s+extends\s+(?:harness\.)?(?:FpExample|EffectRegression)\b""".r
      val Pkg = """(?m)^package\s+([\w.]+)""".r
      val found = (src ** "*.scala").get().flatMap { f =>
        val text = IO.read(f)
        val pkg  = Pkg.findFirstMatchIn(text).map(_.group(1))
        Obj.findAllMatchIn(text).map(m => pkg.fold("")(_ + ".") + m.group(1))
      }.sorted
      val out = (Compile / sourceManaged).value / "harness" / "FpExamples.scala"
      IO.write(out,
        "// GENERATED by build.sbt from `object X extends FpExample`. Do not edit.\n" +
        "package harness\n\nobject FpExamples:\n  val all: List[FpExample] = List(\n" +
        found.map(f => s"    _root_.$f").mkString(",\n") + "\n  )\n")
      Seq(out)
    }.taskValue
  )

// Examples ported from fltk-rs, cfltk and other FLTK bindings, in one binary.
//   sbt "upstream/run --list"     sbt "upstream/run rs/hello_button"
//   examples/upstream/smoke.sh    runs them all briefly (CI-style check)
// Every `object X extends Example` is registered by the generator below.
// Recipes and tutorial steps for the manual: each file (or tutorial step
// directory) is a standalone program, `object X: def main` (or an
// `FltkApp` for the fp ones), using only the library. Run one with examples/learn/run.sh; their checks are in
// upstream's `learn` package, which drives them from outside.
lazy val learn = project
  .in(file("examples/learn"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(core, effect)
  .settings(native, publish / skip := true)

// The ported programs, each a standalone `object X: def main` using only
// fltk-core, with the license header of the file it was ported from. Run one
// with examples/ports/run.sh; their checks are upstream's `object XCheck
// extends Example`s, which drive them from outside under the name `x`.
lazy val ports = project
  .in(file("examples/ports"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(core)
  .settings(native, commonExamples, publish / skip := true)

lazy val upstream = project
  .in(file("examples/upstream"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(effect, learn, ports)
  .settings(
    native,
    sharedExamples,
    publish / skip := true,
    Compile / sourceGenerators += Def.task {
      val src = (Compile / scalaSource).value
      val Obj = """(?m)^object\s+(\w+)\s+extends\s+(?:harness\.)?Example\b""".r
      val Pkg = """(?m)^package\s+([\w.]+)""".r
      def snake(s: String) = s.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase
      val Doc = """(?s)/\*\*((?:(?!\*/).)*)\*/\s*(?:private\s+)?object\s+(\w+)\s+extends\s+(?:harness\.)?Example\b""".r
      def clean(d: String) =
        d.linesIterator.map(_.trim.stripPrefix("*").trim).mkString("\n").trim
      // A check of a ported program (`object XCheck` in package p) is named
      // after the program p.X, and described by the program's doc comment.
      val portsSrc = (ports / Compile / scalaSource).value
      val ProgDoc = """(?s)/\*\*((?:(?!\*/).)*)\*/\s*object\s+(\w+)\s*:""".r
      val found = (src ** "*.scala").get().flatMap { f =>
        val text = IO.read(f)
        val pkg  = Pkg.findFirstMatchIn(text).map(_.group(1))
        val docs = Doc.findAllMatchIn(text).map(m => m.group(2) -> clean(m.group(1))).toMap
        Obj.findAllMatchIn(text).map { m =>
          val obj  = m.group(1)
          val fqn  = pkg.fold("")(_ + ".") + obj
          val prog = Option.when(obj.endsWith("Check") && obj != "Check")(obj.stripSuffix("Check"))
            .map(p => pkg.fold("")(_.replace('.', '/') + "/") + p + ".scala")
            .filter(p => (portsSrc / p).isFile)
          val name = pkg.fold("")(_.replace('.', '/') + "/") + snake(prog.fold(obj)(_ => obj.stripSuffix("Check")))
          val file = src.toPath.relativize(f.toPath).toString
          val doc  = prog.flatMap { p =>
            val progObj = obj.stripSuffix("Check")
            ProgDoc.findAllMatchIn(IO.read(portsSrc / p)).find(_.group(2) == progObj).map(d => clean(d.group(1)))
          }.getOrElse(docs.getOrElse(obj, ""))
          (name, fqn, doc, file, prog.getOrElse(""))
        }
      }.sortBy(_._1)
      def lit(s: String) = "\"" + s.flatMap {
        case '"'  => "\\\""
        case '\\' => "\\\\"
        case '\n' => "\\n"
        case '$'  => "$"
        case c    => c.toString
      } + "\""
      val out = (Compile / sourceManaged).value / "harness" / "Examples.scala"
      IO.write(out,
        "// GENERATED by build.sbt from `object X extends Example`. Do not edit.\n" +
        "package harness\n\nobject Examples:\n  val all: List[(String, Example)] = List(\n" +
        found.map((n, f, _, _, _) => s"""    "$n" -> _root_.$f""").mkString(",\n") + "\n  )\n" +
        "  /** The doc comment of each example (its description) and its file under src/main/scala. */\n" +
        "  val docs: Map[String, (String, String)] = Map(\n" +
        found.map((n, _, d, file, _) => s"""    "$n" -> (${lit(d)}, ${lit(file)})""").mkString(",\n") + "\n  )\n" +
        "  /** For checks of ported programs: the program's file under examples/ports/src/main/scala. */\n" +
        "  val programs: Map[String, String] = Map(\n" +
        found.collect { case (n, _, _, _, p) if p.nonEmpty => s"""    "$n" -> ${lit(p)}""" }.mkString(",\n") + "\n  )\n")
      Seq(out)
    }.taskValue
  )

lazy val root = project
  .in(file("."))
  .aggregate(sys, core, effect, effectTestkit, demo, plain, stress, soak, learn, ports, upstream, fp)
  .settings(publish / skip := true)
