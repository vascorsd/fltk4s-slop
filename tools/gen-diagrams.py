#!/usr/bin/env python3
# SPDX-License-Identifier: CC0-1.0
"""Draws the manual's diagrams: docs/diagrams/*.svg.

Run with `python3 -I tools/gen-diagrams.py`. The output is deterministic, so rerunning it shows no
diff unless this file changed. tools/gen-book.py inlines the SVGs into the book pages, where they
take the colours of the reader's theme (`var(--fg)` and friends). Opened on their own (GitHub, an
image viewer) they fall back to light or dark colours following the system.

Every diagram describes code in this repository; the comment above each one says where to check it.
The script refuses text that would overflow its box (an estimate: 7.2 px per character at 13 px).
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs", "diagrams")

# Colours of the four worlds plus the cats-effect pool. Mid-tone strokes and translucent fills read
# on light and dark backgrounds alike.
WORLDS = {
    "scala": ("#2f9e5f", "rgba(47,158,95,.14)"),
    "cabi": ("#c98a1b", "rgba(201,138,27,.16)"),
    "cpp": ("#3b7dd8", "rgba(59,125,216,.14)"),
    "os": ("#8a63d2", "rgba(138,99,210,.15)"),
    "pool": ("#1f9aa6", "rgba(31,154,166,.14)"),
    "plain": ("var(--dg-muted)", "var(--dg-code)"),
}

STYLE = """
svg.dg { --dg-fg: var(--fg, #1f2328); --dg-muted: var(--muted, #57606a); --dg-line: var(--border, #c9d1d9);
  --dg-code: var(--code-bg, rgba(127,127,127,.10)); font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Helvetica, Arial, sans-serif; }
@media (prefers-color-scheme: dark) {
  svg.dg { --dg-fg: var(--fg, #e6edf3); --dg-muted: var(--muted, #9ba2aa); --dg-line: var(--border, #3d444d); }
}
svg.dg text { fill: var(--dg-fg); font-size: 13px; }
svg.dg .b { font-weight: 600; }
svg.dg .h { font-weight: 700; font-size: 14px; }
svg.dg .m { fill: var(--dg-muted); font-size: 12px; }
svg.dg .c { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: 12px; }
svg.dg .n { font-weight: 700; font-size: 12px; fill: #fff; }
svg.dg .ln { stroke: var(--dg-fg); stroke-width: 1.4; fill: none; }
svg.dg .lnm { stroke: var(--dg-muted); stroke-width: 1.2; fill: none; }
svg.dg .dash { stroke-dasharray: 5 4; }
svg.dg .grid { stroke: var(--dg-line); stroke-width: 1; fill: none; }
"""

CHAR_W = {"": 7.2, "b": 7.6, "h": 8.2, "m": 6.6, "c": 7.25, "n": 7.0}


def esc(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace('"', "&quot;")


def width_of(s, cls):
    key = cls.split()[0] if cls else ""
    return len(s) * CHAR_W.get(key, 7.2)


class Svg:
    def __init__(self, name, w, h, title):
        self.name, self.w, self.h, self.title = name, w, h, title
        self.parts = []
        self.problems = []

    # -- primitives ---------------------------------------------------------------------------
    def text(self, x, y, s, cls="", anchor="start", limit=None):
        if limit is not None and width_of(s, cls) > limit:
            self.problems.append("%s: text too wide (%.0f > %.0f): %r" % (self.name, width_of(s, cls), limit, s))
        w = width_of(s, cls)
        left = x if anchor == "start" else x - w / 2 if anchor == "middle" else x - w
        if left < 2 or left + w > self.w - 2:
            self.problems.append("%s: text leaves the canvas: %r" % (self.name, s))
        a = "" if anchor == "start" else ' text-anchor="%s"' % anchor
        c = ' class="%s"' % cls if cls else ""
        self.parts.append('<text x="%g" y="%g"%s%s>%s</text>' % (x, y, c, a, esc(s)))

    def rect(self, x, y, w, h, world="plain", rx=8, dash=False, stroke_w=1.5):
        stroke, fill = WORLDS[world]
        d = ' stroke-dasharray="5 4"' if dash else ""
        self.parts.append('<rect x="%g" y="%g" width="%g" height="%g" rx="%g" fill="%s" stroke="%s" stroke-width="%g"%s/>'
                          % (x, y, w, h, rx, fill, stroke, stroke_w, d))

    def box(self, x, y, w, h, world, lines, align="middle", pad=10, dash=False):
        """A box with lines of (text, class) centred vertically."""
        self.rect(x, y, w, h, world, dash=dash)
        lh = 17
        top = y + h / 2 - (len(lines) * lh) / 2 + 12.5
        for i, (s, cls) in enumerate(lines):
            tx = x + w / 2 if align == "middle" else x + pad
            self.text(tx, top + i * lh, s, cls, anchor=align if align == "middle" else "start", limit=w - 2 * pad + 2)

    def line(self, pts, cls="ln", arrow=True, dash=False):
        d = "M" + " L".join("%g %g" % p for p in pts)
        c = cls + (" dash" if dash else "")
        m = ' marker-end="url(#ah-%s)"' % self.name if arrow else ""
        self.parts.append('<path d="%s" class="%s"%s/>' % (d, c, m))

    def num(self, x, y, n, world="plain"):
        stroke, _ = WORLDS[world]
        self.parts.append('<circle cx="%g" cy="%g" r="9" fill="%s"/>' % (x, y, stroke if world != "plain" else "#6e7781"))
        self.text(x, y + 4, str(n), "n", anchor="middle")

    def raw(self, s):
        self.parts.append(s)

    # -- output -------------------------------------------------------------------------------
    def render(self):
        head = ('<svg xmlns="http://www.w3.org/2000/svg" class="dg" viewBox="0 0 %d %d" width="%d" height="%d" '
                'role="img" aria-labelledby="t-%s">\n<title id="t-%s">%s</title>\n<style>%s</style>\n'
                '<defs><marker id="ah-%s" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" '
                'orient="auto-start-reverse"><path d="M0 0 L10 5 L0 10 z" fill="var(--dg-fg)"/></marker></defs>\n'
                % (self.w, self.h, self.w, self.h, self.name, self.name, esc(self.title), STYLE, self.name))
        return head + "\n".join(self.parts) + "\n</svg>\n"


# =================================================================================================
# 1. The four worlds. Sources: modules/fltk-sys (the @extern declarations), cfltk's include/cfltk
#    (extern "C" functions over FLTK classes), FLTK's Fl_Group (children deleted with the group),
#    FLTK's src/Fl_cocoa.mm (autorelease pools around event handling, docs/FINDINGS.md 1.11).
# =================================================================================================
def worlds():
    s = Svg("worlds", 900, 474, "The four worlds a click or a call passes through")
    s.text(20, 26, "Four worlds, four kinds of memory", "h")
    s.text(220, 50, "What lives here", "b")
    s.text(560, 50, "Who frees its memory", "b")
    rows = [
        ("scala", "Scala (Scala Native)", "fltk-core, fltk-effect",
         ["Handles (Button, Window), closures,", "Strings, the registries"],
         ["The garbage collector, once unreachable.", "It never frees C or C++ memory."]),
        ("cabi", "C ABI (cfltk)", "extern \"C\" functions",
         ["Fl_Button_new, Fl_Button_set_label, ...", "opaque pointers, C function pointers"],
         ["Nothing of its own. Some functions return", "malloc'd strings: the caller frees them."]),
        ("cpp", "C++ (FLTK 1.4.5)", "the toolkit",
         ["Fl_Window, Fl_Button, ... in a tree:", "each widget belongs to its parent group"],
         ["new and delete. Deleting a group", "deletes its children."]),
        ("os", "Operating system", "macOS: Cocoa",
         ["NSWindow, NSView, events,", "fonts, the screen"],
         ["Reference counting and autorelease pools,", "drained around each event FLTK handles."]),
    ]
    y = 64
    for world, name, sub, what, who in rows:
        s.rect(20, y, 860, 84, world)
        s.text(36, y + 36, name, "b", limit=170)
        s.text(36, y + 56, sub, "m", limit=170)
        for i, t in enumerate(what):
            s.text(220, y + 36 + i * 18, t, limit=320)
        for i, t in enumerate(who):
            s.text(560, y + 36 + i * 18, t, limit=310)
        y += 96
    s.text(20, 464, "Calls go down through these layers; callbacks come back up as C function pointers.", "m")
    return s


# =================================================================================================
# 2. One call down: `button.label = "Hi"`. Sources: docs/manual/layers.md ("One call through every
#    layer"), modules/fltk-core/src/main/scala/fltk/Widget.scala (label_=),
#    modules/fltk-core/src/main/scala/fltk/ops/ops.scala, cfltk include/cfltk/cfl_macros.h
#    (WIDGET_DEFINE: LOCK(self->copy_label(title))).
# =================================================================================================
def call_down():
    s = Svg("call-down", 900, 520, "What button.label = \"Hi\" does in each layer")
    s.text(20, 26, "One call, top to bottom: button.label = \"Hi\"", "h")
    steps = [
        ("scala", "fltk-core: Widget.label_=", ["check(): GUI thread? widget still alive?",
                                                "Zone { toCString(\"Hi\") }: 3 bytes outside the GC heap"],
         "A dead handle throws WidgetDeletedException here,", "before any C code runs."),
        ("scala", "fltk-core: ops.set_label", ["fltk.ops.Fl_Button.set_label(raw, cstr)",
                                               "picks the C symbol for this widget's class"],
         "Generated: one ops object per cfltk type.", ""),
        ("cabi", "fltk-sys: @extern Fl_Button_set_label", ["a declaration: the linker binds it", "to cfltk's C function"],
         "Raw pointers in, nothing checked.", ""),
        ("cabi", "cfltk: Fl_Button_set_label", ["LOCK(self->copy_label(title))", "takes FLTK's lock, calls C++"],
         "Defined by the WIDGET_DEFINE macro.", ""),
        ("cpp", "FLTK: Fl_Widget::copy_label", ["copies \"Hi\" into memory FLTK owns,", "marks the widget for redraw"],
         "Not every setter copies: constructors keep", "the pointer (FINDINGS 2.1)."),
    ]
    y = 46
    for i, (world, title, lines, n1, n2) in enumerate(steps):
        s.box(40, y, 470, 70, world, [(title, "b")] + [(t, "c") for t in lines], align="start", pad=16)
        s.num(40, y + 12, i + 1, world)
        s.text(540, y + 30, n1, "m", limit=350)
        if n2:
            s.text(540, y + 48, n2, "m", limit=350)
        if i < len(steps) - 1:
            s.line([(275, y + 70), (275, y + 86)])
        y += 86
    s.box(40, y + 4, 470, 40, "scala", [("Zone ends: the 3 bytes are freed. FLTK has its own copy.", "")], align="start", pad=16)
    s.num(40, y + 16, 6, "scala")
    return s


# =================================================================================================
# 3. Ownership. Sources: modules/fltk-core/src/main/scala/fltk/Widget.scala (Registry.addOwn,
#    set_deletion_callback), Callbacks.scala (Registry: LongMap from C++ address to handle;
#    ownDeleted), FLTK's Fl_Group::~Fl_Group / clear() (deletes children).
# =================================================================================================
def ownership():
    s = Svg("ownership", 900, 470, "Who owns what: the C++ widget tree, the registry and the Scala handles")
    s.text(20, 26, "C++ owns the widgets; Scala holds handles to them", "h")
    # C++ side
    s.rect(20, 44, 400, 330, "cpp", rx=10)
    s.text(36, 68, "C++ heap (FLTK)", "b")
    s.box(150, 86, 140, 40, "cpp", [("Fl_Window", "c")])
    s.box(150, 170, 140, 40, "cpp", [("Fl_Flex", "c")])
    s.box(50, 262, 140, 40, "cpp", [("Fl_Button", "c")])
    s.box(250, 262, 140, 40, "cpp", [("Fl_Input", "c")])
    s.line([(220, 126), (220, 170)])
    s.line([(200, 210), (130, 262)])
    s.line([(240, 210), (310, 262)])
    s.text(228, 152, "owns", "m")
    s.text(36, 330, "Deleting a group deletes its children.", "m", limit=370)
    s.text(36, 350, "Each one's destructor calls our deletion callback.", "m", limit=370)
    # Scala side: the registry and the handles, both in the GC heap
    s.rect(470, 44, 410, 330, "scala", rx=10)
    s.text(486, 68, "GC heap (Scala)", "b")
    s.box(490, 80, 370, 66, "scala", [("Registry (GUI thread only)", "b"),
                                      ("LongMap: C++ address -> handle", "c"),
                                      ("entry removed by the deletion callback", "m")])
    handles = [("win: Window", 186), ("flex: Flex", 230), ("btn: Button", 274), ("input: Input", 318)]
    for label, yy in handles:
        s.box(500, yy, 150, 32, "scala", [(label, "c")])
    s.line([(530, 146), (530, 186)])
    s.text(540, 170, "strong refs while the C++ object lives", "m")
    s.text(668, 210, "Each handle holds:", "m")
    s.text(668, 228, "the C++ address,", "m")
    s.text(668, 246, "its closures,", "m")
    s.text(668, 264, "a 'deleted' flag.", "m")
    s.line([(500, 290), (390, 284)], cls="lnm", dash=True)
    s.text(412, 312, "address only", "m")
    # Bottom notes
    s.text(20, 404, "Dropping btn in Scala does not delete the Fl_Button; keeping btn does not keep it alive.", "")
    s.text(20, 426, "Deleting win deletes all four C++ objects, removes all four registry entries,", "")
    s.text(20, 446, "and marks all four handles dead: using one throws WidgetDeletedException.", "")
    return s


# =================================================================================================
# 4. A click going up. Sources: Widget.scala (setCallbackFn: ops.set_callback(q, Callbacks.onCallback,
#    null)), Callbacks.scala (onCallback, guard, lookup), FLTK's Fl_Widget::do_callback, macOS event
#    delivery in src/Fl_cocoa.mm.
# =================================================================================================
def click():
    lanes = [("os", "macOS"), ("cpp", "FLTK (C++)"), ("cabi", "C function pointer"),
             ("scala", "fltk-core"), ("scala", "your closure")]
    gap = 14

    def cx(i):
        return 20 + i * (182 + 8) + 182 / 2

    steps = [
        (0, ["mouse button up", "NSEvent queued"]),
        (1, ["Fl::wait gets it,", "Fl_Button::handle", "(FL_RELEASE)"]),
        (1, ["do_callback(): calls", "the stored pointer"]),
        (2, ["Callbacks.onCallback", "(one for all widgets,", "data = null)"]),
        (3, ["guard: depth += 1,", "catch everything"]),
        (3, ["Registry.get(address)", "-> the Button handle"]),
        (4, ["btn.label = \"Clicked\"", "(a call down again)"]),
        (3, ["return to FLTK;", "an exception goes to", "App.onError, never to C"]),
        (1, ["redraws the button", "later in the loop"]),
    ]
    bottom = 84 + sum(18 * len(lines) + 10 + gap for _, lines in steps)
    s = Svg("click", 980, bottom + 40, "What happens when a button is clicked")
    s.text(20, 26, "A click, bottom to top", "h")
    lw, x0 = 182, 20
    for i, (world, name) in enumerate(lanes):
        x = x0 + i * (lw + 8)
        s.rect(x, 44, lw, bottom - 44, world, rx=8)
        s.text(x + lw / 2, 66, name, "b", anchor="middle", limit=lw - 10)
    y = 84
    prev = None
    for k, (lane, lines) in enumerate(steps):
        h = 18 * len(lines) + 10
        bx = cx(lane) - 88
        s.box(bx, y, 176, h, lanes[lane][0], [(t, "m" if j else "") for j, t in enumerate(lines)])
        s.num(bx, y, k + 1, lanes[lane][0])
        if prev is not None:
            px, py = prev
            if px == lane:
                s.line([(cx(lane), py), (cx(lane), y)])
            else:
                s.line([(cx(px), py), (cx(px), y + h / 2), (cx(lane) + (-88 if lane > px else 88), y + h / 2)])
        prev = (lane, y + h)
        y += h + gap
    s.text(20, bottom + 24, "C only ever holds the widget's address and one static function pointer, never a pointer into the GC heap.", "m")
    return s


# =================================================================================================
# 5. A widget's life. Sources: Widget.scala (constructor registering, delete(): Fl_delete_widget
#    when Callbacks.depth > 0, markDeleted), Callbacks.scala (onDeleted runs in the C++ destructor),
#    docs/FINDINGS.md 8.1 and 8.7.
# =================================================================================================
def lifecycle():
    s = Svg("lifecycle", 900, 520, "The life of a widget created from Scala")
    s.text(20, 26, "The life of a widget created from Scala", "h")
    s.box(20, 50, 260, 64, "scala", [("Button(10, 10, 80, 30, \"OK\")", "c"),
                                     ("C++ object + handle + registry entry", "m")])
    s.box(320, 50, 260, 64, "cpp", [("alive, in its parent group", "b"), ("callbacks, hooks, drawing", "m")])
    s.line([(280, 82), (320, 82)])
    # three ways to die
    s.box(20, 160, 260, 64, "scala", [("btn.delete()", "c"), ("outside any callback", "m")])
    s.box(320, 160, 260, 64, "cpp", [("parent deleted or clear()", "c"), ("FLTK deletes the children", "m")])
    s.box(620, 160, 260, 64, "scala", [("btn.delete()", "c"), ("inside a callback", "m")])
    s.line([(450, 114), (150, 160)], cls="lnm")
    s.line([(450, 114), (450, 160)], cls="lnm")
    s.line([(450, 114), (750, 160)], cls="lnm")
    s.box(620, 254, 260, 72, "cpp", [("handle dead at once;", ""), ("Fl::delete_widget queues it", "c"),
                                     ("until the loop runs again", "m")])
    s.line([(750, 224), (750, 254)])
    s.box(170, 254, 410, 72, "cpp", [("C++ destructor runs", "b"), ("Widget_Derived calls the deletion callback", "m"),
                                     ("(Callbacks.onDeleted)", "c")])
    s.line([(150, 224), (250, 254)])
    s.line([(450, 224), (450, 254)])
    s.line([(620, 300), (580, 300)])
    s.text(598, 344, "next Fl::wait", "m")
    s.box(170, 356, 410, 72, "scala", [("Registry.ownDeleted(address)", "c"),
                                       ("entry removed; handle marked dead;", "m"),
                                       ("closures dropped; onDelete listeners run", "m")])
    s.line([(375, 326), (375, 356)])
    s.box(170, 446, 410, 56, "scala", [("Handle: isDeleted = true, any use throws", ""),
                                       ("the GC frees it once your code drops it", "m")])
    s.line([(375, 428), (375, 446)])
    s.text(620, 470, "Widgets FLTK created itself carry an", "m")
    s.text(620, 486, "Fl_Widget_Tracker instead; their death", "m")
    s.text(620, 502, "is noticed the next time they are used.", "m")
    return s


# =================================================================================================
# 6. Threads. Sources: modules/fltk-core/src/main/scala/fltk/App.scala (execute, drain with an
#    autorelease pool, Fl_awake, executionContext), modules/fltk-effect/.../Gui.scala (exec =
#    IO(thunk).evalOn(App.executionContext)), Hub.scala (publish: snapshot then unsafeOffer),
#    docs/FINDINGS.md 1.1 (@blocking).
# =================================================================================================
def threads():
    s = Svg("threads", 900, 540, "How the cats-effect pool and the GUI thread talk")
    s.text(20, 26, "Two kinds of threads, two queues", "h")
    s.rect(20, 44, 420, 470, "pool", rx=10)
    s.text(36, 68, "cats-effect pool (any number of threads)", "b")
    s.rect(460, 44, 420, 470, "cpp", rx=10)
    s.text(476, 68, "GUI thread (the main thread: FLTK's loop)", "b")
    # IO -> GUI
    s.text(36, 100, "Your IO asks for GUI work", "b")
    s.box(40, 112, 380, 54, "pool", [("gui.exec { btn.label = \"x\" }", "c"), ("= IO(thunk).evalOn(App.executionContext)", "m")])
    s.box(40, 182, 380, 54, "pool", [("App.execute(task)", "c"), ("queue.add(task); Fl_awake() once", "m")])
    s.line([(230, 166), (230, 182)])
    s.box(480, 112, 380, 54, "cpp", [("Fl_wait_for(forever)", "c"), ("sleeps: @blocking, the GC doesn't wait for it", "m")])
    s.box(480, 182, 380, 54, "cpp", [("drain(): for each task", "c"), ("autorelease pool push, run, pop", "m")])
    s.line([(420, 209), (480, 139)])
    s.line([(670, 166), (670, 182)])
    s.box(40, 252, 380, 40, "pool", [("the fiber resumes with the result", "")])
    s.line([(480, 222), (420, 272)])
    # GUI -> IO
    s.text(36, 330, "The GUI reports an event", "b")
    s.box(480, 342, 380, 54, "cpp", [("FLTK runs a widget callback", ""), ("Hub.publish(e): snapshot(e) now", "c")])
    s.box(480, 412, 380, 54, "cpp", [("UnboundedQueue.unsafeOffer", "c"), ("no blocking, no Dispatcher", "m")])
    s.line([(670, 396), (670, 412)])
    s.box(40, 412, 380, 54, "pool", [("Stream.fromQueueNoneTerminated", "c"), ("your stream pulls it", "m")])
    s.line([(480, 439), (420, 439)])
    s.text(36, 492, "The UI never waits for the pool, and the pool reaches", "m")
    s.text(36, 508, "FLTK only through the task queue.", "m")
    s.text(476, 492, "Snapshots run at once: event data is only", "m")
    s.text(476, 508, "valid while the callback runs.", "m")
    return s


# =================================================================================================
# 7. Strings. Sources: docs/manual/concepts-strings-memory.md, modules/fltk-core/src/main/scala/
#    fltk/NativeStrings.scala (strdup, takeMalloced, borrowed), Widget.scala (label_= with Zone;
#    constructors get null then copy_label).
# =================================================================================================
def strings():
    s = Svg("strings", 900, 430, "How strings cross between Scala and C")
    s.text(20, 26, "Strings crossing the boundary", "h")
    s.text(20, 54, "What C does with the pointer", "b")
    s.text(340, 54, "What fltk-core does", "b")
    rows = [
        ("cpp", ["copies it during the call", "label, tooltip, dialogs"], "scala",
         ["Zone { toCString(s) }: freed", "right after the call"]),
        ("cpp", ["keeps the pointer", "constructors, column widths, fonts"], "scala",
         ["constructors get null, then copy_label;", "otherwise a malloc'd copy we free later (fonts: never)"]),
        ("cpp", ["keeps it and may free() it", "menu item labels"], "scala",
         ["a malloc'd copy, so FLTK's free()", "is valid"]),
        ("cabi", ["returns malloc'd text", "TextBuffer.text, selection"], "scala",
         ["copy into a String, then", "Fl_free_str (takeMalloced)"]),
        ("cpp", ["returns a borrowed pointer", "label, Input.value"], "scala",
         ["copy into a String at once", "(it changes with the widget)"]),
    ]
    y = 66
    for w1, l1, w2, l2 in rows:
        s.box(20, y, 290, 58, w1, [(l1[0], "b"), (l1[1], "m")], align="start", pad=14)
        s.box(340, y, 540, 58, w2, [(l2[0], ""), (l2[1], "m")], align="start", pad=14)
        s.line([(310, y + 29), (340, y + 29)], cls="lnm")
        y += 68
    s.text(20, 418, "A Scala String lives in the GC heap and is freed once unreachable: C never gets a pointer into it.", "m")
    return s


DIAGRAMS = [worlds, call_down, ownership, click, lifecycle, threads, strings]


def main():
    os.makedirs(OUT, exist_ok=True)
    problems = []
    written = []
    for f in DIAGRAMS:
        s = f()
        problems += s.problems
        path = os.path.join(OUT, s.name + ".svg")
        data = s.render()
        old = open(path, encoding="utf-8").read() if os.path.exists(path) else None
        if old != data:
            with open(path, "w", encoding="utf-8") as fh:
                fh.write(data)
            written.append(s.name)
    for p in problems:
        print("gen-diagrams: " + p, file=sys.stderr)
    if problems:
        sys.exit(1)
    print("gen-diagrams: %d diagrams, %d changed%s" % (len(DIAGRAMS), len(written),
                                                      (": " + ", ".join(written)) if written else ""))


if __name__ == "__main__":
    main()
