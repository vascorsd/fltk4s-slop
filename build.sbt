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

// ---------------------------------------------------------------------------
// Linking against the prebuilt cfltk static libraries (macOS / aarch64).
// Mirrors fltk-sys' build/link.rs for target_os = "macos".
// ---------------------------------------------------------------------------
lazy val fltkLinking = Def.setting {
  val libDir = (ThisBuild / baseDirectory).value / "native/lib/static-aarch64-apple-darwin"
  Seq(
    s"-L$libDir",
    "-lcfltk", "-lfltk_images", "-lfltk_png", "-lfltk_jpeg", "-lfltk_z", "-lfltk",
    "-framework", "Carbon", "-framework", "Cocoa", "-framework", "ApplicationServices",
    "-framework", "UniformTypeIdentifiers", "-framework", "ScreenCaptureKit",
    "-lc++"
  )
}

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
  .settings(native, publish / skip := true)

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
  .dependsOn(effect)
  .settings(native, publish / skip := true)

// Examples ported from fltk-rs, cfltk and other FLTK bindings, in one binary.
//   sbt "upstream/run --list"     sbt "upstream/run rs/hello_button"
//   examples/upstream/smoke.sh    runs them all briefly (CI-style check)
// Every `object X extends Example` is registered by the generator below.
lazy val upstream = project
  .in(file("examples/upstream"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(effect)
  .settings(
    native,
    publish / skip := true,
    Compile / sourceGenerators += Def.task {
      val src = (Compile / scalaSource).value
      val Obj = """(?m)^object\s+(\w+)\s+extends\s+(?:harness\.)?Example\b""".r
      val Pkg = """(?m)^package\s+([\w.]+)""".r
      def snake(s: String) = s.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase
      val Doc = """(?s)/\*\*((?:(?!\*/).)*)\*/\s*(?:private\s+)?object\s+(\w+)\s+extends\s+(?:harness\.)?Example\b""".r
      def clean(d: String) =
        d.linesIterator.map(_.trim.stripPrefix("*").trim).mkString("\n").trim
      val found = (src ** "*.scala").get().flatMap { f =>
        val text = IO.read(f)
        val pkg  = Pkg.findFirstMatchIn(text).map(_.group(1))
        val docs = Doc.findAllMatchIn(text).map(m => m.group(2) -> clean(m.group(1))).toMap
        Obj.findAllMatchIn(text).map { m =>
          val fqn  = pkg.fold("")(_ + ".") + m.group(1)
          val name = pkg.fold("")(_.replace('.', '/') + "/") + snake(m.group(1))
          val file = src.toPath.relativize(f.toPath).toString
          (name, fqn, docs.getOrElse(m.group(1), ""), file)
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
        found.map((n, f, _, _) => s"""    "$n" -> _root_.$f""").mkString(",\n") + "\n  )\n" +
        "  /** The doc comment of each example (its description) and its file under src/main/scala. */\n" +
        "  val docs: Map[String, (String, String)] = Map(\n" +
        found.map((n, _, d, file) => s"""    "$n" -> (${lit(d)}, ${lit(file)})""").mkString(",\n") + "\n  )\n")
      Seq(out)
    }.taskValue
  )

lazy val root = project
  .in(file("."))
  .aggregate(sys, core, effect, demo, plain, stress, soak, upstream, fp)
  .settings(publish / skip := true)
