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

lazy val stress = project // threading/GC torture test
  .in(file("examples/stress"))
  .enablePlugins(ScalaNativePlugin)
  .dependsOn(effect)
  .settings(native, publish / skip := true)

lazy val root = project
  .in(file("."))
  .aggregate(sys, core, effect, demo, plain, stress)
  .settings(publish / skip := true)
