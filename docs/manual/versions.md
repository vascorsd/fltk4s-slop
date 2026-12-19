# Versions and older documentation

## What this library targets

| Component | Version | Pinned source |
|---|---|---|
| FLTK | 1.4.5 | [`a4b9c297`](https://github.com/fltk/fltk/tree/a4b9c2975a2d67435300e3f96a02c751dc458a04) |
| cfltk | 1.5.24 | [`f14494e8`](https://github.com/MoAlyousef/cfltk/tree/f14494e87eb772bdb9eb6cc1881e949218f41f6e), the copy vendored in the `fltk-sys` 1.5.24 crate |
| fltk-rs | 1.5.24 | [`fbc13b49`](https://github.com/fltk-rs/fltk-rs/tree/fbc13b491ac5a4d2030cefde61d6659f714cedc4) |
| Scala | 3.10.1 | |
| Scala Native | 0.5.13 | |
| sbt | 2.1.3 | |
| cats-effect / fs2 | 3.7.1 / 3.16.0 | |

The prebuilt libraries are for macOS on arm64 only, and have no OpenGL: `GlWindow` and `GlutWindow`
are left out of `fltk-core` (their `fltk-sys` declarations exist but can't be linked). Strictly, the FLTK commit is the head of `branch-1.4`, 9 commits after the
`release-1.4.5` tag, with fixes for FLTK #1546, #1569 and #1583; fltk-rs 1.5.24 pins the same
("Update FLTK to latest branch 1.4"). cfltk builds FLTK with its `fltk.patch`, which only touches
`src/Fl_win32.cxx`, so on macOS this is plain FLTK 1.4.5 plus those fixes
([Findings](../FINDINGS.md)). `native/fetch.sh` downloads exactly these versions and checks their
sha256 sums ([Building and running](getting-started.md)).

## Reading documentation written for other versions

Most FLTK documentation, tutorials and answers online were written for FLTK 1.3, and most fltk-rs
material for older fltk-rs releases. The concepts carry over, but details differ. What to watch for:

### FLTK 1.3 material

- **Widgets that didn't exist.** [`Flex`](api:Flex) (`Fl_Flex`) and [`Grid`](api:Grid) (`Fl_Grid`)
  are new in FLTK 1.4, as is [`Terminal`](api:Terminal) (`Fl_Terminal`): FLTK's `CHANGES.txt` lists
  all three as new classes in 1.4.0. FLTK 1.3 code lays out with `Fl_Pack`, `resizable()` and hand-computed
  coordinates.
- **Box types.** FLTK 1.4 added box types, and in 1.4 the number 56 is `_FL_OXY_UP_BOX` and
  `FL_FREE_BOXTYPE` is 68. cfltk's and fltk-rs's box type enums still stop at FLTK 1.3, so their numbers
  are wrong from 56 on. [`BoxType`](api:BoxType) here is generated from FLTK 1.4's `Enumerations.H` and
  checked against it ([Findings 4.4](../FINDINGS.md#44-box-types-stop-at-fltk-13-in-cfltk-and-fltk-rs)).
  `Shortcut.Buttons` is `0x1f000000` in 1.4, not `0x7f000000`.
- **Timers need the event loop.** Since 1.4.0, timeouts on macOS and Windows go through FLTK's own
  timer list, so they fire only while the event loop runs (`Fl::wait` or `Fl::run`). Code that started
  a timer and waited without running the loop worked in 1.3 on those platforms and doesn't now
  (FLTK's migration guide, `documentation/src/migration_1_4.dox` in the FLTK sources).
- **Preferences.** On Linux, 1.4 stores preference files under `~/.config/`, and adds locale-independent
  roots with an `_L` suffix (`USER_L`, `SYSTEM_L`) (same guide).
- **New calls.** `Fl::callback_reason()` ([`App.callbackReason`](api:App.callbackReason)), screen
  scaling with Cmd/Ctrl +/−/0 ([`App.keyboardScreenScaling`](api:App.keyboardScreenScaling)), and others
  marked `\since 1.4.0` in FLTK's headers.
- **Window constructors.** As in 1.3, only `Fl_Window(w, h)` resets the current group. The
  `(x, y, w, h)` constructor joins it. This library's `Window(w, h, title)` behaves like the former
  ([Gotchas](gotchas.md#a-window-created-inside-another-windows-group)).
- **Scaling and HiDPI.** FLTK 1.4 scales the whole UI per screen. Images keep their full-resolution
  data and are scaled when drawn ([Images](concepts-images.md#size-displayed-and-data)).

The FLTK 1.4 manual is in the FLTK sources under `documentation/src` (Doxygen `.dox` files), and online
at [fltk.org/doc-1.4](https://www.fltk.org/doc-1.4/). Its "Migrating Code from FLTK 1.3 to 1.4"
appendix lists the incompatible changes.

### fltk-rs material

- **The fltk-rs book** ([fltk-rs.github.io/fltk-book](https://fltk-rs.github.io/fltk-book/Home.html))
  and older blog posts may describe earlier fltk-rs releases. Method names have changed over time, and
  this library follows fltk-rs 1.5.24. Where a name was renamed, the Scala code sometimes keeps both
  (`Flex.fixed` and its older name `setSize`, `layout` and `recalc`).
- **Flex defaults.** fltk-rs's `Flex::new` makes a row; FLTK's `Fl_Flex` is a column. This library
  follows fltk-rs ([Findings 8.6](../FINDINGS.md#86-fl_flex-defaults-differ-between-fltk-and-fltk-rs-binding-pitfall)).
- **Channels.** fltk-rs's `app::channel` shares one global queue between all channels, and a `recv`
  that pops a message of another type drops it (fltk-rs `fltk/src/app/channel.rs:94-104` at the pinned
  commit). Here each channel has its own queue ([`Channel`](api:Channel)), so nothing is lost.
- **Changing widgets from worker threads.** The fltk-rs book changes widgets from worker threads and
  then calls `awake` (`src/Animations.md` in the fltk-book repository), and fltk-rs maintainers suggest
  the same ([fltk-rs#1580](https://github.com/fltk-rs/fltk-rs/issues/1580)). This library allows FLTK
  calls only on the GUI thread, so move such code into [`App.execute`](api:App.execute) or a timer
  ([Threads and the event loop](concepts-threading.md)).
- **Known fltk-rs bugs** that this library avoids: `XbmImage::load` always fails
  ([Findings 3.3](../FINDINGS.md#33-tiled-and-xbm-images-report-fail-fltk-behaviour-affects-fltk-rs)),
  and `remove_modify_callback` never removes anything
  ([Findings 6.2](../FINDINGS.md#62-rusts-remove_modify_callback-can-never-remove-anything-fltk-rs-bug)).
- **Rust-specific advice** about lifetimes, `Box::leak` or `unsafe` doesn't apply. This library's
  answers are in [Ownership and deletion](concepts-ownership.md) and
  [Strings and C memory](concepts-strings-memory.md).

[Findings section 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation) collects the tips
from the fltk-rs book and FAQ, the FLTK 1.4 manual and Greg Ercolano's FLTK cheat page that still
apply to FLTK 1.4.5 and fltk-rs 1.5, and the tests that check them.

### cfltk

cfltk has no manual of its own: its headers (`include/cfltk/*.h`) and sources (`src/*.cpp`) are the
documentation. The [API reference](api-guide.md) shows, for each function this library calls, the
C++ code cfltk runs. Functions cfltk 1.5.24 doesn't have are listed in
[Findings 9](../FINDINGS.md#9-missing-from-cfltk-1524-no-c-function).

## Upgrading

The regression tests in `upstreambugs/` assert that known cfltk and FLTK bugs are still there, so they
fail when an upgrade fixes one: the workaround can then go. The enum check (`tools/bindgen` compiles
the values against FLTK's `Enumerations.H`) catches renumbered constants. The
[Journal](../JOURNAL.md) explains how to regenerate the bindings and verify everything.
