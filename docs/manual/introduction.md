# Introduction

> [!WARNING]
> **This code was generated entirely by AI. No human has reviewed or edited it.**
>
> AI agents produced everything in this repository, the manual included. They mechanically translated
> existing open-source work into Scala: FLTK, cfltk, fltk-rs and the other bindings whose examples were
> ported. Then they iterated until it compiled and the tests passed. No copyright is claimed on any of
> it. Rights in the source material stay with its authors, under their licenses. Anything original is
> public domain under CC0-1.0. [Licenses and notices](../../NOTICE.md) lists every source and its license.
> This is a learning project and a proof of concept. Expect bugs, and check anything before you rely on it.

**scala-native-fltk** lets you write desktop GUIs in [Scala Native](https://scala-native.org/) with
[FLTK](https://www.fltk.org/), the small, fast C++ toolkit. It doesn't wrap FLTK's C++ directly.
It goes through [cfltk](https://github.com/MoAlyousef/cfltk), the C API that Rust's
[fltk-rs](https://github.com/fltk-rs/fltk-rs) is built on, and its design follows fltk-rs.
If you know fltk-rs, most names will look familiar.

The book is meant to be enough on its own. It covers:

- how to use the library, in a tutorial and a set of recipes;
- how it works: ownership, threads, C memory, drawing;
- what goes wrong, in the gotchas chapter, built from the bug and quirk list in [Findings](../FINDINGS.md);
- an API reference generated from the source. It shows, for each Scala method, the cfltk C function it calls,
  the matching `fltk-sys` binding, and the C++ that cfltk runs.

## Versions

| Piece | Version |
|---|---|
| FLTK | 1.4.5, through cfltk's prebuilt static libraries |
| cfltk | 1.5.24, the version bundled with fltk-sys 1.5.24 |
| fltk-rs (the API model) | 1.5.24 |
| Scala / Scala Native | 3.10.1 / 0.5.13 |
| sbt / JDK (build only) | 2.1.3 / 25 |
| cats-effect / fs2 (fp layer only) | 3.7.1 / 3.16.0 |
| Platform | macOS on Apple Silicon (arm64) only |

Outside material written for FLTK 1.3 or for older fltk-rs releases can be out of date.
[Versions and older documentation](versions.md) lists the differences known so far.

## The layers

```text
 your app
    |
 fltk-effect   cats-effect + fs2: IO, Resource, Stream          package fltk.effect
    |
 fltk-core     typed, synchronous, GUI-thread-confined           package fltk
    |          (like Rust's `fltk` crate)
 fltk-sys      raw @extern bindings, 1:1 with cfltk's C API      package fltk.sys
    |          (like Rust's `fltk-sys` crate, generated)
 cfltk         C API over FLTK (prebuilt static library)
    |
 FLTK 1.4      the C++ toolkit
```

Each layer depends only on the layer below it, and the build enforces that. Most programs use
`fltk-core`. Some use `fltk-effect` on top of it. You drop down to `fltk-sys` only for something
core doesn't wrap. [The three layers](layers.md) explains each layer and follows one call from top to bottom.

## A taste

A complete program, based on fltk-rs's `hello_button` example: a window with a text and a button that
changes it. Copy it into a project that depends on `fltk-core`, or run it from this repository with
`examples/learn/run.sh hello.HelloButton`.

<!-- snippet: ../../examples/learn/src/main/scala/hello/HelloButton.scala -->
```scala
package hello

import fltk.*

/** A window with a text area and a button; clicking the button changes the text. */
object HelloButton:
  def main(args: Array[String]): Unit =
    val window = Window(100, 100, 400, 300, "Hello")
    val frame  = Frame(0, 0, 400, 200, "")
    val button = Button(160, 210, 80, 40, "Click me!")
    window.end()
    window.show()
    button.setCallback(_ => frame.label = "Hello World!")
    App.run()
```

![The first program after a click](../screenshots/learn_hello_hello_button.png)

The same program in the fp layer, where widgets are `Resource`s and clicks are a `Stream`
(`examples/learn/run.sh hello.HelloButtonFp`). The [fp tutorial](tutorial-fp.md) covers it.

<!-- snippet: ../../examples/learn/src/main/scala/hello/HelloButtonFp.scala -->
```scala
package hello

import cats.effect.{IO, Resource}
import fltk.effect.*

/** The same program with the fp layer: the widgets are Resources (deleted
  * when `use` ends) and the button's clicks are a Stream that sets the label.
  */
object HelloButtonFp extends FltkApp.Simple:
  def run(gui: Gui): IO[Unit] =
    val ui = for
      window <- gui.window(fltk.Window(100, 100, 400, 300, "Hello"))
      frame  <- window.frame(0, 0, 400, 200)
      button <- window.button(160, 210, 80, 40, "Click me!")
      _      <- Resource.eval(window.show)
      clicks <- button.subscribeCallbacks(_ => "Hello World!")
    yield (window, frame, clicks)
    ui.use { (window, frame, clicks) =>
      // Until the window is closed, every click sets the frame's label.
      IO.race(window.closeRequested, clicks.through(frame.labels).compile.drain).void
    }
```

## Where to go next

- New here: [Building and running](getting-started.md), then the tutorial, starting at
  [A first window](tutorial-first-window.md).
- Coming from fltk-rs or FLTK C++: [Names](concepts-names.md) and
  [How to read the reference](api-guide.md).
- Looking for something that works already: the [Examples catalog](../EXAMPLES.md) has about 210 runnable,
  self-checking programs. [Recipes](recipes.md) points to the right one for common tasks.
- Hit something strange: [Gotchas](gotchas.md) and [Findings](../FINDINGS.md).
