# The three layers

The library has three sbt modules, and each depends only on the one below it. This mirrors fltk-rs:
`fltk-sys` here corresponds to the Rust crate `fltk-sys`, and `fltk-core` to the Rust crate `fltk`.
`fltk-effect` has no Rust counterpart.

| Layer | Package | Like | Thread rules | Memory rules |
|---|---|---|---|---|
| [fltk-sys](../../modules/fltk-sys/src/main/scala/fltk/sys) | `fltk.sys` | Rust `fltk-sys` | none: you take FLTK's lock yourself | none: raw pointers, `Zone`s, C strings |
| [fltk-core](../../modules/fltk-core/src/main/scala/fltk) | `fltk` | Rust `fltk` | every call checks it runs on the GUI thread | checked handles: using a deleted widget throws |
| [fltk-effect](../../modules/fltk-effect/src/main/scala/fltk/effect) | `fltk.effect` | none | any fiber: work is shifted to the GUI thread | widgets are `Resource`s, events are `Stream`s |

## fltk-sys: the C API, one to one

`fltk-sys` has about 10.4k `@extern` functions, one per cfltk C function, with the same names and
signatures. [tools/bindgen](../../tools/bindgen) generates it from cfltk's headers. The generator
expands cfltk's macros with `clang -E`, then turns each prototype into a Scala method. There is one
object per header. For example, [button.scala](../../modules/fltk-sys/src/main/scala/fltk/sys/button.scala)
is `object button`, generated from `cfl_button.h`:

```scala
@extern
object button:
  def Fl_Button_set_label(arg0: Ptr[Fl_Button], title: CString): Unit = extern
```

Each cfltk type (`Fl_Button`, `Fl_Window`, ...) is an opaque struct, declared in
[types.scala](../../modules/fltk-sys/src/main/scala/fltk/sys/types.scala). Functions that can block are
marked `@blocking`: event loops, modal dialogs, menu popups, drag and drop, and `Fl_lock`. The
garbage collector can then run while a thread waits inside C. [Threads and the event loop](concepts-threading.md)
explains why that matters.

Using this layer looks like C. Here is cfltk's `hello.c`, ported statement by statement
([source](../../examples/upstream/src/main/scala/cfltk/Hello.scala)):

```scala
import fltk.sys.*

def run(): Unit =
  fl.Fl_init_all()        // init all styles
  image.Fl_register_images() // necessary for image support
  fl.Fl_lock()            // necessary for multithreaded support
  val w = window.Fl_Window_new(100, 100, 400, 300, null)
  b = button.Fl_Button_new(160, 210, 80, 40, c"Click me") // string literal: static, fine to keep
  window.Fl_Window_end(w)
  window.Fl_Window_show(w)
  button.Fl_Button_set_callback(b, cb, null)
  fl.Fl_run()
```

`b` and `cb` (the callback, a `CFuncPtr2`) are fields of the example object; see the source.

Nothing is checked at this level: threads, lifetimes and string ownership are your responsibility.
The seven examples in [examples/upstream/src/main/scala/cfltk](../../examples/upstream/src/main/scala/cfltk)
and the [upstreambugs](../../examples/upstream/src/main/scala/upstreambugs) tests use it directly.

## fltk-core: typed, synchronous, checked

`fltk-core` (package `fltk`) is what most programs use. It reads like fltk-rs:

- One class per FLTK widget (77) and image type (15). Most are generated in
  [widgets.scala](../../modules/fltk-core/src/main/scala/fltk/widgets.scala) and
  [images.scala](../../modules/fltk-core/src/main/scala/fltk/images.scala).
- Family traits like Rust's `XxxExt`: [`GroupExt`](api:GroupExt), [`WindowExt`](api:WindowExt),
  [`ButtonExt`](api:ButtonExt), [`InputExt`](api:InputExt), [`MenuExt`](api:MenuExt),
  [`BrowserExt`](api:BrowserExt), [`ValuatorExt`](api:ValuatorExt), [`TableExt`](api:TableExt),
  [`DisplayExt`](api:DisplayExt).
- The rest of FLTK as objects and classes: [`App`](api:App) (the event loop, timers, threads),
  [`Draw`](api:Draw), [`Dialog`](api:Dialog), [`MenuItem`](api:MenuItem), [`TextBuffer`](api:TextBuffer),
  [`Tree`](api:Tree), [`Preferences`](api:Preferences), surfaces, channels.
- Every enum as an opaque `Int` with named constants ([enums.scala](../../modules/fltk-core/src/main/scala/fltk/enums.scala)):
  `Color.Red`, `Event.Push`, `Align.Left | Align.Inside`. A value without a name, such as cfltk's
  event 28 or a custom event, passes through unchanged.

Every call on a widget checks two things: that it runs on the GUI thread (otherwise it throws
`NotOnGuiThreadException`) and that the C++ widget still exists (otherwise it throws
`WidgetDeletedException`). A mistake becomes an exception instead of a crash.
[Ownership and deletion](concepts-ownership.md) has the details.

### How a core class reaches C: the `ops` objects

Generated code connects core to C. [ops.scala](../../modules/fltk-core/src/main/scala/fltk/ops/ops.scala)
has one trait per cfltk macro family (`WidgetOps` for `WIDGET_DECLARE`, `ButtonOps` for `BUTTON_DECLARE`,
`GroupOps`, `WindowOps`, ...) and one object per cfltk type that implements its families. Each
method forwards to that type's own C symbol:

```scala
object Fl_Button extends WidgetOps, ButtonOps:
  def set_label(arg0: Raw, title: CString): Unit = _root_.fltk.sys.button.Fl_Button_set_label(arg0, title)
```

A widget class gets its `ops` object from its companion ([widgets.scala](../../modules/fltk-core/src/main/scala/fltk/widgets.scala)):

```scala
final class Button private[fltk] (r: Raw, created: Boolean) extends Widget(r, fltk.ops.Fl_Button, created), ButtonExt:
  private[fltk] def buttonOps = fltk.ops.Fl_Button
object Button extends WidgetCompanion[Button](fltk.ops.Fl_Button, new Button(_, true))
```

So `Widget`'s methods are written once against `WidgetOps`, and a `Button` calls `Fl_Button_*`
functions while a `Window` (an alias of `DoubleWindow`) calls `Fl_Double_Window_*`. cfltk declares each function separately for each
type, so every call goes to the type's own symbol. Methods specific to one type live in hand-written
`<Class>Methods` traits, which the generator mixes in automatically. One example is
[`CheckButtonMethods`](api:CheckButtonMethods), which calls `Fl_Check_Button_is_checked` directly.

## One call through every layer

Here is what `button.label = "Hi"` does, from top to bottom.

**fltk-effect** ([Widget.scala](../../modules/fltk-effect/src/main/scala/fltk/effect/Widget.scala)).
If you use the fp layer, [`setLabel`](api:effect.Widget.setLabel) moves the work to the GUI thread:

```scala
def setLabel(s: String): IO[Unit]           = exec(_.label = s)
```

**fltk-core** ([Widget.scala](../../modules/fltk-core/src/main/scala/fltk/Widget.scala)).
[`Widget.label_=`](api:Widget.label_=) checks the handle (`p` throws if the widget was deleted or the
thread is wrong), copies the string into a temporary C string, and calls the family op:

```scala
/** The label. Setting it copies the string (FLTK's `copy_label`). */
final def label_=(s: String): Unit = { val q = p; Zone(ops.set_label(q, toCString(s))) }
```

**fltk-core/ops** ([ops.scala](../../modules/fltk-core/src/main/scala/fltk/ops/ops.scala)).
For a `Button`, `ops` is `fltk.ops.Fl_Button`, which forwards to the binding:

```scala
def set_label(arg0: Raw, title: CString): Unit = _root_.fltk.sys.button.Fl_Button_set_label(arg0, title)
```

**fltk-sys** ([button.scala](../../modules/fltk-sys/src/main/scala/fltk/sys/button.scala)).
[`Fl_Button_set_label`](sys:Fl_Button_set_label) is an `@extern` declaration, so the linker binds it to
cfltk's C symbol.

**cfltk** (`native/fltk-sys-1.5.24/cfltk/include/cfltk/cfl_macros.h`, after `native/fetch.sh`).
`cfl_button.h` declares it with `WIDGET_DECLARE(Fl_Button)`. The definition comes from the
`WIDGET_DEFINE` macro, which takes FLTK's lock and calls the C++ method:

```cpp
void widget##_set_label(widget *self, const char *title) {
    LOCK(self->copy_label(title));
}
```

**FLTK** runs `Fl_Widget::copy_label(const char*)`. It copies the string, so the temporary C string
can be freed right after the call. Not every setter copies, though. Constructors and some setters
keep the caller's pointer: see [Strings and C memory](concepts-strings-memory.md) and
[Findings §2.1](../FINDINGS.md#21-constructors-and-label-setters-keep-the-callers-pointer-cfltkfltk-behaviour-high).

The [API reference](api-guide.md) shows this chain for every core method. It is generated by
following the same steps mechanically.

## fltk-effect: IO, Resource, Stream

[`fltk.effect`](../../modules/fltk-effect/src/main/scala/fltk/effect) is built on cats-effect 3 and fs2 3:

- [`FltkApp`](api:effect.FltkApp) runs your program as an `IOApp`. FLTK's event loop takes the main
  thread, and your `IO` code runs on the cats-effect pool.
- [`Gui`](api:effect.Gui) is the capability to touch the GUI. [`gui.exec`](api:effect.Gui.exec) runs a
  thunk on the GUI thread. Everything else is built on it, and it also gives you the whole core API.
- [`Widget[W]`](api:effect.Widget) wraps any core widget `W`. It is created as a `Resource`, so it is
  deleted when the resource is released. Its callbacks and events are fs2 `Stream`s
  ([`callbacks`](api:effect.Widget.callbacks), [`events`](api:effect.Widget.events)).
- Modal dialogs are cancelable `IO`s.

[The fp layer tutorial](tutorial-fp.md) introduces it, and [Rules of the fp layer](concepts-fp-rules.md)
lists what it expects from you.

## Which layer should I use?

- **fltk-core** for most programs. It is the closest to fltk-rs and FLTK, and almost every example
  in this repo uses it.
- **fltk-effect** if your program is already cats-effect/fs2, or if you want the Elm-style
  model/update/view shape of [examples/demo](../../examples/demo/src/main/scala/Demo.scala). From there
  you can always reach the core API with `exec`.
- **fltk-sys** only for something core doesn't wrap, or for testing cfltk itself. Get a widget's
  pointer from core with [`Widget.raw`](api:Widget.raw) or [`Widget.widgetPtr`](api:Widget.widgetPtr),
  and keep to the GUI thread.
