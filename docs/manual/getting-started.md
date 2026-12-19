# Building and running

## What you need

- A Mac with Apple Silicon (arm64). The only prebuilt libraries the build links against are
  cfltk/FLTK for `aarch64-apple-darwin`. The flags are in [build.sbt](../../build.sbt).
- A JDK (25 is used) and sbt 2 (2.1.3 is used). The JVM only runs the build. The programs are native binaries.
- The clang toolchain from the Xcode command-line tools, which Scala Native needs to link.
- `curl` and `shasum`, used once to download the native pieces.

## Step 1: fetch the native pieces

```sh
native/fetch.sh
```

[native/fetch.sh](../../native/fetch.sh) downloads two things, each pinned by version and sha256:

- cfltk 1.5.24's prebuilt static libraries (`libcfltk`, `libfltk`, `libfltk_images`, ...), extracted to
  `native/lib/static-aarch64-apple-darwin/`. fltk-sys's `fltk-bundled` feature downloads the same files.
- The fltk-sys 1.5.24 crate, extracted to `native/fltk-sys-1.5.24/`. It holds the cfltk headers and
  sources, and FLTK's sources and documentation. The binding generator reads the headers. This book's
  API reference reads them too, along with cfltk's `.cpp` files.

Both directories are gitignored. The script leaves anything already extracted alone, so running it
again is harmless.

## Step 2: build

```sh
sbt --batch "clean; compile"
```

sbt 2 separates commands with `;`. The build has these projects ([build.sbt](../../build.sbt)):

| Project | Directory | What it is |
|---|---|---|
| `sys` | `modules/fltk-sys` | raw C bindings (package `fltk.sys`) |
| `core` | `modules/fltk-core` | the typed, synchronous API (package `fltk`) |
| `effect` | `modules/fltk-effect` | cats-effect + fs2 layer (package `fltk.effect`) |
| `plain` | `examples/plain` | a small callbacks-and-mutable-state app |
| `demo` | `examples/demo` | the same kind of app, Elm-style with streams |
| `learn` | `examples/learn` | recipes, tutorial steps and first programs, each a standalone program (`examples/learn/run.sh recipes.Calculator`) |
| `upstream` | `examples/upstream` | 146 ported examples, 51 regression tests and the checks of the `learn` programs, one binary |
| `fp` | `examples/fp` | fp-style versions of the ports, plus fltk-effect regression tests |
| `stress` | `examples/stress` | threading/GC torture test |
| `soak` | `examples/soak` | 5-minute leak and stability test |

## Step 3: run something

```sh
sbt plain/run       # callbacks + mutable state: examples/plain
sbt demo/run        # streams -> Msg -> pure update -> view: examples/demo
```

The two programs build the same kind of greeter window, in the two styles:
[Plain.scala](../../examples/plain/src/main/scala/Plain.scala) and
[Demo.scala](../../examples/demo/src/main/scala/Demo.scala).

The ported examples are all in one binary. List them, then run one by name:

```sh
sbt "upstream/run --list"
sbt "upstream/run rs/editor"
sbt "upstream/run fltktest/hello"

sbt "fp/run --list"            # the fp versions
```

Example names are `<package>/<snake_case object name>`. For example, `rs/hello_button` is the object
`HelloButton` in [examples/upstream/src/main/scala/rs/](../../examples/upstream/src/main/scala/rs/).
The [Examples catalog](../EXAMPLES.md) lists each one with its origin, license and screenshot.

## Your own program

Start a project the way `plain` is set up in [build.sbt](../../build.sbt): enable `ScalaNativePlugin`,
depend on `core` (or on `effect` for the fp layer), and reuse the `native` settings. Those settings link
the FLTK libraries and turn on multithreading. The `learn` project is the smallest such setup, and its
programs (`examples/learn/src/main/scala`) are complete templates to copy. A program needs only a
`main` that builds widgets and calls `App.run()`:

```scala
import fltk.*

object Plain:
  def main(args: Array[String]): Unit =
    App.setScheme(Scheme.Gtk)
    val win   = Window(340, 200, "Plain FLTK: callbacks + mutable state")
    // ... widgets ...
    win.end()
    win.show()
    App.run() // returns when the last window is closed/hidden
```

(Shortened from [Plain.scala](../../examples/plain/src/main/scala/Plain.scala).)

> [!NOTE]
> `import fltk.*` shadows Scala's `sys` package with `fltk.sys`. Write `scala.sys.exit(...)`,
> not `sys.exit(...)`.

## Checking that everything works

Every example has a `selfTest()` that drives its UI (clicks, typing, menu picks) and checks the result.
The smoke scripts run each example in its own process for about a second, and fail if anything throws,
including inside an FLTK callback:

```sh
examples/upstream/smoke.sh            # all core examples and regression tests
examples/upstream/smoke.sh 'rs/'      # a subset, by regex
SKIP_LINK=1 examples/upstream/smoke.sh 'regress/'   # reuse the binary already linked

examples/fp/smoke.sh                  # fp examples + fltk-effect regression tests
examples/fp/fp-compare.sh             # fp and core versions must draw identical screenshots

SCALANATIVE_MAX_HEAP_SIZE=32m sbt stress/run   # threading/GC torture test (~15 s)
sbt soak/run                          # 5 minutes; SOAK_SECONDS changes that
```

> [!WARNING]
> These tests open real windows on your desktop. Run them when nobody is using the mouse or keyboard
> and the screen is awake. Focus and hover change what gets drawn, so screenshots can differ otherwise.

The soak test builds and deletes about 190 windows a second while worker threads post GUI work. It
fails if any registry in `fltk.Diagnostics.counts` doesn't return to its baseline, or if memory keeps
growing after warm-up.

## Regenerating the bindings

You only need this if you change [tools/bindgen](../../tools/bindgen):

```sh
scala-cli run tools/bindgen -- native/fltk-sys-1.5.24/cfltk/include \
  modules/fltk-sys/src/main/scala/fltk/sys modules/fltk-core/src/main/scala/fltk
```

The generator writes `fltk-sys` (every cfltk function as an `@extern` method), `fltk-core`'s
[ops.scala](../../modules/fltk-core/src/main/scala/fltk/ops/ops.scala), `widgets.scala`, `images.scala` and
`enums.scala`. [The three layers](layers.md) describes each of them.

## Regenerating this book

```sh
python3 -I tools/gen-book.py
```

The generator uses the Python standard library only. It reads `docs/manual/*.md`, the Scala sources and
the cfltk sources, writes `docs/book/`, and fails if any link it writes doesn't resolve.
