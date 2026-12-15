//> using scala 3.10.1
//> using nativeVersion 0.5.12
//> using platform scala-native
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
