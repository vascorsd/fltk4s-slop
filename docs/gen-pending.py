#!/usr/bin/env python3 -I
"""Regenerates docs/PENDING-EXAMPLES.md: the port status of every program in
FLTK's own test/ and examples/ directories: each .cxx, and each FLUID .fl that
is a program by itself (it defines main(), and no .cxx uses it).

    python3 -I docs/gen-pending.py   (writes docs/PENDING-EXAMPLES.md)

Run it from the repository root, after native/fetch.sh (it reads the FLTK
sources vendored in the fltk-sys crate). "ported" is derived from the
examples' `def source` (`harness.Source.fltk("test/x.cxx")`, directly or as
what another port was derived from); everything else that isn't simply
pending is in the tables below, with the reason.
"""
import contextlib
import io
import os
import sys
import re
from collections import Counter

FLTK = "native/fltk-sys-1.5.24/cfltk/fltk"
EXAMPLES = "examples/upstream/src/main/scala"
PORTS = "examples/ports/src/main/scala"
COMMIT = "a4b9c2975a2d67435300e3f96a02c751dc458a04"

# Same program (or same demo, same widgets and behaviour) already ported from
# another source: not ported again.
COVERED = {
    "test/clock.cxx": "`fltkhs/clock`",
    "examples/chart-simple.cxx": "`rs/charts` (a chart and a choice switching its type)",
    "examples/grid-simple.cxx": "`go/grid` (same 3x3 grid and buttons)",
    "examples/howto-flex-simple.cxx": "`rs/flex`, `rs/hello_flex`",
    "examples/howto-simple-svg.cxx": "`rs/hello_svg` (SVG from a string, as a box image)",
    "examples/table-simple.cxx": "`rs/table` (same 30x26 table, A-Z headers)",
    "examples/tabs-simple.cxx": "`rs/tabs`",
    "examples/wizard-simple.cxx": "`rs/wizard` (three pages, next/prev)",
}

# Can't be ported with cfltk 1.5.24 / this build.
BLOCKED = {
    "examples/cairo-draw-x.cxx": "needs Cairo, which the prebuilt cfltk libraries don't include",
    "test/cairo_test.cxx": "needs Cairo, which the prebuilt cfltk libraries don't include",
    "examples/howto-add_fd-and-popen.cxx": "cfltk has no `Fl::add_fd`",
    "examples/howto-parse-args.cxx": "cfltk has no `Fl::args(argc, argv, i, cb)`, `Fl::arg` or `Fl::help`",
    "test/list_visuals.cxx": "X11 only: lists the display's visuals with Xlib calls, and on other systems shows an alert saying so",
    "examples/animgifimage.cxx": "cfltk's `Fl_Anim_GIF_Image` has no `frames()`, `image(frame)`, `frame_x/y`, `frame_uncache` or `canvas()` setter (FINDINGS §9); it also takes its GIF from the command line",
    "examples/animgifimage-play.cxx": "cfltk's `Fl_Anim_GIF_Image` has no `frames()`, `frame(n)` or `canvas()` setter, so frames can't be stepped to (FINDINGS §9); it also takes its GIF from the command line",
    "examples/animgifimage-resize.cxx": "cfltk's `Fl_Anim_GIF_Image` has no `canvas()` setter, so a resized copy can't be animated, nor `frames()`, `frame_x/y`, `frame_uncache` or `min_delay` (FINDINGS §9); it also takes its GIF from the command line",
    "test/forms.cxx": "shows all 18 Forms objects, and 4 of them are not in cfltk: `Fl_FormsBitmap`, `Fl_FormsText`, `Fl_Positioner`, `Fl_Timer` (FINDINGS §9)",
}

# Not standalone programs.
NOT_A_PROGRAM = {
    "test/shadow_variables.cxx": "compile-only check of the public headers",
    "test/resize-arrows.cxx": "helper widgets for the resize examples; ported as `fltktest/ResizeArrows.scala`",
    "test/CubeMain.cxx": "main() of the OpenGL cube demo (FLUID UI + OpenGL)",
    "test/unittests.cxx": "main() of FLTK's unit-test runner; the tests are the `unittest_*.cxx` modules",
}

# Not to be ported: CLAUDE.md's safety rule (examples run unconstrained on a
# real desktop; no processes, network or clipboard).
SKIP = {
    "test/demo.cxx": "runs the other test programs with `system()`",
    "test/clipboard.cxx": "reads and follows the system clipboard: that is the program",
    "examples/table-sort.cxx": "fills its table from a shell command (`popen`)",
    "test/terminal.fl": "runs the commands typed in its command field (`popen`)",
}

# Portable, but a port must leave something out or redirect it.
SAFETY_NOTES = {
    "test/blocks.cxx": "safety: saves scores with `Fl_Preferences` in the user's settings folder; a port must use a temp dir. Its sound calls CoreAudio, ALSA or Win32 directly; a port leaves it out",
    "test/sudoku.cxx": "safety: saves its settings and game with `Fl_Preferences` in the user's settings folder; a port must use a temp dir. Its sound calls CoreAudio, ALSA or Win32 directly; a port leaves it out",
    "test/preferences.fl": "safety: writes `Fl_Preferences` in the user's settings folder; a port must use a temp dir. It shows its window with argv; a port must not pass it",
    "test/grid_dialog.cxx": "safety: a button copies the text to the clipboard; the self-test must not press it",
    "test/handle_keys.cxx": "safety: a button copies the text to the clipboard; the self-test must not press it",
    "test/fonts.cxx": "safety: Save writes a file the user picks; the self-test must not save",
    "test/editor.cxx": "safety: Save writes a file the user picks; the self-test must not save. Its Edit menu cuts, copies and pastes through the clipboard; the self-test must not pick those. It loads files named on the command line (argv) or sent by the desktop (`fl_open_callback`); a port must not",
    "test/device.cxx": "safety: prints, or writes PDF, PostScript or SVG files (the file name is picked by the user or the print dialog); the self-test must not. Its Fl_Copy_Surface operation copies to the clipboard; a port must leave it out",
    "test/pixmap_browser.cxx": "safety: prints, or writes an SVG file the user picks; the self-test must not",
    "test/mandelbrot.cxx": "safety: a hidden button prints (`Fl_Printer`, Ctrl-P); the self-test must not press it. Closing the window exits the program (`exit(0)`). It parses argv (`Fl::args`); a port must not",
    "test/keyboard.cxx": "safety: it shows its window with argv; a port must not pass it",
    "test/tabs.fl": "safety: \"cancel\" and \"OK\" exit the program (`exit()`); the self-test must not press them. It shows its window with argv; a port must not pass it",
    "test/tree.fl": "safety: a button reads an `Fl_Preferences` file the user picks (read only); a port leaves it out (cfltk has no `Fl_Tree::load`)",
    "test/file_chooser.cxx": "safety: its PDF and PostScript previews run Ghostscript (`fl_system`) and write files in the home directory; a port must leave them out",
    "test/utf8.cxx": "safety: reads a starting code point from the command line (argv); a port must not",
    "examples/howto-drag-and-drop.cxx": "safety: `Fl::copy(..., 0)` fills FLTK's drag-and-drop buffer; on macOS only clipboard 1 is the system clipboard (`Fl_cocoa.mm`, `Fl_Cocoa_Screen_Driver::copy`)",
}
# A pending program that matches one of these and isn't listed above gets a
# "check" note, so a new FLTK version can't add an unsafe program silently.
# `(?:fl_)?`: FLTK's wrappers (`fl_system`, `fl_fopen`) too; `\b` alone misses them.
UNSAFE = re.compile(r"\b(?:fl_)?system\(|\bpopen\(|\bfork\(|\bexec[lv]p?e?\(|Fl::copy\(|Fl::paste\(|\bsocket\(|Fl_Preferences|\b(?:fl_)?fopen\(|savefile|Fl_Printer|Fl_PostScript|Fl_SVG_File_Surface")

# The header's first sentence, where it says little or is wrong.
DESCRIPTIONS = {
    "test/rotated_text.cxx": "Rotated text demo (its header says \"Label test program\")",
    "test/checkers.cxx": "Checkers game",
    "test/unittests.cxx": "Unit test runner",
    "test/CubeMain.cxx": "main() of the CubeView demo",
    "examples/fluid-callback.fl": "A complete FLTK program written in FLUID: a button with a virtual callback method",
    "test/fast_slow.fl": "Slider callbacks on every move vs. only on release",
    "test/inactive.fl": "activate() / deactivate() on a group of widgets",
    "test/radio.fl": "Button types: radio, round, check, light and return buttons",
    "test/resize.fl": "Buttons that move, grow and shrink their window",
    "test/tabs.fl": "Fl_Tabs compared with Fl_Wizard",
    "test/tree.fl": "Fl_Tree test program: every option of the tree and its items",
    "test/valuators.fl": "Every valuator class, with its types",
    "test/terminal.fl": "Fl_Terminal test program",
    "test/preferences.fl": "Fl_Preferences demo: settings kept between runs",
}
UNITTEST = "module of FLTK's `test/unittests` program; needs its test framework"


def ported_paths():
    """FLTK paths named by some example's `def source`, -> example names."""
    found = {}
    for root, _, files in os.walk(EXAMPLES):
        for f in files:
            if not f.endswith(".scala"):
                continue
            src = open(os.path.join(root, f), encoding="utf-8").read()
            pkg = os.path.relpath(root, EXAMPLES).replace(os.sep, "/")
            objs = re.findall(r"(?m)^object\s+(\w+)\s+extends\s+(?:harness\.)?Example\b", src)
            for path in re.findall(r'harness\.Source\.fltk\("([^"]+)"\)', src):
                for o in objs or [f[:-6]]:
                    # named as build.sbt names it: a check `XCheck` of a
                    # ported program `X` takes the program's name
                    prog = o[:-5] if o.endswith("Check") and o != "Check" else None
                    if prog and os.path.isfile(os.path.join(PORTS, pkg, prog + ".scala")):
                        o = prog
                    snake = re.sub(r"([a-z0-9])([A-Z])", r"\1_\2", o).lower()
                    found.setdefault(path, set()).add(f"`{pkg}/{snake}`")
    return found


def describe(path, src):
    """The first paragraph of the leading comment, up to its first sentence.

    FLTK's sources start with `//`, a blank `//`, then a description, then
    the copyright. A .fl file has a `comment {...}` instead.
    """
    if path in DESCRIPTIONS:
        return DESCRIPTIONS[path]
    para = []
    if path.endswith(".fl"):
        m = re.search(r"(?m)^comment \{([^}]*)\}", src)
        para = [l.strip() for l in (m.group(1) if m else "").splitlines()]
    else:
        for line in src.splitlines():
            if not line.startswith("//"):
                break
            t = line[2:].strip()
            if not t or '"$Id' in t:
                if para:
                    break
                continue
            if t.startswith("Copyright"):
                break
            # The description's own lines: stop at a line that starts a new
            # thought (capital letter) after one that ended without a period.
            if para and not t[0].islower():
                break
            para.append(t)
    d = " ".join(p for p in para if p)
    d = re.sub(r"^\S+ -- ", "", d)  # "table-sort -- An example ..."
    d = re.sub(r"\s*(for|using) the Fast Light Tool Kit \(FLTK\)", "", d)
    m = re.match(r"(.+?[.!])(\s|$)", d)  # the first sentence
    if m and len(m.group(1)) > 15:
        d = m.group(1)
    if len(d) > 110:
        d = d[:107].rsplit(" ", 1)[0] + "..."
    return d.strip(" .").replace("|", "/") or "(no description line)"


def fluid_ui(directory, src):
    """The .fl files a .cxx uses: same base name, or an #included "x.h" with an x.fl."""
    return [inc + ".fl" for inc in re.findall(r'(?m)^\s*#\s*include\s+"(\w+)\.h"', src)
            if os.path.exists(os.path.join(directory, inc + ".fl"))]


def main():
    ported = ported_paths()
    rows = []
    for d in ("test", "examples"):
        directory = os.path.join(FLTK, d)
        names = sorted(os.listdir(directory))
        sources = {f: open(os.path.join(directory, f), errors="replace").read()
                   for f in names if f.endswith((".cxx", ".fl"))}
        used_fl = {fl for f, src in sources.items() if f.endswith(".cxx") for fl in fluid_ui(directory, src)}
        for f in names:
            if f.endswith(".fl"):
                # A FLUID file is a program by itself if it has an unnamed
                # function (FLUID makes it main()) and no .cxx goes with it.
                if (f[:-3] + ".cxx") in sources or f in used_fl or not re.search(r"(?m)^Function \{\}", sources[f]):
                    continue
            elif not f.endswith(".cxx"):
                continue
            path = f"{d}/{f}"
            src = sources[f]
            lines = src.count("\n")
            gl = bool(re.search(r"Fl_Gl_Window|<FL/gl\.h>|glut", src))
            fl_files = [f] if f.endswith(".fl") else sorted(set(fluid_ui(directory, src) + (
                [f[:-4] + ".fl"] if os.path.exists(os.path.join(directory, f[:-4] + ".fl")) else [])))
            if path in ported:
                status, note = "ported", ", ".join(sorted(ported[path]))
            elif path in COVERED:
                status, note = "covered", COVERED[path]
            elif path in BLOCKED:
                status, note = "blocked", BLOCKED[path]
            elif path in NOT_A_PROGRAM:
                status, note = "not a program", NOT_A_PROGRAM[path]
            elif path in SKIP:
                status, note = "skip (safety)", SKIP[path]
            elif f.startswith("unittest_"):
                status, note = "not a program", UNITTEST
            elif gl:
                status, note = "blocked", "OpenGL: the prebuilt cfltk libraries have no GL support"
            elif f.endswith(".fl"):
                status, note = "pending (FLUID)", "FLUID only (no .cxx): translate the .fl by hand"
            elif fl_files:
                status, note = "pending (FLUID)", "UI in " + ", ".join(f"`{x}`" for x in fl_files) + ": translate it by hand"
            elif lines <= 150:
                status, note = "pending", "easy"
            else:
                status, note = "pending", ""
            if status.startswith("pending"):
                hit = UNSAFE.search(src)
                extra = SAFETY_NOTES.get(path) or (hit and f"safety: check `{hit.group(0).rstrip('(')}` before porting")
                if extra:
                    note = f"{note}; {extra}" if note else extra
            rows.append((path, lines, describe(path, src), status, note))

    print("# FLTK's own test/ and examples/ programs: port status\n")
    print(f"GENERATED by `docs/gen-pending.py` from FLTK 1.4.5 [`{COMMIT[:8]}`](https://github.com/fltk/fltk/tree/{COMMIT})")
    print("as vendored by cfltk 1.5.24, and from the examples' `def source`. Do not edit by hand.\n")
    print("Statuses:")
    print("- **ported**: an example here was ported from it (directly or through another binding's port).")
    print("- **covered**: the same program or demo is already ported from another source, so it is not ported again.")
    print("- **blocked**: it needs something cfltk 1.5.24 or the prebuilt libraries lack.")
    print("- **not a program**: a helper, a unit-test module, or a compile check.")
    print("- **skip (safety)**: not to be ported: it runs processes or is about the clipboard (CLAUDE.md, \"Safety\").")
    print("- **pending**: not done yet (\"easy\" means 150 lines or fewer, no OpenGL, no FLUID). A \"safety\" note says")
    print("  what a port must leave out or redirect.")
    print("- **pending (FLUID)**: not done yet, and the UI (or the whole program) is a FLUID `.fl` file to translate by hand.\n")
    print("All are LGPL-2.0 with the FLTK exceptions (see ../NOTICE.md).\n")
    cnt = Counter(r[3] for r in rows)
    order = ["ported", "covered", "blocked", "not a program", "skip (safety)", "pending", "pending (FLUID)"]
    print("Summary: " + ", ".join(f"{cnt[k]} {k}" for k in order if cnt[k]) + f" ({len(rows)} programs).\n")
    print("| Program | Lines | What it is | Status | Notes |\n|---|---:|---|---|---|")
    for path, n, d, st, note in sorted(rows, key=lambda r: (order.index(r[3]), r[0])):
        print(f"| [`{path}`](https://github.com/fltk/fltk/blob/{COMMIT}/{path}) | {n} | {d} | {st} | {note} |")


if not os.path.isdir(os.path.join(FLTK, "test")):
    sys.exit(f"{FLTK} not found: run native/fetch.sh first (docs/PENDING-EXAMPLES.md left unchanged)")
# Written here, not through a shell redirect, so a failure can't leave an empty file.
OUT = "docs/PENDING-EXAMPLES.md"
buf = io.StringIO()
with contextlib.redirect_stdout(buf):
    main()
with open(OUT, "w") as f:
    f.write(buf.getvalue())
print(f"wrote {OUT}")
