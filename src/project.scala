// Toolchain (checked against Maven Central, 2026-12-15):
//   Scala Native 0.5.13 is the latest release; 3.10.1 is the newest stable
//   Scala it publishes a scalalib for (3.10.2 is RC-only so far).
//   JVM 25 is the current LTS; it only runs the compiler/linker — the output
//   is a native binary.
//> using scala 3.10.1
//> using nativeVersion 0.5.13
//> using jvm 25
//> using platform scala-native
//> using nativeMultithreading true
//> using dep org.typelevel::cats-effect::3.7.1
//> using nativeMode debug

// ---------------------------------------------------------------------------
// Linking against the prebuilt cfltk static libraries (macOS / aarch64).
//
// Mirrors what fltk-sys' build/link.rs emits for target_os = "macos":
//   static: cfltk, fltk, fltk_images, fltk_png, fltk_jpeg, fltk_z
//   frameworks: Carbon, Cocoa, ApplicationServices,
//               UniformTypeIdentifiers (macOS >= 11), ScreenCaptureKit (>= 15)
//   plus the C++ runtime (FLTK and cfltk are C++).
// ---------------------------------------------------------------------------
//> using nativeLinking -L${.}/../native/lib/static-aarch64-apple-darwin
//> using nativeLinking -lcfltk -lfltk_images -lfltk_png -lfltk_jpeg -lfltk_z -lfltk
//> using nativeLinking -framework Carbon -framework Cocoa -framework ApplicationServices
//> using nativeLinking -framework UniformTypeIdentifiers -framework ScreenCaptureKit
//> using nativeLinking -lc++
