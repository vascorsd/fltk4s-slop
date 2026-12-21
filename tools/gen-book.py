#!/usr/bin/env python3
"""Generates the manual: docs/manual/*.md (+ some docs/*.md) -> docs/book/*.html,
plus API reference pages parsed from the Scala sources and the cfltk sources.

    python3 -I tools/gen-book.py                # from the repository root
    python3 -I tools/gen-book.py --keep-going   # write even if links are broken (still exits 1)
    python3 -I tools/gen-book.py --no-cfltk     # without native/ (C++ columns left empty)
    python3 -I tools/gen-book.py --sync-snippets  # rewrite snippet blocks from their sources

Snippets: a code block right after `<!-- snippet: ../../examples/x/Y.scala#name -->` in a manual
page must equal the lines between `// ANCHOR: name` and `// ANCHOR_END: name` in that file, so the
manual shows code that compiles and passes its example's self-test. Without `#name`, the block is the
whole file minus the comment lines it starts with. An empty block (to be filled by --sync-snippets)
is the opening fence directly followed by the closing one. Local .svg images (the diagrams
from tools/gen-diagrams.py) are inlined so they take the theme's colours.

Python 3 standard library only. Output is deterministic (no timestamps) and uses
relative links only, so docs/book/index.html opens from file:// with no server.
It also works on GitHub Pages publishing the docs/ folder (docs/index.html
redirects to the book, docs/.nojekyll serves the files as they are); there
book.js points links outside docs/ to github.com.

What it reads:
  docs/manual/SUMMARY.md                 chapter order (see the comment in it)
  docs/manual/*.md, docs/*.md, NOTICE.md hand-written pages
  modules/fltk-core, modules/fltk-effect Scala sources -> API pages (members, scaladoc)
  modules/fltk-core/.../ops/ops.scala    Scala ops name -> fltk-sys function
  modules/fltk-sys/.../*.scala           fltk-sys functions, their module and cfltk header
  native/fltk-sys-1.5.24/cfltk/{include,src}   cfltk implementations -> the FLTK C++ they call
                                         (downloaded by native/fetch.sh; gitignored)

It fails (exit 1) if any link or anchor it emits doesn't resolve, if a snippet is stale,
or if an absolute machine path would be written.
"""

import html
import json
import os
import posixpath
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MANUAL = "docs/manual"
BOOK = "docs/book"
CORE_SRC = "modules/fltk-core/src/main/scala/fltk"
EFFECT_SRC = "modules/fltk-effect/src/main/scala/fltk/effect"
SYS_SRC = "modules/fltk-sys/src/main/scala/fltk/sys"
OPS_FILE = CORE_SRC + "/ops/ops.scala"
CFLTK = "native/fltk-sys-1.5.24/cfltk"

ERRORS = []


def err(msg):
    ERRORS.append(msg)


def read(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def exists(rel):
    return os.path.exists(os.path.join(ROOT, rel))


def esc(s):
    return html.escape(s, quote=True)


# ============================================================================
# Markdown -> HTML (the subset the manual uses)
# ============================================================================


def slugify(text, used):
    """GitHub-style heading anchor; `used` (a dict) makes them unique per page."""
    s = text.strip().lower()
    s = re.sub(r"[^\w\- ]", "", s, flags=re.UNICODE)
    s = s.replace(" ", "-")
    base = s
    n = used.get(base, 0)
    used[base] = n + 1
    return base if n == 0 else "%s-%d" % (base, n)


def strip_inline_md(text):
    """Heading text as GitHub sees it for the slug: no markup, link text only."""
    t = re.sub(r"!?\[([^\]]*)\]\([^)]*\)", r"\1", text)
    t = t.replace("`", "")
    t = re.sub(r"(\*\*|__)(.+?)\1", r"\2", t)
    t = re.sub(r"(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])", r"\1", t)
    return t


class Page:
    """One output page: its paths and what it needs resolved."""

    def __init__(self, out, src=None, title=""):
        self.out = out  # repo-relative output path, e.g. docs/book/x.html
        self.src = src  # repo-relative source path (for relative links), or None
        self.title = title
        self.anchors = set()
        self.headings = []  # (level, id, text) for the search index


class Md:
    """Converts Markdown to HTML for one page. `resolve(url) -> href` rewrites links."""

    def __init__(self, page, resolve, generated=False):
        self.page = page
        self.resolve = resolve
        self.generated = generated
        self.used = {}

    def local_svg(self, url):
        """The markup of a repository .svg image (for inlining), or None for anything else."""
        path = url.partition("#")[0]
        if not path.endswith(".svg") or re.match(r"^[a-z]+:", path):
            return None
        base = posixpath.dirname(self.page.src) if self.page.src else MANUAL
        f = os.path.join(ROOT, posixpath.normpath(posixpath.join(base, path)))
        if not os.path.isfile(f):
            return None  # resolve() reports the broken link
        with open(f, encoding="utf-8") as fh:
            svg = fh.read()
        return re.sub(r"^<\?xml[^>]*>\s*", "", svg).strip()

    # ---------------------------------------------------------------- inline --
    def inline(self, text):
        out = []
        i = 0
        n = len(text)
        buf = []
        held = []  # finished HTML (code, links...) kept out of the emphasis pass

        def flush():
            if buf:
                out.append(esc("".join(buf)))
                buf.clear()

        def hold(h):
            held.append(h)
            return "\x00%d\x00" % (len(held) - 1)

        while i < n:
            c = text[i]
            if c == "\\" and i + 1 < n and text[i + 1] in "\\`*_[]()#+-.!|<>{}~":
                buf.append(text[i + 1])
                i += 2
                continue
            if c == "`":
                j = i
                while j < n and text[j] == "`":
                    j += 1
                ticks = text[i:j]
                k = text.find(ticks, j)
                while k != -1 and k + len(ticks) < n and text[k + len(ticks)] == "`":
                    k = text.find(ticks, k + len(ticks) + 1)
                if k == -1:
                    buf.append(ticks)
                    i = j
                    continue
                flush()
                code = text[j:k]
                if code.startswith(" ") and code.endswith(" ") and code.strip():
                    code = code[1:-1]
                out.append(hold("<code>%s</code>" % esc(code)))
                i = k + len(ticks)
                continue
            if c == "[" or (c == "!" and i + 1 < n and text[i + 1] == "["):
                m = self.match_link(text, i)
                if m:
                    flush()
                    is_img, label, url, end = m
                    href = self.resolve(url)
                    svg = self.local_svg(url) if is_img else None
                    if svg is not None:
                        # Inlined, so the diagram takes the theme's colours (tools/gen-diagrams.py).
                        out.append(hold('<span class="diagram">%s</span>' % svg))
                    elif is_img:
                        out.append(hold('<img src="%s" alt="%s">' % (esc(href), esc(label))))
                    else:
                        out.append(hold('<a href="%s">%s</a>' % (esc(href), self.inline(label))))
                    i = end
                    continue
            if c == "{" and self.generated:
                m = re.match(r"\{#([^}\s]+)\}", text[i:])
                if m:
                    flush()
                    a = m.group(1)
                    if a in self.page.anchors:
                        err("%s: duplicate anchor #%s" % (self.page.out, a))
                    self.page.anchors.add(a)
                    out.append(hold('<span class="target" id="%s"></span>' % esc(a)))
                    i += m.end()
                    continue
            if c == "<":
                m = re.match(r"<(https?://[^>\s]+)>", text[i:])
                if m:
                    flush()
                    u = m.group(1)
                    out.append(hold('<a href="%s">%s</a>' % (esc(u), esc(u))))
                    i += m.end()
                    continue
            buf.append(c)
            i += 1
        flush()
        joined = self.emphasis("".join(out))
        return re.sub(r"\x00(\d+)\x00", lambda m: held[int(m.group(1))], joined)

    @staticmethod
    def match_link(text, i):
        is_img = text[i] == "!"
        j = i + 1 if is_img else i
        depth = 0
        k = j
        while k < len(text):
            if text[k] == "\\":
                k += 2
                continue
            if text[k] == "`":
                e = text.find("`", k + 1)
                if e == -1:
                    return None
                k = e + 1
                continue
            if text[k] == "[":
                depth += 1
            elif text[k] == "]":
                depth -= 1
                if depth == 0:
                    break
            k += 1
        if k >= len(text) or k + 1 >= len(text) or text[k + 1] != "(":
            return None
        label = text[j + 1 : k]
        p = k + 2
        depth = 1
        q = p
        while q < len(text):
            if text[q] == "(":
                depth += 1
            elif text[q] == ")":
                depth -= 1
                if depth == 0:
                    break
            q += 1
        if q >= len(text):
            return None
        url = text[p:q].strip()
        if " " in url:  # [x](url "title")
            url = url.split(" ", 1)[0]
        if not url or not label.strip():
            return None
        return is_img, label, url, q + 1

    @staticmethod
    def emphasis(s):
        s = re.sub(r"\*\*(?=\S)([\s\S]+?)(?<=\S)\*\*", r"<strong>\1</strong>", s)
        s = re.sub(r"(?<![\w*])__(?=\S)([\s\S]+?)(?<=\S)__(?![\w*])", r"<strong>\1</strong>", s)
        s = re.sub(r"(?<![\w*\\])\*(?=[^\s*])([\s\S]+?)(?<=[^\s*])\*(?![\w*])", r"<em>\1</em>", s)
        s = re.sub(r"(?<![\w_])_(?=[^\s_])([^_\n]+?)(?<=[^\s_])_(?![\w_])", r"<em>\1</em>", s)
        return s

    # ---------------------------------------------------------------- blocks --
    def convert(self, text):
        text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
        lines = text.replace("\t", "    ").split("\n")
        return self.blocks(lines)

    def heading(self, level, raw):
        m = re.match(r"^(.*?)\s*\{#([^}\s]+)\}\s*$", raw)
        if m:
            raw, hid = m.group(1), m.group(2)
        else:
            hid = slugify(strip_inline_md(raw), self.used)
        if hid in self.page.anchors:
            err("%s: duplicate anchor #%s" % (self.page.out, hid))
        self.page.anchors.add(hid)
        self.page.headings.append((level, hid, strip_inline_md(raw)))
        return '<h%d id="%s"><a class="anchor" href="#%s">%s</a></h%d>\n' % (
            level, esc(hid), esc(hid), self.inline(raw), level)

    def blocks(self, lines):
        out = []
        i = 0
        n = len(lines)
        while i < n:
            line = lines[i]
            s = line.strip()
            if not s:
                i += 1
                continue
            # fenced code
            m = re.match(r"^(\s*)(```+|~~~+)\s*([\w+-]*)", line)
            if m:
                ind, fence, lang = len(m.group(1)), m.group(2), m.group(3)
                j = i + 1
                body = []
                while j < n and not lines[j].strip().startswith(fence):
                    body.append(lines[j][ind:] if lines[j][:ind].strip() == "" else lines[j])
                    j += 1
                cls = ' class="language-%s"' % esc(lang) if lang else ""
                out.append("<pre><code%s>%s</code></pre>\n" % (cls, highlight(esc("\n".join(body)), lang)))
                i = j + 1
                continue
            m = re.match(r"^(#{1,6})\s+(.*?)\s*#*\s*$", s)
            if m and not line.startswith("    "):
                out.append(self.heading(len(m.group(1)), m.group(2)))
                i += 1
                continue
            if re.match(r"^(-{3,}|\*{3,}|_{3,})$", s):
                out.append("<hr>\n")
                i += 1
                continue
            if s.startswith(">"):
                j = i
                body = []
                while j < n and lines[j].strip().startswith(">"):
                    body.append(re.sub(r"^\s*> ?", "", lines[j]))
                    j += 1
                kind = None
                if body:
                    am = re.match(r"^\[!(NOTE|WARNING|TIP|IMPORTANT|CAUTION)\]\s*$", body[0].strip())
                    if am:
                        kind = am.group(1).lower()
                        body = body[1:]
                inner = self.blocks(body)
                if kind:
                    out.append('<div class="admonition %s"><p class="admonition-title">%s</p>\n%s</div>\n'
                               % (kind, kind.capitalize(), inner))
                else:
                    out.append("<blockquote>\n%s</blockquote>\n" % inner)
                i = j
                continue
            if "|" in s and i + 1 < n and re.match(r"^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)*\|?\s*$", lines[i + 1]):
                j = i + 2
                rows = []
                while j < n and lines[j].strip() and "|" in lines[j]:
                    rows.append(lines[j])
                    j += 1
                out.append(self.table(line, lines[i + 1], rows))
                i = j
                continue
            if re.match(r"^\s*([-*+]|\d+[.)])\s+", line):
                html_, i = self.list_block(lines, i)
                out.append(html_)
                continue
            # paragraph
            j = i
            para = []
            while j < n and lines[j].strip() and not self.starts_block(lines, j):
                para.append(lines[j].strip())
                j += 1
            if not para:  # a line that looks like a block start but isn't one
                para.append(lines[i].strip())
                j = i + 1
            out.append("<p>%s</p>\n" % self.inline_lines(para))
            i = j
        return "".join(out)

    def inline_lines(self, para):
        parts = []
        for k, p in enumerate(para):
            hard = k < len(para) - 1 and p.endswith("\\")
            parts.append(p.rstrip("\\").rstrip() + ("\x01" if hard else ""))
        return self.inline("\n".join(parts)).replace("\x01", "<br>")

    @staticmethod
    def starts_block(lines, j):
        s = lines[j].strip()
        if re.match(r"^(```|~~~|#{1,6}\s|>)", s):
            return True
        if re.match(r"^\s*([-*+]|\d+[.)])\s+", lines[j]):
            return True
        if "|" in s and j + 1 < len(lines) and re.match(r"^\s*\|?\s*:?-{2,}", lines[j + 1]):
            return True
        return False

    def split_row(self, row):
        r = row.strip()
        if r.startswith("|"):
            r = r[1:]
        if r.endswith("|") and not r.endswith("\\|"):
            r = r[:-1]
        cells, cur, intick = [], [], False
        k = 0
        while k < len(r):
            ch = r[k]
            if ch == "\\" and k + 1 < len(r) and r[k + 1] == "|":
                cur.append("|")
                k += 2
                continue
            if ch == "`":
                intick = not intick
            if ch == "|" and not intick:
                cells.append("".join(cur).strip())
                cur = []
            else:
                cur.append(ch)
            k += 1
        cells.append("".join(cur).strip())
        return cells

    def table(self, head, sep, rows):
        aligns = []
        for c in self.split_row(sep):
            c = c.strip()
            aligns.append("right" if c.endswith(":") and not c.startswith(":") else
                          "center" if c.startswith(":") and c.endswith(":") else "")
        def cell(tag, txt, k):
            a = aligns[k] if k < len(aligns) and aligns[k] else ""
            st = ' style="text-align:%s"' % a if a else ""
            return "<%s%s>%s</%s>" % (tag, st, self.inline(txt), tag)
        h = "".join(cell("th", c, k) for k, c in enumerate(self.split_row(head)))
        body = "".join("<tr>%s</tr>\n" % "".join(cell("td", c, k) for k, c in enumerate(self.split_row(r)))
                       for r in rows)
        return '<div class="table-wrap"><table>\n<thead><tr>%s</tr></thead>\n<tbody>\n%s</tbody></table></div>\n' % (h, body)

    def list_block(self, lines, i):
        first = re.match(r"^(\s*)([-*+]|\d+[.)])\s+", lines[i])
        base = len(first.group(1))
        ordered = first.group(2)[0].isdigit()
        items = []
        n = len(lines)
        loose = False
        while i < n:
            m = re.match(r"^(\s*)([-*+]|\d+[.)])(\s+)(.*)$", lines[i])
            if not m or len(m.group(1)) != base or m.group(2)[0].isdigit() != ordered:
                break
            content_ind = len(m.group(1)) + len(m.group(2)) + len(m.group(3))
            body = [m.group(4)]
            j = i + 1
            while j < n:
                l = lines[j]
                if not l.strip():
                    # blank: continue only if the next non-blank line is indented into the item
                    k = j + 1
                    while k < n and not lines[k].strip():
                        k += 1
                    if k < n and len(lines[k]) - len(lines[k].lstrip()) > base:
                        if not re.match(r"^\s*([-*+]|\d+[.)])\s+", lines[k]) or \
                                len(lines[k]) - len(lines[k].lstrip()) >= content_ind:
                            loose = True
                        body.append("")
                        j += 1
                        continue
                    break
                ind = len(l) - len(l.lstrip())
                if ind <= base and re.match(r"^\s*([-*+]|\d+[.)])\s+", l):
                    break
                if ind <= base and self.starts_block(lines, j):
                    break
                # strip the item's content indent (or less, for lazy lines)
                cut = min(ind, content_ind)
                body.append(l[cut:])
                j += 1
            while body and not body[-1].strip():
                body.pop()
            items.append(body)
            i = j
            # a blank line between items makes the list loose
            k = i
            while k < n and not lines[k].strip():
                k += 1
            if k > i and k < n:
                m2 = re.match(r"^(\s*)([-*+]|\d+[.)])\s+", lines[k])
                if m2 and len(m2.group(1)) == base:
                    loose = True
                    i = k
        tag = "ol" if ordered else "ul"
        start = ""
        if ordered:
            num = int(re.match(r"^\s*(\d+)", first.string).group(1))
            if num != 1:
                start = ' start="%d"' % num
        out = ["<%s%s>\n" % (tag, start)]
        for body in items:
            inner = self.blocks(body)
            if not loose:
                inner = re.sub(r"^<p>(.*?)</p>\n", r"\1\n", inner, count=1, flags=re.S)
            out.append("<li>%s</li>\n" % inner.rstrip("\n"))
        out.append("</%s>\n" % tag)
        return "".join(out), i


SCALA_KW = ("abstract case catch class def do else enum export extends final finally for given if "
            "implicit import inline lazy match new object opaque override package private protected "
            "return sealed then throw trait try type using val var while with yield extension").split()
C_KW = ("auto break case char const continue default do double else enum extern float for if int long "
        "return short signed sizeof static struct switch typedef union unsigned void while bool true false "
        "nullptr class template typename namespace public private protected virtual new delete this").split()


def highlight(code_escaped, lang):
    """A light keyword/comment/string highlighter on already-escaped code."""
    if lang in ("scala",):
        kws = SCALA_KW
        line_comment = "//"
    elif lang in ("c", "cpp", "c++", "h"):
        kws = C_KW
        line_comment = "//"
    elif lang in ("sh", "bash", "shell"):
        kws = []
        line_comment = "#"
    else:
        return code_escaped
    tok = re.compile(
        r"(?P<com>/\*.*?\*/|%s[^\n]*)|(?P<str>&quot;(?:[^&\n]|&(?!quot;))*?&quot;)|(?P<kw>\b(?:%s)\b)"
        % (re.escape(line_comment), "|".join(kws) if kws else "(?!x)x"), re.S)

    def rep(m):
        if m.group("com"):
            if line_comment == "#" and m.start() > 0 and code_escaped[m.start() - 1] not in " \n":
                return m.group(0)
            return '<span class="c">%s</span>' % m.group(0)
        if m.group("str"):
            return '<span class="s">%s</span>' % m.group(0)
        return '<span class="k">%s</span>' % m.group(0)

    return tok.sub(rep, code_escaped)


# ============================================================================
# cfltk: which FLTK C++ each C function calls (parsed from cfltk's sources)
# ============================================================================


def strip_c_comments(t):
    return re.sub(r"/\*.*?\*/|//[^\n]*", lambda m: re.sub(r"[^\n]", " ", m.group(0)), t, flags=re.S)


def balanced(t, i, open_c, close_c):
    """t[i] == open_c; returns the index just past the matching close_c (or -1)."""
    depth = 0
    k = i
    while k < len(t):
        ch = t[k]
        if ch == '"':
            e = k + 1
            while e < len(t) and t[e] != '"':
                e += 2 if t[e] == "\\" else 1
            k = e + 1
            continue
        if ch == open_c:
            depth += 1
        elif ch == close_c:
            depth -= 1
            if depth == 0:
                return k + 1
        k += 1
    return -1


class CImpl:
    def __init__(self, name, file, line, body, macro=None):
        self.name, self.file, self.line, self.body, self.macro = name, file, line, body, macro


def summarize_body(body):
    """cfltk's body, without the LOCK(...) wrapper and the `ret` plumbing, on one line."""
    b = " ".join(body.split())
    b = re.sub(r"\bLOCK\((.*)\)\s*;?", r"\1", b) if b.count("LOCK(") == 1 and b.startswith("LOCK(") else b
    b = re.sub(r"\bLOCK\(", "(", b)
    b = re.sub(r"\bauto (ret|temp) = ", "", b)
    b = re.sub(r";?\s*return (ret|temp);\s*$", "", b)
    b = b.strip().rstrip(";").strip()
    return b


def cpp_calls(body, self_type):
    """FLTK C++ API used by a cfltk body: `self->m(` (on the cfltk type), `Fl::f(`, `Fl_X::f(`, `fl_f(`."""
    calls = []
    b = strip_c_comments(body)
    for m in re.finditer(r"(?:\bself\s*\)?\s*->|\)\s*->)\s*(\w+)\s*\(", b):
        name = "%s::%s" % (self_type, m.group(1)) if self_type else "->" + m.group(1)
        if name not in calls:
            calls.append(name)
    for m in re.finditer(r"\b(Fl(?:_\w+)?)::(\w+)\s*\(", b):
        if m.group(2).endswith("_Derived") or m.group(1).endswith("_Derived"):
            continue
        name = "%s::%s" % (m.group(1), m.group(2))
        if name not in calls:
            calls.append(name)
    for m in re.finditer(r"\bnew\s+(\w+)\s*\(", b):
        cls = m.group(1)
        cls = cls[:-8] if cls.endswith("_Derived") else cls
        name = "new %s" % cls
        if name not in calls:
            calls.append(name)
    for m in re.finditer(r"(?<![\w>.:])(fl_\w+)\s*\(", b):
        if m.group(1) not in calls:
            calls.append(m.group(1))
    return calls


def parse_cfltk(sys_funcs):
    """name -> CImpl for every fltk-sys function whose definition we find in cfltk's sources."""
    impls = {}
    families = {}  # macro name -> {suffix: (body, file, line)}
    if not exists(CFLTK + "/src"):
        return impls, families, {}
    files = [CFLTK + "/include/cfltk/cfl_macros.h"] + sorted(
        CFLTK + "/src/" + f for f in os.listdir(os.path.join(ROOT, CFLTK, "src")) if f.endswith(".cpp"))
    users = {}  # macro -> [types]
    for rel in files:
        raw = read(rel)
        text = strip_c_comments(raw)
        # macro definitions (joined continuation lines; positions kept for line numbers)
        for m in re.finditer(r"^#define\s+(\w+_DEFINE)\((\w+)\)((?:[^\n]*\\\n)*[^\n]*)", text, flags=re.M):
            name, param, mbody = m.group(1), m.group(2), m.group(3)
            base_line = text.count("\n", 0, m.start()) + 1
            mb = mbody.replace("\\\n", " \n")
            fam = families.setdefault(name, {})
            for fm in re.finditer(r"\b%s##_(\w+)\s*\(" % re.escape(param), mb):
                p_end = balanced(mb, fm.end() - 1, "(", ")")
                if p_end < 0:
                    continue
                rest = mb[p_end:]
                cm = re.match(r"\s*(const\s*)?\{", rest)
                if not cm:
                    continue
                b0 = p_end + cm.end() - 1
                b1 = balanced(mb, b0, "{", "}")
                if b1 < 0:
                    continue
                line = base_line + mb.count("\n", 0, fm.start())
                body = mb[b0 + 1 : b1 - 1].replace("%s##_Derived" % param, "%s_Derived" % param)
                fam[fm.group(1)] = (body, rel, line)
        # macro uses -> concrete functions
        for m in re.finditer(r"^\s*(\w+_DEFINE)\((\w+)\)\s*$", text, flags=re.M):
            users.setdefault(m.group(1), []).append((m.group(2), rel, text.count("\n", 0, m.start()) + 1))
        # plain definitions of fltk-sys functions
        no_macros = re.sub(r"^#define[^\n]*(?:\\\n[^\n]*)*", lambda mm: re.sub(r"[^\n]", " ", mm.group(0)),
                           text, flags=re.M)
        for m in re.finditer(r"\b((?:Fl|fl|cfl)_\w+)\s*\(", no_macros):
            name = m.group(1)
            if name not in sys_funcs or name in impls:
                continue
            p_end = balanced(no_macros, m.end() - 1, "(", ")")
            if p_end < 0:
                continue
            cm = re.match(r"\s*(const\s*)?\{", no_macros[p_end:])
            if not cm:
                continue
            b0 = p_end + cm.end() - 1
            b1 = balanced(no_macros, b0, "{", "}")
            if b1 < 0:
                continue
            impls[name] = CImpl(name, rel, no_macros.count("\n", 0, m.start()) + 1, no_macros[b0 + 1 : b1 - 1])
    for macro, uses in users.items():
        fam = families.get(macro, {})
        for (typ, rel, line) in uses:
            for suffix, (body, mrel, mline) in fam.items():
                fn = "%s_%s" % (typ, suffix)
                if fn in sys_funcs and fn not in impls:
                    impls[fn] = CImpl(fn, mrel, mline, body.replace("widget_Derived", typ + "_Derived"), macro)
    return impls, families, users


# ============================================================================
# fltk-sys and ops.scala
# ============================================================================


class SysFn:
    def __init__(self, name, module, sig, header, blocking):
        self.name, self.module, self.sig, self.header, self.blocking = name, module, sig, header, blocking


def parse_sys():
    funcs = {}
    modules = {}
    for f in sorted(os.listdir(os.path.join(ROOT, SYS_SRC))):
        if not f.endswith(".scala"):
            continue
        rel = SYS_SRC + "/" + f
        t = read(rel)
        hm = re.search(r"GENERATED by tools/bindgen from (\S+?)\.? Do not edit", t)
        header = hm.group(1) if hm else None
        om = re.search(r"^object (\w+):", t, flags=re.M)
        if not om:
            continue
        mod = om.group(1)
        names = []
        lines = t.split("\n")
        for k, line in enumerate(lines):
            m = re.match(r"^\s*(?:@blocking\s+)?def (\w+)(\(.*?\))?\s*:\s*(.*?)\s*=\s*extern\s*$", line)
            if m:
                blocking = "@blocking" in line or (k > 0 and lines[k - 1].strip() == "@blocking")
                sig = "def %s%s: %s" % (m.group(1), m.group(2) or "", m.group(3))
                funcs[m.group(1)] = SysFn(m.group(1), mod, sig, header, blocking)
                names.append(m.group(1))
        modules[mod] = (rel, header, names)
    return funcs, modules


class OpsModel:
    def __init__(self):
        self.traits = {}  # trait -> [member]
        self.objects = {}  # object (cfltk type) -> {member: sys fn}
        self.obj_traits = {}  # object -> [traits]
        self.cname = {}


def parse_ops():
    o = OpsModel()
    cur = None
    kind = None
    for line in read(OPS_FILE).split("\n"):
        m = re.match(r"^trait (\w+):", line)
        if m:
            cur, kind = m.group(1), "trait"
            o.traits[cur] = []
            continue
        m = re.match(r"^object (\w+) extends (.*):", line)
        if m:
            cur, kind = m.group(1), "object"
            o.objects[cur] = {}
            o.obj_traits[cur] = [x.strip() for x in m.group(2).split(",")]
            continue
        m = re.match(r"^  def (`?\w+`?)\(", line)
        if m and cur:
            name = m.group(1).strip("`")
            if kind == "trait":
                o.traits[cur].append(name)
            else:
                cm = re.search(r"_root_\.fltk\.sys\.(\w+)\.(\w+)\(", line)
                if cm:
                    o.objects[cur][name] = cm.group(2)
    return o


# trait in ops.scala -> cfltk's family macro
FAMILY_MACRO = {
    "WidgetOps": "WIDGET_DEFINE", "GroupOps": "GROUP_DEFINE", "BrowserOps": "BROWSER_DEFINE",
    "ButtonOps": "BUTTON_DEFINE", "ImageOps": "IMAGE_DEFINE", "InputOps": "INPUT_DEFINE",
    "MenuOps": "MENU_DEFINE", "TableOps": "TABLE_DEFINE", "DisplayOps": "DISPLAY_DEFINE",
    "ValuatorOps": "VALUATOR_DEFINE", "WindowOps": "WINDOW_DEFINE",
}
# how fltk-core names the ops of each family
OPS_VARS = {
    "ops": "WidgetOps", "groupOps": "GroupOps", "browserOps": "BrowserOps", "buttonOps": "ButtonOps",
    "inputOps": "InputOps", "menuOps": "MenuOps", "tableOps": "TableOps", "displayOps": "DisplayOps",
    "valuatorOps": "ValuatorOps", "windowOps": "WindowOps",
}


def self_type_of(fn):
    m = re.search(r"\(\w+: Ptr\[((?:Fl|fl)_\w+)\]", fn.sig) if fn else None
    return m.group(1) if m else None


# ============================================================================
# Scala sources: types, members, scaladoc, and the C functions each member calls
# ============================================================================

MODS = r"(?:(?:final|abstract|sealed|case|private(?:\[\w+\])?|protected(?:\[\w+\])?|open|implicit|override|transparent|inline|lazy)\s+)*"
NAME = r"(`[^`]+`|[A-Za-z_]\w*_[!#%&*+\-/:<=>?@\\^|~]+|[A-Za-z_]\w*|[!#%&*+\-/:<=>?@\\^|~]+)"


class SType:
    def __init__(self, name, kind, file, line, mods, header, doc, pkg):
        self.name, self.kind, self.file, self.line = name, kind, file, line
        self.mods, self.header, self.doc, self.pkg = mods, header, doc, pkg
        self.members = []
        self.parents = []
        self.self_type = None
        self.alias_of = None
        self.cases = []  # enum constants: (name, value, doc)
        self.companion = None  # merged object
        self.extensions = []  # members from `extension (x: ThisType)` elsewhere

    @property
    def internal(self):
        return "private" in self.mods or "protected" in self.mods


class SMember:
    def __init__(self, name, kind, sig, doc, body, mods, file, line, owner):
        self.name, self.kind, self.sig, self.doc, self.body = name, kind, sig, doc, body
        self.mods, self.file, self.line, self.owner = mods, file, line, owner
        self.calls = []  # [(how, detail)] filled later
        self.anchor = None

    @property
    def internal(self):
        return "private" in self.mods or "protected" in self.mods


def indent_of(l):
    return len(l) - len(l.lstrip(" "))


def depth_delta(s):
    """Paren/bracket depth change of a code line (strings and char literals skipped)."""
    s = re.sub(r'"(?:[^"\\]|\\.)*"|\'(?:[^\'\\]|\\.)\'', '""', s)
    s = re.sub(r"//.*$", "", s)
    return s.count("(") + s.count("[") - s.count(")") - s.count("]")


def split_sig_body(text):
    """`def f(a: Int = 1): Int = a` -> (signature, body). The first `=` at depth 0
    that isn't `=>`, `==`, `<=`, `>=`, `!=` starts the body."""
    depth = 0
    k = 0
    in_str = False
    while k < len(text):
        c = text[k]
        if c == '"':
            in_str = not in_str
        elif not in_str:
            if c in "([{":
                depth += 1
            elif c in ")]}":
                depth -= 1
            elif c == "=" and depth == 0:
                prev = text[k - 1] if k else ""
                nxt = text[k + 1] if k + 1 < len(text) else ""
                if not (nxt and nxt in "=>") and not (prev and prev in "=<>!:") and prev != "_":
                    return text[:k].rstrip(), text[k + 1 :]
        k += 1
    return text.rstrip(), ""


def clean_doc(lines):
    out = []
    for l in lines:
        s = l.strip()
        s = re.sub(r"^/\*\*\s?", "", s)
        s = re.sub(r"\s*\*/$", "", s)
        s = re.sub(r"^\*\s?", "", s)
        out.append(s)
    while out and not out[0]:
        out.pop(0)
    while out and not out[-1]:
        out.pop()
    return "\n".join(out)


def parse_scala(rel, pkg, types, toplevel_ext):
    lines = read(rel).split("\n")
    n = len(lines)
    stack = []  # (indent, SType or ('ext', target, tparams))
    doc = None
    i = 0
    while i < n:
        line = lines[i]
        s = line.strip()
        if not s:
            i += 1
            continue
        ind = indent_of(line)
        if not s.startswith((")", "}", "]")):
            while stack and ind <= stack[-1][0]:
                stack.pop()
        if s.startswith("/**"):
            buf = [line]
            while "*/" not in lines[i] and i + 1 < n:
                i += 1
                buf.append(lines[i])
            doc = clean_doc(buf)
            i += 1
            continue
        am = re.match(r"^(@\w+(?:\([^)]*\))?\s+)+(?=\S)", s)
        if am:  # `@volatile var x`, `@deprecated(...) def f`: drop the annotations
            s = s[am.end():]
            line = " " * ind + s
            lines[i] = line
        if s.startswith("//") or s.startswith("@") or s.startswith("import ") or s.startswith("package ") \
                or s.startswith("export "):
            if not s.startswith("@"):
                doc = None if not s.startswith("//") else doc
            i += 1
            continue
        owner = stack[-1][1] if stack else None
        # ---- types
        m = re.match(r"^(%s)(class|trait|object|enum)\s+(\w+)(.*)$" % MODS, s)
        if m and (owner is None or isinstance(owner, SType)):
            mods, kind, name, rest = m.group(1), m.group(2), m.group(3), m.group(4)
            header = s
            j = i
            depth = depth_delta(s)
            while depth > 0 and j + 1 < n:
                j += 1
                header += " " + lines[j].strip()
                depth += depth_delta(lines[j])
            full = (owner.name + "." if isinstance(owner, SType) else "") + name
            key = (pkg, full, kind == "object")
            t = SType(full, kind, rel, i + 1, mods, header.rstrip(":").strip(), doc, pkg)
            em = re.search(r"\bextends\s+(.*?)(?::\s*$|$)", header)
            if em:
                ext = em.group(1)
                ext = re.sub(r"\([^()]*(\([^()]*\)[^()]*)*\)", "", ext)  # constructor args
                for p in re.split(r",|\bwith\b", ext):
                    pm = re.match(r"\s*([\w.]+)", p)
                    if pm:
                        t.parents.append(pm.group(1).split(".")[-1] if pm.group(1).startswith("fltk.") else pm.group(1))
            # constructor `val`s are members too
            pm = re.search(r"\b%s\b(?:\[[^\]]*\])?\s*(?:private(?:\[\w+\])?\s*)?\((.*?)\)\s*(?:extends|:|$)" % name, header)
            if pm and kind == "class":
                for vm in re.finditer(r"(?:^|,)\s*((?:private(?:\[\w+\])?\s+|protected\s+)?)(val|var)\s+(\w+)\s*:\s*([^,=]+)", pm.group(1)):
                    t.members.append(SMember(vm.group(3), vm.group(2), "%s %s: %s" % (vm.group(2), vm.group(3), vm.group(4).strip()),
                                             None, "", vm.group(1), rel, i + 1, t))
            types.setdefault(key, t)
            doc = None
            stack.append((ind, t))
            i = j + 1
            if i < n and lines[i].strip().startswith("self:"):
                sm = re.match(r"\s*self:\s*([\w.\[\]]+)", lines[i])
                t.self_type = sm.group(1) if sm else None
                i += 1
            continue
        m = re.match(r"^(%s)opaque type (\w+)" % MODS, s)
        if m and owner is None:
            key = (pkg, m.group(2), False)
            t = SType(m.group(2), "opaque type", rel, i + 1, m.group(1), s, doc, pkg)
            types.setdefault(key, t)
            doc = None
            i += 1
            continue
        m = re.match(r"^(%s)type (\w+)(\[[^\]]*\])?\s*=\s*(.+)$" % MODS, s)
        if m and owner is None:
            t = SType(m.group(2), "type", rel, i + 1, m.group(1), s, doc, pkg)
            t.alias_of = m.group(4).strip()
            types.setdefault((pkg, m.group(2), False), t)
            doc = None
            i += 1
            continue
        m = re.match(r"^extension\s*(\[[^\]]*\])?\s*\((\w+):\s*([^)]+)\)\s*(.*)$", s)
        if m:
            tparams, target = m.group(1) or "", m.group(3).strip()
            bm = re.match(r"(\w+)", target)
            base = bm.group(1)
            tb = re.search(r"\b%s\s*<:\s*([\w.]+)" % re.escape(base), tparams)
            if tb:
                base = tb.group(1)
            ext = ("ext", base, s)
            stack.append((ind, ext))
            rest = m.group(4)
            if rest:
                lines[i] = " " * (ind + 2) + rest
                continue
            i += 1
            continue
        # ---- enum cases
        m = re.match(r"^case\s+(\w+)(.*)$", s)
        if m and isinstance(owner, SType) and owner.kind == "enum" and not "=>" in s:
            for cn in re.findall(r"\b(\w+)\b(?:\([^)]*\))?(?:\s+extends[^,]*)?", m.group(1) + m.group(2)):
                pass
            names = [x.strip().split("(")[0].split(" ")[0] for x in re.split(r",(?![^()]*\))", s[5:])]
            for nm in names:
                if nm:
                    owner.cases.append((nm, None, doc))
            doc = None
            i += 1
            continue
        # ---- members
        m = re.match(r"^(%s)(def|val|var|given)\s+%s(.*)$" % (MODS, NAME), s)
        if m and owner is not None:
            mods, kind, name, rest = m.group(1), m.group(2), m.group(3).strip("`"), m.group(4)
            text = s
            j = i
            depth = depth_delta(s)
            while depth > 0 and j + 1 < n:
                j += 1
                text += " " + lines[j].strip()
                depth += depth_delta(lines[j])
            sig, body = split_sig_body(text)
            k = j + 1
            body_lines = [body]
            while k < n and (not lines[k].strip() or indent_of(lines[k]) > ind or
                             (indent_of(lines[k]) == ind and lines[k].strip().startswith((")", "}", "]")))):
                body_lines.append(lines[k])
                k += 1
            while body_lines and not body_lines[-1].strip():
                body_lines.pop()
            mem = SMember(name, kind, sig, doc, "\n".join(body_lines), mods, rel, i + 1, owner)
            if isinstance(owner, SType):
                owner.members.append(mem)
            else:
                mem.ext_header = re.sub(r"\)\s*(inline\s+)?def .*$", ")", owner[2]).strip()
                toplevel_ext.append((owner[1], mem))
            doc = None
            i = k
            continue
        doc = None
        i += 1
    return types


def load_scala(src_dir, pkg):
    types = {}
    exts = []
    for f in sorted(os.listdir(os.path.join(ROOT, src_dir))):
        if f.endswith(".scala"):
            parse_scala(src_dir + "/" + f, pkg, types, exts)
    return types, exts


# ============================================================================
# The API model: one entity per public Scala name (class + companion merged)
# ============================================================================

MIXIN_SUFFIXES = ("Methods", "Statics", "Extras")


class Entity:
    def __init__(self, layer, name):
        self.layer = layer  # "core" or "effect"
        self.name = name
        self.cls = None  # SType: class / trait / opaque type / type alias / enum
        self.obj = None  # SType: object
        self.inst = []  # [(SMember, from_name)] instance members shown
        self.stat = []  # [(SMember, from_name)] object members shown
        self.ext = []  # [SMember] extension methods
        self.cases = []  # enum constants: (name, value, doc)
        self.kind = ""
        self.cfltk_type = None  # e.g. Fl_Button
        self.page = None  # out path
        self.anchors = {}  # member key -> anchor id

    @property
    def main(self):
        return self.cls or self.obj

    @property
    def doc(self):
        return (self.cls and self.cls.doc) or (self.obj and self.obj.doc) or ""

    def parents(self):
        ps = []
        for t in (self.cls, self.obj):
            if t:
                ps += [p for p in t.parents if p not in ps]
        return ps


def build_entities(layer, types, exts, pkg):
    ents = {}
    for (p, name, is_obj), t in sorted(types.items(), key=lambda kv: (kv[0][1], kv[0][2])):
        if t.internal or name.endswith(MIXIN_SUFFIXES) and t.kind == "trait" and (t.self_type or name.endswith("Statics")):
            continue
        e = ents.get(name) or Entity(layer, name)
        ents[name] = e
        if is_obj:
            e.obj = t
        else:
            e.cls = t
    mixins = {name: t for (p, name, o), t in types.items() if not o and t.kind == "trait"}
    for name, e in ents.items():
        def add(lst, t, frm, seen):
            for m in t.members:
                if not m.internal and m.name not in ("ops",):
                    lst.append((m, frm))
            for par in t.parents:
                if par.endswith(MIXIN_SUFFIXES) and par in mixins and par not in seen:
                    seen.add(par)
                    add(lst, mixins[par], par, seen)
        if e.cls and e.cls.kind not in ("opaque type", "type"):
            add(e.inst, e.cls, None, set())
        if e.obj:
            add(e.stat, e.obj, None, set())
        # `trait XMethods: self: X =>` and `trait XStatics` belong to X
        for suffix, lst in (("Methods", e.inst), ("Statics", e.stat)):
            mt = mixins.get(name + suffix)
            if mt and not any(f == name + suffix for _, f in lst):
                add(lst, mt, name + suffix, set())
        # kind
        c = e.cls
        if c is not None and (c.kind == "opaque type" or c.kind == "enum"):
            e.kind = "enum"
        elif c is not None and c.kind == "type":
            e.kind = "alias"
        elif c is not None and c.kind == "class" and "Widget" in c.parents and layer == "core":
            e.kind = "widget"
        elif c is not None and c.kind == "class" and "Image" in c.parents and layer == "core":
            e.kind = "image"
        elif c is not None and c.name.endswith("Exception"):
            e.kind = "exception"
        elif c is not None:
            e.kind = c.kind
        else:
            e.kind = "object"
        if c is not None:
            m = re.search(r"fltk\.ops\.(Fl_\w+)", c.header)
            if m:
                e.cfltk_type = m.group(1)
        if e.kind == "enum":
            if e.cls.kind == "enum":
                e.cases = [(n_, None, d) for (n_, _, d) in e.cls.cases]
            keep = []
            for (m, frm) in e.stat:
                if m.kind == "val" and frm is None and re.match(r"^\s*-?(0x[0-9a-fA-F]+|\d+)\s*$", m.body or ""):
                    e.cases.append((m.name, m.body.strip(), m.doc))
                else:
                    keep.append((m, frm))
            e.stat = keep
    # extensions
    for target, m in exts:
        if m.internal:
            continue
        tgt = ents.get(target)
        if tgt is None:
            tgt = ents.get(target.split(".")[-1])
        if tgt is not None:
            tgt.ext.append(m)
    # `val Window: DoubleWindow.type = DoubleWindow` style aliases
    for (p, name, is_obj), t in types.items():
        pass
    return ents


def resolve_member_calls(m, layer, ops, sys_funcs, in_image_file):
    """Direct C calls of a member body: [(fn or None, family trait or None, ops member)]."""
    calls = []
    body = m.body or ""
    if layer == "core":
        for vm in re.finditer(r"\b(%s)\.(\w+)\s*\(" % "|".join(OPS_VARS), body):
            trait = OPS_VARS[vm.group(1)]
            if vm.group(1) == "ops" and in_image_file:
                trait = "ImageOps"
            member = vm.group(2)
            if member in ops.traits.get(trait, []):
                key = ("family", trait, member)
                if key not in calls:
                    calls.append(key)
        for om in re.finditer(r"\bfltk\.ops\.(Fl_\w+)\.(`?\w+`?)", body):
            fn = ops.objects.get(om.group(1), {}).get(om.group(2).strip("`"))
            if fn and ("sys", fn) not in calls:
                calls.append(("sys", fn))
    for sm in re.finditer(r"\b((?:Fl|fl|cfl)_\w+)\b", body):
        fn = sm.group(1)
        if fn in sys_funcs and ("sys", fn) not in calls:
            calls.append(("sys", fn))
    return calls


# ============================================================================
# The book
# ============================================================================

OP_NAMES = {"=": "eq", "|": "bar", "&": "amp", "+": "plus", "-": "minus", "*": "star", "/": "slash",
            "!": "bang", "<": "lt", ">": "gt", "^": "caret", "~": "tilde", "%": "pct", ":": "colon",
            "?": "q", "@": "at", "#": "hash", "\\": "bs"}


def anchor_id(name):
    out = []
    for ch in name:
        if ch.isalnum() or ch in "_.-":
            out.append(ch)
        else:
            out.append("-" + OP_NAMES.get(ch, "x") + "-")
    return re.sub(r"-+", "-", "".join(out)).strip("-") or "op"


def rel_href(target, from_page_out):
    return posixpath.relpath(target, posixpath.dirname(from_page_out))


def md_cell(s):
    return s.replace("|", "\\|").replace("\n", " ")


def first_sentence(doc):
    if not doc:
        return ""
    para = doc.split("\n\n")[0].replace("\n", " ").strip()
    m = re.match(r"^(.+?[.!?])(\s|$)", para)
    s = m.group(1) if m else para
    return s if len(s) <= 220 else s[:217].rsplit(" ", 1)[0] + "..."


VIA_STOP = {"p", "check", "checkDerived", "checkThread", "raw", "widgetPtr", "fp", "ptr", "str", "this"}


class Book:
    def __init__(self):
        self.pages = []  # Page, in reading order
        self.page_by_out = {}
        self.src_to_out = {}  # repo-relative md source -> out
        self.pending_anchors = []  # (from_out, target_out, anchor, url)
        self.nav = []  # sidebar items: ("part", title) / ("chapter", number, title, out, section_key)
        self.section_of = {}  # out -> sidebar out (for highlighting)
        self.search = []

    # ------------------------------------------------------------- reading --
    def load_summary(self):
        items = []
        part = None
        number = 0
        for line in re.sub(r"<!--.*?-->", "", read(MANUAL + "/SUMMARY.md"), flags=re.S).split("\n"):
            s = line.rstrip()
            if s.startswith("# ") and s[2:].strip() != "Summary":
                items.append(("part", s[2:].strip()))
                part = s[2:].strip()
                continue
            m = re.match(r"^(\s*)(-\s+)?\[([^\]]+)\]\(([^)]+)\)\s*$", s)
            if not m:
                continue
            title, target = m.group(3), m.group(4)
            numbered = m.group(2) is not None
            if numbered:
                number += 1
            items.append(("chapter", number if numbered else None, title, target))
        return items

    def out_for_source(self, target, first):
        if target.startswith("@"):
            return {"@api-index": "api/index.html", "@api-core": "api/core/index.html",
                    "@api-enums": "api/enums.html", "@api-effect": "api/effect/index.html",
                    "@api-sys": "api/sys/index.html", "@api-cfltk-index": "api/cfltk-index.html",
                    "@api-rs-names": "api/rs-names.html"}[target]
        src = posixpath.normpath(posixpath.join(MANUAL, target))
        if first:
            return "index.html"
        stem = posixpath.splitext(posixpath.basename(src))[0]
        return (stem.lower() if not src.startswith(MANUAL + "/") else stem) + ".html"

    # ---------------------------------------------------------- resolving --
    def resolver(self, page, generated=False):
        def resolve(url):
            if re.match(r"^(https?|mailto):", url):
                return url
            if url.startswith(("api:", "sys:")):
                tgt = self.api_target(url)
                if tgt is None:
                    err("%s: unresolved %s" % (page.src or page.out, url))
                    return "#"
                out, anchor = tgt
                if anchor:
                    self.pending_anchors.append((page.out, out, anchor, url))
                return rel_href(BOOK + "/" + out, page.out) + ("#" + anchor if anchor else "")
            if url.startswith("@"):
                url = "book:" + self.out_for_source(url, False)
            path, _, frag = url.partition("#")
            if path.startswith("book:"):
                out = path[5:]
                if frag:
                    self.pending_anchors.append((page.out, out, frag, url))
                else:
                    self.pending_anchors.append((page.out, out, None, url))
                return rel_href(BOOK + "/" + out, page.out) + ("#" + frag if frag else "")
            if path == "":
                self.pending_anchors.append((page.out, page.out[len(BOOK) + 1:], frag, url))
                return "#" + frag
            if path.startswith("repo:"):
                target = path[5:]
            else:
                base = posixpath.dirname(page.src) if page.src else MANUAL
                target = posixpath.normpath(posixpath.join(base, path))
            if target.startswith(".."):
                err("%s: link leaves the repository: %s" % (page.src or page.out, url))
                return url
            if target in self.src_to_out:
                out = self.src_to_out[target]
                if frag:
                    self.pending_anchors.append((page.out, out, frag, url))
                return rel_href(BOOK + "/" + out, page.out) + ("#" + frag if frag else "")
            if target.startswith("native/") and target != "native/fetch.sh":
                err("%s: links into native/ (gitignored, absent in a fresh clone): %s" % (page.src or page.out, url))
            elif not exists(target):
                err("%s: broken link %s (-> %s)" % (page.src or page.out, url, target))
            if frag:
                err("%s: anchor into a non-rendered file: %s" % (page.src or page.out, url))
            return rel_href(target, page.out)
        return resolve

    def check_anchors(self):
        for (frm, out, anchor, url) in self.pending_anchors:
            p = self.page_by_out.get(out)
            if p is None:
                err("%s: link to a page that wasn't generated: %s" % (frm, url))
            elif anchor is not None and anchor not in p.anchors:
                err("%s: missing anchor #%s in %s (%s)" % (frm, anchor, out, url))

    # ------------------------------------------------------------ API model --
    def load_api(self):
        self.sys_funcs, self.sys_modules = parse_sys()
        self.impls, self.families, self.family_users = parse_cfltk(set(self.sys_funcs))
        self.have_cfltk = bool(self.impls)
        self.ops = parse_ops()
        # concrete macro-made function -> (macro, suffix, type)
        self.fam_of = {}
        for macro, uses in self.family_users.items():
            for (typ, _, _) in uses:
                for suffix in self.families.get(macro, {}):
                    fn = "%s_%s" % (typ, suffix)
                    if fn in self.sys_funcs:
                        self.fam_of[fn] = (macro, suffix, typ)
        ctypes, cexts = load_scala(CORE_SRC, "fltk")
        etypes, eexts = load_scala(EFFECT_SRC, "fltk.effect")
        self.raw_types = {"core": ctypes, "effect": etypes}
        self.ents = {"core": build_entities("core", ctypes, cexts, "fltk"),
                     "effect": build_entities("effect", etypes, eexts, "fltk.effect")}
        # pages and anchors
        for layer, ents in self.ents.items():
            for name, e in ents.items():
                if e.kind == "enum" and layer == "core":
                    e.page = "api/enums.html"
                    e.anchor = anchor_id(name)
                    used = set()
                    for (cn, _, _) in e.cases:
                        e.anchors.setdefault(cn, "%s.%s" % (e.anchor, anchor_id(cn)))
                    for (m, _) in e.stat:
                        e.anchors.setdefault(m.name, "%s.%s" % (e.anchor, anchor_id(m.name)))
                    for m in e.ext:
                        e.anchors.setdefault(m.name, "%s.%s" % (e.anchor, anchor_id(m.name)))
                    continue
                e.page = "api/%s/%s.html" % (layer, name)
                e.anchor = None
                used = set()
                e.member_anchor = {}
                for group, prefix in ((e.inst, ""), (e.stat, "obj-"), ([(m, None) for m in e.ext], "ext-")):
                    for (m, frm) in group:
                        a = anchor_id(m.name)
                        if a in used or a in ("top",):
                            a = prefix + a if prefix else a
                        base, k = a, 2
                        while a in used:
                            a = "%s-%d" % (base, k)
                            k += 1
                        used.add(a)
                        e.member_anchor[id(m)] = a
                        e.anchors.setdefault(m.name, a)
        # C calls of every member
        self.callers = {}  # sys fn or ("family", trait, member) -> [(layer, entity, member)]
        for layer, types in self.raw_types.items():
            for key, t in types.items():
                img = t.file.endswith(("/Image.scala", "/ImageTypes.scala", "/images.scala"))
                for m in t.members:
                    m.calls = resolve_member_calls(m, layer, self.ops, self.sys_funcs, img)
        # extensions too
        for layer, ents in self.ents.items():
            for e in ents.values():
                for m in e.ext:
                    if not m.calls:
                        m.calls = resolve_member_calls(m, layer, self.ops, self.sys_funcs, False)

    def entity(self, layer, name):
        ents = self.ents[layer]
        e = ents.get(name)
        if e is None and name.endswith(("Methods", "Statics")):
            e = ents.get(name[:-7])
        seen = set()
        while e is not None and e.kind == "alias" and name not in seen:
            seen.add(name)
            name = re.match(r"([\w]+)", e.cls.alias_of.split(".")[-1] if e.cls.alias_of.startswith("fltk.") else e.cls.alias_of).group(1)
            e = ents.get(name) or e
            if e.name == name:
                break
        return e

    def find_member(self, layer, ename, mname, seen=None):
        e = self.entity(layer, ename)
        if e is None:
            return None
        seen = seen or set()
        if e.name in seen:
            return None
        seen.add(e.name)
        if mname in e.anchors:
            return e, e.anchors[mname]
        for p in e.parents():
            r = self.find_member(layer, p, mname, seen)
            if r:
                return r
        return None

    def api_target(self, url):
        if url.startswith("sys:"):
            fn = url[4:]
            if fn in self.fam_of:
                macro, suffix, typ = self.fam_of[fn]
                return "api/sys/families.html", "%s.%s" % (macro, anchor_id(suffix))
            f = self.sys_funcs.get(fn)
            if f is None:
                return None
            return "api/sys/%s.html" % f.module, fn
        ref = url[4:]
        layer = "core"
        if ref.startswith("effect."):
            layer, ref = "effect", ref[7:]
        ename, _, mname = ref.partition(".")
        # nested types like Channel.Sender
        if mname and self.entity(layer, ename + "." + mname.split(".")[0]) is not None:
            parts = ref.split(".")
            ename, mname = ".".join(parts[:2]), ".".join(parts[2:])
        e = self.entity(layer, ename)
        if e is None:
            return None
        if not mname:
            return e.page, e.anchor
        r = self.find_member(layer, ename, mname)
        if r is None:
            return None
        return r[0].page, r[1]

    # ------------------------------------------------------- C/C++ mapping --
    def cpp_of(self, fn):
        """(cpp calls, body summary, file, line) for a concrete cfltk function."""
        impl = self.impls.get(fn)
        if impl is None:
            return None
        st = self_type_of(self.sys_funcs.get(fn))
        return cpp_calls(impl.body, st), summarize_body(impl.body), impl.file, impl.line

    PREFERRED = {"WidgetOps": "Fl_Widget", "GroupOps": "Fl_Group", "WindowOps": "Fl_Window",
                 "ButtonOps": "Fl_Button", "BrowserOps": "Fl_Browser", "InputOps": "Fl_Input",
                 "MenuOps": "Fl_Menu_Bar", "TableOps": "Fl_Table", "DisplayOps": "Fl_Text_Display",
                 "ValuatorOps": "Fl_Slider", "ImageOps": "Fl_Image"}

    def representative(self, trait, member, prefer_type=None):
        if prefer_type is None:
            prefer_type = self.PREFERRED.get(trait)
        elif trait not in self.ops.obj_traits.get(prefer_type, []):
            prefer_type = self.PREFERRED.get(trait)
        if prefer_type and prefer_type in self.ops.objects and trait in self.ops.obj_traits.get(prefer_type, []):
            fn = self.ops.objects[prefer_type].get(member)
            if fn:
                return fn
        for obj in self.ops.objects:
            if trait in self.ops.obj_traits[obj]:
                fn = self.ops.objects[obj].get(member)
                if fn:
                    return fn
        return None

    def call_md(self, call, prefer_type=None, via=None):
        if call[0] == "family":
            _, trait, member = call
            fn = self.representative(trait, member, prefer_type)
            if fn is None:
                return "`%s.%s` (no C function found)" % (trait, member)
            macro = FAMILY_MACRO.get(trait)
            typ = self.fam_of.get(fn, (None, None, None))[2]
            if typ:
                shown = "[`Fl_*_%s`](sys:%s)" % (fn[len(typ) + 1:], fn)
                where = " (one per %s type, e.g. `%s`)" % (macro.replace("_DEFINE", "").lower() if macro else "cfltk", fn)
            else:
                shown, where = "[`%s`](sys:%s)" % (fn, fn), ""
            text = shown + where
        else:
            fn = call[1]
            text = "[`%s`](sys:%s)" % (fn, fn)
        f = self.sys_funcs.get(fn)
        if f is not None and f.blocking:
            text += " *(blocking)*"
        c = self.cpp_of(fn)
        if c is None:
            hdr = f.header if f else None
            text += " → C++: not found in cfltk's sources%s" % (" (see `%s`)" % hdr if hdr else "")
        else:
            calls, summ, file_, line = c
            typ = self.fam_of.get(fn, (None, None, None))[2]
            if typ:
                calls = [x.replace(typ + "::", "T::") for x in calls]
                summ = summ.replace(typ + "_Derived", "T_Derived")
            parts = []
            if calls:
                parts.append(", ".join("`%s`" % x for x in calls[:6]))
            if summ and len(summ) <= 110:
                parts.append("cfltk: `%s`" % summ.replace("`", "'"))
            elif summ:
                parts.append("cfltk: %d-line body in `%s`" % (summ.count(";") + 1, file_.split("/")[-1]))
            text += " → C++ " + " — ".join(parts) if parts else ""
        if via:
            text += " *(via `%s`)*" % via
        return text

    def member_calls(self, e, m, depth=2):
        """Direct calls, else calls of same-type members it uses (marked `via`)."""
        if m.calls:
            return [(c, None) for c in m.calls]
        if depth == 0:
            return []
        out = []
        pool = {}
        t = m.owner if isinstance(m.owner, SType) else None
        types = [x for x in (e.cls, e.obj, t) if x is not None]
        # then the parents' members (Widget, GroupExt, ...), breadth first
        queue = [p for x in types for p in x.parents]
        seen = set()
        while queue:
            par = queue.pop(0)
            if par in seen:
                continue
            seen.add(par)
            pt = self.raw_types[e.layer].get(("fltk" if e.layer == "core" else "fltk.effect", par, False))
            if pt is not None:
                types.append(pt)
                queue += pt.parents
        for x in types:
            for mm in x.members:
                pool.setdefault(mm.name, mm)
            for par in x.parents:
                pt = self.raw_types[e.layer].get((x.pkg, par, False))
                if pt is not None and par.endswith(MIXIN_SUFFIXES):
                    for mm in pt.members:
                        pool.setdefault(mm.name, mm)
        params = set(re.findall(r"[(,]\s*(?:using\s+)?(\w+)\s*:", m.sig))
        body = re.sub(r'"(?:[^"\\]|\\.)*"', '""', m.body or "")
        names = []
        for tm in re.finditer(r"(?<![\w.])(?<!case )(?<!val )(?<!var )([A-Za-z_]\w*)\b(\s*=(?![=>]))?(?!\s*:[^:])(?!\s*=>)", body):
            name = tm.group(1) + ("_=" if tm.group(2) and (tm.group(1) + "_=") in pool else "")
            if name not in names:
                names.append(name)
        for name in names:
            mm = pool.get(name)
            if mm is None or mm is m or name in VIA_STOP or name in params:
                continue
            for (c, _) in self.member_calls(e, mm, depth - 1):
                if all(c != o[0] for o in out):
                    out.append((c, name))
        return out

    # ---------------------------------------------------------- API pages --
    def doc_md(self, doc, layer, ename):
        """Scaladoc -> Markdown: [[X]] links resolved when possible."""
        if not doc:
            return ""
        def link(m):
            inner = m.group(1).strip()
            target, _, label = inner.partition(" ")
            target = target.rstrip("()")
            label = label or target
            cands = []
            if "." not in target:
                cands.append("%s.%s" % (ename, target))
            cands.append(target)
            if target.startswith("fltk."):
                cands.append(target[5:])
            for c in cands:
                url = ("api:effect." if layer == "effect" else "api:") + c
                if self.api_target(url) is not None:
                    return "[`%s`](%s)" % (label, url)
                if layer == "effect" and self.api_target("api:" + c) is not None:
                    return "[`%s`](api:%s)" % (label, c)
            return "`%s`" % label
        def prose(t):
            t = re.sub(r"\[\[([^\]]+)\]\]", link, t)
            t = re.sub(r"^@(param|return|throws|note|see)\b", r"*@\1*", t, flags=re.M)
            # scaladoc list items are often indented by one space
            t = re.sub(r"^ (-|\d+\.) ", r"\1 ", t, flags=re.M)
            t = re.sub(r"^(#+ )", r"\\\1", t, flags=re.M)
            return t
        # {{{ ... }}} is scaladoc's code block: a scala fence, left as written
        # (a `[IO](d)` in it isn't a link).
        parts = re.split(r"\{\{\{(.*?)\}\}\}", doc, flags=re.S)
        out = []
        for i, part in enumerate(parts):
            if i % 2 == 0:
                out.append(prose(part))
            else:
                out.append("\n```scala\n" + part.strip("\n") + "\n```\n")
        return "".join(out)

    def sig_clean(self, sig):
        s = re.sub(r"\b(final|override|inline|transparent)\s+", "", sig)
        return s.strip()

    def member_md(self, e, m, frm, anchor, prefer_type=None):
        out = ["### `%s` {#%s}" % (m.name, anchor), "", "```scala", self.sig_clean(m.sig), "```", ""]
        d = self.doc_md(m.doc, e.layer, e.name)
        if d:
            out += [d, ""]
        if frm and frm.startswith("`"):
            out += ["*Extension: %s.*" % frm, ""]
        elif frm:
            out += ["*From `%s`.*" % frm, ""]
        calls = self.member_calls(e, m)
        if e.layer == "core":
            if calls:
                out += ["- " + self.call_md(c, prefer_type, via) for (c, via) in calls[:8]]
                if len(calls) > 8:
                    out.append("- ... and %d more" % (len(calls) - 8))
                out.append("")
        else:
            cm = self.core_refs(m)
            if cm:
                out += ["- core: " + ", ".join(cm), ""]
        return out

    def core_refs(self, m):
        refs = []
        bounds = re.findall(r"<:\s*fltk\.(\w+)", getattr(m, "ext_header", "") or "") + ["Widget"]
        for mm in re.finditer(r"(?:\b_|\bcore|(?<![\w.])[a-z])\.(\w+)(\s*=(?![=>]))?", m.body or ""):
            name = mm.group(1) + ("_=" if mm.group(2) else "")
            txt = None
            for bnd in bounds:
                if self.find_member("core", bnd, name):
                    txt = "[`%s`](api:%s.%s)" % (name, bnd, name)
                    break
            if txt is None:
                continue  # an fltk-effect member (exec, callbacks...) or a local value
            if txt not in refs:
                refs.append(txt)
        for mm in re.finditer(r"\b(App|Dialog|Draw|Screen)\.(\w+)", m.body or ""):
            name = "%s.%s" % (mm.group(1), mm.group(2))
            txt = "[`%s`](api:%s)" % (name, name) if self.api_target("api:" + name) else "`%s`" % name
            if txt not in refs:
                refs.append(txt)
        return refs[:8]

    def kind_label(self, e):
        return {"widget": "widget class", "image": "image class", "alias": "type alias"}.get(e.kind, e.kind)

    def entity_md(self, e):
        main = e.main
        pkg = "fltk" if e.layer == "core" else "fltk.effect"
        lines = ["# `%s`" % e.name, ""]
        facts = ["**%s** `%s.%s`" % (self.kind_label(e), pkg, e.name)]
        if e.cfltk_type:
            mod = None
            fn = self.ops.objects.get(e.cfltk_type, {}).get("new") or next(iter(self.ops.objects.get(e.cfltk_type, {}).values()), None)
            if fn and fn in self.sys_funcs:
                mod = self.sys_funcs[fn]
            facts.append("FLTK C++ class `%s`" % e.cfltk_type)
            if mod:
                facts.append("cfltk `%s_*` in `fltk.sys.%s` (from `%s`)" % (e.cfltk_type, mod.module, mod.header))
        srcs = sorted({t.file for t in (e.cls, e.obj) if t})
        facts.append("source: " + ", ".join("[`%s`](repo:%s)" % (s.split("/")[-1], s) for s in srcs))
        lines += [" · ".join(facts), ""]
        for t in (e.cls, e.obj):
            if t:
                lines += ["```scala", t.header, "```", ""]
        if e.kind == "alias":
            tgt = e.cls.alias_of
            tm = re.match(r"(\w+)", tgt.split(".")[-1] if tgt.startswith("fltk.") else tgt)
            if tm and self.api_target(("api:effect." if e.layer == "effect" else "api:") + tm.group(1)):
                lines += ["Alias of [`%s`](%s%s)." % (tgt, "api:effect." if e.layer == "effect" else "api:", tm.group(1)), ""]
            elif tm and e.layer == "effect" and self.api_target("api:" + tm.group(1)):
                lines += ["Alias of [`%s`](api:%s)." % (tgt, tm.group(1)), ""]
        d = self.doc_md(e.doc, e.layer, e.name)
        if d:
            lines += [d, ""]
        prefer = e.cfltk_type
        if e.kind == "widget" and e.cfltk_type:
            fn = self.ops.objects.get(e.cfltk_type, {}).get("new")
            lines += ["## Constructors", "",
                      "From [`WidgetCompanion`](api:WidgetCompanion): `%s(x, y, w, h, label = \"\")` and `%s()` "
                      "(all zero; size it later or put it in a layout). The new widget is added to the current group." % (e.name, e.name), ""]
            if fn:
                lines += ["- " + self.call_md(("sys", fn)), ""]
        if e.inst:
            lines += ["## Members", ""]
            for (m, frm) in e.inst:
                lines += self.member_md(e, m, frm, e.member_anchor[id(m)], prefer)
        if e.stat:
            lines += ["## Companion object" if e.cls else "## Members", ""]
            for (m, frm) in e.stat:
                lines += self.member_md(e, m, frm, e.member_anchor[id(m)], prefer)
        if e.ext:
            lines += ["## Extension methods", ""]
            for m in e.ext:
                lines += self.member_md(e, m, "`%s`, in %s" % (getattr(m, "ext_header", "extension"), m.file.split("/")[-1]),
                                        e.member_anchor[id(m)], prefer)
        inh = self.inherited_md(e)
        if inh:
            lines += ["## Inherited", ""] + inh + [""]
        return "\n".join(lines)

    def inherited_md(self, e):
        out = []
        seen = {e.name}
        queue = list(e.parents())
        while queue:
            p = queue.pop(0)
            if p in seen:
                continue
            seen.add(p)
            pe = self.entity(e.layer, p)
            if pe is None or pe.kind == "enum" or pe.name == e.name or p.endswith(MIXIN_SUFFIXES):
                continue
            names = []
            for (m, _) in pe.inst + (pe.stat if not pe.cls else []):
                if m.name not in names:
                    names.append(m.name)
            prefix = "api:effect." if e.layer == "effect" else "api:"
            if names:
                out.append("- From [`%s`](%s%s): %s" % (pe.name, prefix, pe.name, ", ".join(
                    "[`%s`](%s%s.%s)" % (n_, prefix, pe.name, n_) for n_ in names)))
            queue += [x for x in pe.parents() if x not in seen]
        return out

    def enums_md(self):
        lines = ["# Enums", "",
                 "Generated from `enums.scala` (made by `tools/bindgen` from cfltk's `cfl_enums.h`; values computed "
                 "by the C compiler) and the hand-written opaque types and Scala enums of fltk-core.",
                 "",
                 "Every opaque enum is an `Int`: values without a name (from FLTK, or combined with `|`) pass "
                 "through unchanged; `.code` gives the `Int`, `.name` the constant's name.", ""]
        ents = sorted((e for e in self.ents["core"].values() if e.kind == "enum"), key=lambda e: e.name.lower())
        lines += ["| Enum | Constants | Summary |", "|---|--:|---|"]
        for e in ents:
            lines.append("| [`%s`](api:%s) | %d | %s |" % (e.name, e.name, len(e.cases), md_cell(first_sentence(self.doc_md(e.doc, "core", e.name)))))
        lines.append("")
        for e in ents:
            lines += ["## `%s` {#%s}" % (e.name, e.anchor), ""]
            srcs = sorted({t.file for t in (e.cls, e.obj) if t})
            lines += ["Source: " + ", ".join("[`%s`](repo:%s)" % (s.split("/")[-1], s) for s in srcs), ""]
            d = self.doc_md(e.doc, "core", e.name)
            if d:
                lines += [d, ""]
            if e.cases:
                lines += ["| Constant | Value | Notes |", "|---|---|---|"]
                for (cn, val, cd) in e.cases:
                    lines.append("| {#%s}`%s` | %s | %s |" % (e.anchors[cn], cn, "`%s`" % val if val else "",
                                                             md_cell(first_sentence(cd or ""))))
                lines.append("")
            extra = [(m, None) for (m, _) in e.stat] + [(m, "ext") for m in e.ext]
            if extra:
                lines += ["Other members:", ""]
                for (m, k) in extra:
                    d = first_sentence(self.doc_md(m.doc, "core", e.name))
                    lines.append("- {#%s}`%s`%s" % (e.anchors[m.name] if e.anchors.get(m.name) and m is self._first(e, m.name) else "x-" + e.anchor + "-" + anchor_id(m.name) + "-" + str(m.line),
                                                  self.sig_clean(m.sig).replace("`", "'"), (": " + d) if d else ""))
                lines.append("")
        return "\n".join(lines)

    def _first(self, e, name):
        for (m, _) in e.stat:
            if m.name == name:
                return m
        for m in e.ext:
            if m.name == name:
                return m
        return None

    def layer_index_md(self, layer):
        ents = [e for e in self.ents[layer].values() if not (e.kind == "enum" and layer == "core")]
        title = "fltk-core API" if layer == "core" else "fltk-effect API"
        prefix = "api:" if layer == "core" else "api:effect."
        lines = ["# %s" % title, ""]
        if layer == "core":
            lines += ["Package `fltk` ([`modules/fltk-core`](repo:modules/fltk-core)): typed, synchronous, "
                      "GUI-thread-confined. Generated from the Scala sources; each member lists the cfltk C "
                      "function(s) it calls and the FLTK C++ those call, taken from cfltk's sources. "
                      "See [how to read the reference](api-guide.md). Enums are on [their own page](api:Color).", ""]
            st = self.stats["core"]
            lines += ["Coverage: %d public members; %d call cfltk directly, %d through another member of their "
                      "type, %d are pure Scala (no C call found by the parser)." % (st["total"], st["direct"], st["via"], st["none"]), ""]
        else:
            lines += ["Package `fltk.effect` ([`modules/fltk-effect`](repo:modules/fltk-effect)): cats-effect + fs2 "
                      "on top of fltk-core. Every operation is an `IO`; widgets are `Resource`s; callbacks and events "
                      "are `Stream`s. Members list the fltk-core members they call (as `_.name` in `exec`).", ""]
        groups = [("widget", "Widgets"), ("trait", "Traits (widget families and others)"), ("image", "Images"),
                  ("class", "Classes"), ("object", "Objects"), ("alias", "Type aliases"), ("exception", "Exceptions"),
                  ("enum", "Enums")]
        for kind, gtitle in groups:
            sel = sorted((e for e in ents if e.kind == kind), key=lambda e: e.name.lower())
            if not sel:
                continue
            lines += ["## %s" % gtitle, ""]
            if kind == "widget":
                lines += ["| Type | FLTK class | Families | Summary |", "|---|---|---|---|"]
                for e in sel:
                    fams = [p for p in e.parents() if p.endswith("Ext")]
                    lines.append("| [`%s`](%s%s) | `%s` | %s | %s |" % (e.name, prefix, e.name, e.cfltk_type or "",
                                 ", ".join("[`%s`](%s%s)" % (f, prefix, f) for f in fams),
                                 md_cell(first_sentence(self.doc_md(e.doc, layer, e.name)))))
            else:
                lines += ["| Type | Summary |", "|---|---|"]
                for e in sel:
                    lines.append("| [`%s`](%s%s) | %s |" % (e.name, prefix, e.name, md_cell(first_sentence(self.doc_md(e.doc, layer, e.name)))))
            lines.append("")
        return "\n".join(lines)

    def type_index_md(self):
        lines = ["# Type index", "", "Every public type of fltk-core (`fltk`) and fltk-effect (`fltk.effect`), A to Z.", "",
                 "| Type | Layer | Kind | Summary |", "|---|---|---|---|"]
        rows = []
        for layer in ("core", "effect"):
            for e in self.ents[layer].values():
                prefix = "api:" if layer == "core" else "api:effect."
                rows.append((e.name.lower(), "| [`%s`](%s%s) | %s | %s | %s |" % (
                    e.name, prefix, e.name, "fltk-core" if layer == "core" else "fltk-effect", self.kind_label(e),
                    md_cell(first_sentence(self.doc_md(e.doc, layer, e.name))))))
        lines += [r for _, r in sorted(rows)]
        return "\n".join(lines)

    def compute_callers(self):
        self.used_by = {}  # sys fn (concrete or family representative key) -> [api links]
        stats = {}
        for layer in ("core", "effect"):
            st = {"total": 0, "direct": 0, "via": 0, "none": 0}
            for e in sorted(self.ents[layer].values(), key=lambda e: e.name):
                if e.kind == "enum":
                    continue
                prefix = "api:" if layer == "core" else "api:effect."
                for (m, frm) in e.inst + e.stat + [(x, None) for x in e.ext]:
                    st["total"] += 1
                    calls = self.member_calls(e, m) if layer == "core" else []
                    if not calls:
                        st["none"] += 1
                        continue
                    st["direct" if calls[0][1] is None else "via"] += 1
                    if calls[0][1] is not None:
                        continue
                    for (c, _) in calls:
                        key = ("fam", c[1], c[2]) if c[0] == "family" else c[1]
                        link = "[`%s.%s`](%s%s.%s)" % (e.name, m.name, prefix, e.name, m.name)
                        lst = self.used_by.setdefault(key, [])
                        if link not in lst:
                            lst.append(link)
            stats[layer] = st
        self.stats = stats

    def used_by_of(self, fn):
        out = list(self.used_by.get(fn, []))
        fam = self.fam_of.get(fn)
        if fam:
            for trait, macro in FAMILY_MACRO.items():
                if macro == fam[0]:
                    out += [x for x in self.used_by.get(("fam", trait, fam[1]), []) if x not in out]
        return out

    def cpp_cell(self, fn):
        c = self.cpp_of(fn)
        if c is None:
            return "*not found in cfltk's sources*"
        calls, summ, file_, line = c
        s = ", ".join("`%s`" % x for x in calls[:5])
        if summ and len(summ) <= 90:
            s += (" — " if s else "") + "`%s`" % summ.replace("`", "'")
        elif not s:
            s = "%d-line body" % (summ.count(";") + 1)
        return md_cell(s)

    def sys_index_md(self):
        lines = ["# fltk-sys and cfltk", "",
                 "Package `fltk.sys` ([`modules/fltk-sys`](repo:modules/fltk-sys)) has one `@extern` object per "
                 "cfltk header, generated by `tools/bindgen`: %d functions, 1:1 with cfltk 1.5.24's C API. "
                 "`@blocking` ones may block (event loops, dialogs, `Fl_lock`) and let the GC run meanwhile." % len(self.sys_funcs), "",
                 "Most functions come from cfltk's per-family macros (`WIDGET_DEFINE(Fl_Button)` makes "
                 "`Fl_Button_x`, `Fl_Button_set_label`, ...): those are described once, on "
                 "[the families page](book:api/sys/families.html). The rest are listed per module below.", ""]
        if not self.have_cfltk:
            lines += ["> [!WARNING]", "> cfltk's sources weren't found when this was generated (run `native/fetch.sh`), so the C++ column is empty.", ""]
        lines += ["| Module | cfltk header | Functions | Made by family macros |", "|---|---|--:|--:|"]
        for mod, (rel, header, names) in sorted(self.sys_modules.items()):
            fam = sum(1 for n_ in names if n_ in self.fam_of)
            lines.append("| [`fltk.sys.%s`](book:api/sys/%s.html) | `%s` | %d | %d |" % (mod, mod, header or "", len(names), fam))
        lines += ["", "The C++ shown is extracted from cfltk's implementation (`native/fltk-sys-1.5.24/cfltk/src`, "
                  "downloaded by `native/fetch.sh`): the FLTK methods the body calls (`T::name` is a method of the "
                  "cfltk type) and, when short, the body itself without its `LOCK(...)` wrapper."]
        return "\n".join(lines)

    def sys_module_md(self, mod):
        rel, header, names = self.sys_modules[mod]
        plain = [n_ for n_ in names if n_ not in self.fam_of]
        famtypes = {}
        for n_ in names:
            if n_ in self.fam_of:
                macro, _, typ = self.fam_of[n_]
                famtypes.setdefault(typ, set()).add(macro)
        lines = ["# `fltk.sys.%s`" % mod, "",
                 "Generated from cfltk's `%s` · source: [`%s`](repo:%s) · %d functions" % (header, rel.split("/")[-1], rel, len(names)), ""]
        if famtypes:
            lines += ["## Types made by family macros", "",
                      "| cfltk type | Families |", "|---|---|"]
            for typ in sorted(famtypes):
                lines.append("| `%s` | %s |" % (typ, ", ".join("[`%s`](book:api/sys/families.html#%s)" % (m, m) for m in sorted(famtypes[typ]))))
            lines.append("")
        if plain:
            lines += ["## Functions", "", "| Function | Scala signature | FLTK C++ (from cfltk's body) | Used by |", "|---|---|---|---|"]
            for n_ in plain:
                f = self.sys_funcs[n_]
                sig = f.sig[len("def " + n_):]
                ub = self.used_by_of(n_)
                lines.append("| {#%s}`%s`%s | `%s` | %s | %s |" % (
                    n_, n_, " *(blocking)*" if f.blocking else "", md_cell(sig.replace("`", "")), self.cpp_cell(n_),
                    md_cell(", ".join(ub[:6]) + (" ..." if len(ub) > 6 else ""))))
            lines.append("")
        return "\n".join(lines)

    def families_md(self):
        lines = ["# cfltk families", "",
                 "cfltk defines most of its C API with macros: `WIDGET_DEFINE(Fl_Button)` creates `Fl_Button_x`, "
                 "`Fl_Button_set_label`... for one type. Each family is listed once here; `T` stands for the type. "
                 "fltk-core reaches them through the family traits of `ops.scala` (`WidgetOps`, `GroupOps`, ...).", ""]
        for macro in sorted(self.families):
            uses = sorted(t for (t, _, _) in self.family_users.get(macro, []))
            if not uses:
                continue
            fam = self.families[macro]
            sample = uses[0]
            lines += ["## `%s` {#%s}" % (macro, macro), "",
                      "Used by %d types: %s." % (len(uses), ", ".join("`%s`" % u for u in uses)), "",
                      "| C function | Scala signature (for `%s`) | FLTK C++ | Used by |" % sample, "|---|---|---|---|"]
            for suffix in sorted(fam):
                fn = "%s_%s" % (sample, suffix)
                f = self.sys_funcs.get(fn)
                sig = f.sig[len("def " + fn):].replace("`", "") if f else ""
                cpp = self.cpp_cell(fn) if f else ""
                cpp = cpp.replace(sample + "::", "T::").replace(sample + "_Derived", "T_Derived")
                ub = []
                for trait, mac in FAMILY_MACRO.items():
                    if mac == macro:
                        ub += self.used_by.get(("fam", trait, suffix), [])
                lines.append("| {#%s.%s}`T_%s`%s | `%s` | %s | %s |" % (
                    macro, anchor_id(suffix), suffix, " *(blocking)*" if f is not None and f.blocking else "",
                    md_cell(sig), cpp, md_cell(", ".join(ub[:6]) + (" ..." if len(ub) > 6 else ""))))
            lines.append("")
        return "\n".join(lines)

    def cfltk_index_md(self):
        lines = ["# cfltk function index", "",
                 "Every cfltk C function fltk-core calls, with the FLTK C++ it runs and the Scala members that "
                 "call it. Family functions are shown as `Fl_*_name` (one per type; `T` is the type).", "",
                 "| cfltk function | FLTK C++ | Called by |", "|---|---|---|"]
        rows = []
        for key, users in self.used_by.items():
            if isinstance(key, tuple):
                _, trait, member = key
                fn = self.representative(trait, member)
                if fn is None:
                    continue
                typ = self.fam_of.get(fn, (None, None, None))[2]
                label = "Fl_*_%s" % (fn[len(typ) + 1:] if typ else member)
                cpp = self.cpp_cell(fn)
                if typ:
                    cpp = cpp.replace(typ + "::", "T::").replace(typ + "_Derived", "T_Derived")
            else:
                fn, label, cpp = key, key, self.cpp_cell(key)
            rows.append((label.lower(), "| [`%s`](sys:%s) | %s | %s |" % (label, fn, cpp, md_cell(", ".join(users[:8]) + (" ..." if len(users) > 8 else "")))))
        seen = set()
        for _, r in sorted(rows):
            if r not in seen:
                seen.add(r)
                lines.append(r)
        return "\n".join(lines)

    def rs_names_md(self):
        lines = ["# fltk-rs names", "",
                 "fltk-rs (Rust) wraps the same cfltk functions, and its method names are generally the cfltk "
                 "suffix: `Fl_Widget_set_label` is `WidgetExt::set_label` in Rust and `label_=` here. This table lists "
                 "every fltk-core member that calls exactly one cfltk function, with that suffix (the name after the "
                 "type prefix, or after `Fl_` for global functions, which fltk-rs mostly puts in its `app` and `draw` "
                 "modules). The last column "
                 "only shows names that fltk-core's own scaladoc states (\"Rust's `x`\"); fltk-rs's source isn't in this "
                 "repository, so other names aren't checked here.", "",
                 "| fltk-core | cfltk function | cfltk suffix | Rust name stated in the scaladoc |", "|---|---|---|---|"]
        rows = []
        for e in self.ents["core"].values():
            if e.kind == "enum":
                continue
            for (m, frm) in e.inst + e.stat:
                calls = m.calls
                stated = ", ".join("`%s`" % x for x in re.findall(r"Rust's `([^`]+)`", m.doc or ""))
                if len(calls) != 1 and not stated:
                    continue
                if len(calls) == 1:
                    c = calls[0]
                    if c[0] == "family":
                        fn = self.representative(c[2] and c[1], c[2], e.cfltk_type)
                        typ = self.fam_of.get(fn, (None, None, None))[2] if fn else None
                        suffix = fn[len(typ) + 1:] if typ else c[2]
                        cf = "[`Fl_*_%s`](sys:%s)" % (suffix, fn) if fn else "`%s`" % c[2]
                    else:
                        fn = c[1]
                        typ = self.fam_of.get(fn, (None, None, None))[2] or self_type_of(self.sys_funcs.get(fn))
                        if typ and fn.startswith(typ + "_"):
                            suffix = fn[len(typ) + 1:]
                        elif fn.startswith("Fl_") and not typ:
                            suffix = fn[3:]
                        else:
                            suffix = ""
                        cf = "[`%s`](sys:%s)" % (fn, fn)
                else:
                    cf, suffix = "", ""
                rows.append(((e.name + "." + m.name).lower(), "| [`%s.%s`](api:%s.%s) | %s | %s | %s |" % (
                    e.name, m.name, e.name, m.name, cf, "`%s`" % suffix if suffix else "", md_cell(stated))))
        seen = set()
        for _, r in sorted(rows):
            if r not in seen:
                seen.add(r)
                lines.append(r)
        return "\n".join(lines)

    # ------------------------------------------------------------- building --
    def plan(self):
        """Decides every page and its output path, in reading order."""
        items = self.load_summary()
        self.sequence = []  # (out, title, kind, payload, nav_out)
        first = True
        for it in items:
            if it[0] == "part":
                self.nav.append(("part", it[1]))
                continue
            _, number, title, target = it
            out = self.out_for_source(target, first)
            first = False
            self.nav.append(("chapter", number, title, out))
            if target.startswith("@"):
                self.sequence.append((out, title, target, None, out))
                if target == "@api-core":
                    for e in sorted(self.ents["core"].values(), key=lambda e: e.name.lower()):
                        if e.kind != "enum":
                            self.sequence.append((e.page, e.name, "@entity", e, out))
                elif target == "@api-effect":
                    for e in sorted(self.ents["effect"].values(), key=lambda e: e.name.lower()):
                        self.sequence.append((e.page, e.name, "@entity", e, out))
                elif target == "@api-sys":
                    self.sequence.append(("api/sys/families.html", "cfltk families", "@families", None, out))
                    for mod in sorted(self.sys_modules):
                        self.sequence.append(("api/sys/%s.html" % mod, "fltk.sys." + mod, "@sysmod", mod, out))
            else:
                src = posixpath.normpath(posixpath.join(MANUAL, target))
                if not exists(src):
                    err("SUMMARY.md: missing %s" % src)
                    continue
                self.src_to_out[src] = out
                self.sequence.append((out, title, "md", src, out))

    def render_all(self):
        for (out, title, kind, payload, nav_out) in self.sequence:
            page = Page(BOOK + "/" + out, payload if kind == "md" else None, title)
            self.page_by_out[out] = page
            self.pages.append(page)
            self.section_of[out] = nav_out
        for page, (out, title, kind, payload, nav_out) in zip(self.pages, self.sequence):
            generated = kind != "md"
            if kind == "md":
                text = read(payload)
                if payload == "docs/research/other-bindings.md" or not payload.startswith(MANUAL):
                    pass
            elif kind == "@entity":
                text = self.entity_md(payload)
            elif kind == "@api-index":
                text = self.type_index_md()
            elif kind == "@api-core":
                text = self.layer_index_md("core")
            elif kind == "@api-effect":
                text = self.layer_index_md("effect")
            elif kind == "@api-enums":
                text = self.enums_md()
            elif kind == "@api-sys":
                text = self.sys_index_md()
            elif kind == "@families":
                text = self.families_md()
            elif kind == "@sysmod":
                text = self.sys_module_md(payload)
            elif kind == "@api-cfltk-index":
                text = self.cfltk_index_md()
            elif kind == "@api-rs-names":
                text = self.rs_names_md()
            else:
                raise SystemExit("unknown page kind " + kind)
            md = Md(page, self.resolver(page, generated), generated)
            if kind == "md" and not payload.startswith(MANUAL + "/"):
                note = "*Rendered from [`%s`](repo:%s) in the repository.*\n\n" % (payload, payload)
                body = md.convert(text)
                page.body = body.replace("</h1>\n", "</h1>\n" + Md(page, self.resolver(page)).convert(note), 1) \
                    if "</h1>" in body else Md(page, self.resolver(page)).convert(note) + body
            else:
                page.body = md.convert(text)
            if not page.headings and kind == "md":
                err("%s: no heading" % payload)
            page.kind = kind
            page.payload = payload

    # ------------------------------------------------------------ templates --
    def sidebar(self, page):
        root = posixpath.relpath(BOOK, posixpath.dirname(page.out))
        root = "" if root == "." else root + "/"
        cur = self.section_of.get(page.out[len(BOOK) + 1:])
        out = ['<ol class="chapters">']
        for item in self.nav:
            if item[0] == "part":
                out.append('<li class="part-title">%s</li>' % esc(item[1]))
                continue
            _, number, title, o = item
            active = ' class="active"' if o == cur else ""
            num = '<strong>%d.</strong> ' % number if number else ""
            out.append('<li class="chapter-item"><a%s href="%s%s">%s%s</a></li>' % (active, root, o, num, esc(title)))
            if o == cur and page.out[len(BOOK) + 1:] != o:
                out.append('<li class="chapter-item sub"><a class="active" href="%s%s">%s</a></li>'
                           % (root, page.out[len(BOOK) + 1:], esc(page.title)))
        out.append("</ol>")
        return root, "\n".join(out)

    def wrap(self, page, prev_p, next_p):
        root, side = self.sidebar(page)
        def link(p, cls, arrow):
            if p is None:
                return ""
            return '<a class="%s" href="%s" title="%s">%s</a>' % (cls, rel_href(p.out, page.out), esc(p.title), arrow)
        pager = '<nav class="pager">%s%s</nav>' % (
            link(prev_p, "prev", "&larr; " + esc(prev_p.title) if prev_p else ""),
            link(next_p, "next", esc(next_p.title) + " &rarr;" if next_p else ""))
        title = page.title
        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<script>try { var t = localStorage.getItem("fltk-book-theme"); if (t) document.documentElement.setAttribute("data-theme", t); } catch (e) {}</script>
<title>%s - scala-native-fltk</title>
<link rel="icon" href="data:image/svg+xml,%%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 16 16'%%3E%%3Crect width='16' height='16' rx='3' fill='%%232b6cb0'/%%3E%%3Cpath d='M5 3h7v2H7v2h4v2H7v4H5z' fill='white'/%%3E%%3C/svg%%3E">
<link rel="stylesheet" href="%sbook.css">
</head>
<body data-root="%s">
<input type="checkbox" id="sidebar-toggle" class="sidebar-toggle">
<nav class="sidebar">
<div class="sidebar-title"><a href="%sindex.html">scala-native-fltk</a><span class="sub">FLTK 1.4 for Scala Native</span></div>
<div class="search"><input id="search" type="search" placeholder="Search (s)" autocomplete="off" aria-label="Search"><ol id="search-results"></ol></div>
%s
</nav>
<div class="page">
<header class="topbar"><label for="sidebar-toggle" class="menu" title="Toggle the sidebar">&#9776;</label><span class="book-title">scala-native-fltk manual</span>%s</header>
<main class="content">
%s
%s
</main>
</div>
<script src="%ssearch-index.js"></script>
<script src="%sbook.js"></script>
</body>
</html>
""" % (esc(title), root, root, root, side, THEME_PICKER, soften_tables(page.body), pager, root, root)

    def search_index(self):
        entries = []
        for p in self.pages:
            rel = p.out[len(BOOK) + 1:]
            kind = getattr(p, "kind", "md")
            if kind == "md":
                for (lvl, hid, text) in p.headings:
                    entries.append([text if lvl == 1 else "%s › %s" % (p.title, text), rel + ("" if lvl == 1 else "#" + hid), "page"])
            elif kind == "@entity":
                e = p.payload
                layer = "fltk.effect" if e.layer == "effect" else "fltk"
                entries.append(["%s.%s" % (layer, e.name), rel, e.kind])
                for (m, frm) in e.inst + e.stat + [(x, None) for x in e.ext]:
                    entries.append(["%s.%s" % (e.name, m.name), rel + "#" + e.member_anchor[id(m)], "member"])
            elif kind == "@api-enums":
                for e in sorted((x for x in self.ents["core"].values() if x.kind == "enum"), key=lambda x: x.name):
                    entries.append(["fltk.%s" % e.name, rel + "#" + e.anchor, "enum"])
                    for (cn, _, _) in e.cases:
                        entries.append(["%s.%s" % (e.name, cn), rel + "#" + e.anchors[cn], "constant"])
            elif kind == "@families":
                for (lvl, hid, text) in p.headings:
                    entries.append([text, rel + "#" + hid, "cfltk"])
            else:
                entries.append([p.title, rel, "page"])
        # cfltk functions fltk-core uses
        for key in self.used_by:
            if not isinstance(key, tuple):
                tgt = self.api_target("sys:" + key)
                if tgt:
                    entries.append([key, tgt[0] + "#" + tgt[1], "cfltk"])
        seen = set()
        uniq = []
        for e in entries:
            k = (e[0], e[1])
            if k not in seen:
                seen.add(k)
                uniq.append(e)
        return "window.SEARCH_INDEX = %s;\n" % json.dumps(uniq, ensure_ascii=False, separators=(",", ":"))

    def write(self):
        outdir = os.path.join(ROOT, BOOK)
        files = {}
        for k, p in enumerate(self.pages):
            prev_p = self.pages[k - 1] if k > 0 else None
            next_p = self.pages[k + 1] if k + 1 < len(self.pages) else None
            files[p.out] = self.wrap(p, prev_p, next_p)
        files[BOOK + "/book.css"] = CSS
        files[BOOK + "/book.js"] = JS
        files[BOOK + "/search-index.js"] = self.search_index()
        # absolute machine paths (spelled in pieces so this file doesn't match the repo's own check)
        bad = re.compile("|".join(["/" + "Users/", "/" + "home/", "/" + "private/", "/" + "var/folders", r"[A-Za-z]:\\\\" + "Users"]))
        for path, content in files.items():
            if bad.search(content):
                err("%s: would contain an absolute machine path: %s" % (path, bad.search(content).group(0)))
        if ERRORS and "--keep-going" not in sys.argv:
            return files
        # remove stale generated files, then write
        keep = set(files)
        for dp, dn, fn in os.walk(outdir):
            for f in fn:
                rel = os.path.relpath(os.path.join(dp, f), ROOT).replace(os.sep, "/")
                if rel not in keep and f.endswith((".html", ".js", ".css")):
                    os.remove(os.path.join(dp, f))
        for path, content in sorted(files.items()):
            full = os.path.join(ROOT, path)
            os.makedirs(os.path.dirname(full), exist_ok=True)
            old = None
            if os.path.exists(full):
                with open(full, encoding="utf-8") as f:
                    old = f.read()
            if old != content:
                with open(full, "w", encoding="utf-8", newline="\n") as f:
                    f.write(content)
        return files



# Colour themes (written here, in the spirit of mdBook's Light/Rust/Coal/Navy/Ayu;
# mdBook's own CSS is MPL-2.0, so none of it is copied). "auto" (the default)
# follows the system: light by day, coal by night. tools/gen-book.py checks the
# text contrast of every theme (WCAG AA, 4.5:1).
THEME_NAMES = [("auto", "Auto (system)"), ("light", "Light"), ("rust", "Rust"),
               ("coal", "Coal"), ("navy", "Navy"), ("ayu", "Ayu")]
THEMES = {
    "light": dict(scheme="light", bg="#f6f6f3", fg="#24292f", muted="#565e66", **{"side-bg": "#ecece8"},
                  border="#d8d8d2", link="#0a58a6", accent="#1f5fa3", **{"code-bg": "#e9e9e5", "active-bg": "#dbe4ee",
                  "note-bg": "#e4ecf5", "warn-bg": "#f5ecd6", "warn": "#9a6418", "target-bg": "#f1e5b3",
                  "topbar-bg": "rgba(246,246,243,.95)", "input-bg": "#fbfbf9", "input-border": "#c4c4bd",
                  "hl-k": "#9b2393", "hl-s": "#2a6e26", "hl-c": "#5f5f5f"}),
    "rust": dict(scheme="light", bg="#f2eadc", fg="#262625", muted="#5f5446", border="#d4c6ae", link="#8c3410",
                 accent="#8c3410", **{"side-bg": "#e7dccb", "code-bg": "#e8dcc8", "active-bg": "#dfcdb1",
                 "note-bg": "#e9e0cf", "warn-bg": "#efdcbb", "warn": "#8f530c", "target-bg": "#ecd79e",
                 "topbar-bg": "rgba(242,234,220,.95)", "input-bg": "#f8f2e8", "input-border": "#c5b598",
                 "hl-k": "#82307f", "hl-s": "#3f6b1f", "hl-c": "#625646"}),
    "coal": dict(scheme="dark", bg="#1e2023", fg="#d5d8dc", muted="#9ba2aa", border="#363a40", link="#72b2f2",
                 accent="#7db9f6", **{"side-bg": "#17181a", "code-bg": "#2a2d31", "active-bg": "#2b3746",
                 "note-bg": "#22303f", "warn-bg": "#3a311d", "warn": "#d9a441", "target-bg": "#4a4220",
                 "topbar-bg": "rgba(30,32,35,.95)", "input-bg": "#26292d", "input-border": "#454a51",
                 "hl-k": "#d48ae0", "hl-s": "#9ccc7a", "hl-c": "#959ba4"}),
    "navy": dict(scheme="dark", bg="#161f31", fg="#cfd6e3", muted="#97a3ba", border="#2c3851", link="#80b9ff",
                 accent="#8ec1ff", **{"side-bg": "#111929", "code-bg": "#1f2a40", "active-bg": "#24345a",
                 "note-bg": "#1d2c4a", "warn-bg": "#3a3220", "warn": "#e0b050", "target-bg": "#3d3a22",
                 "topbar-bg": "rgba(22,31,49,.95)", "input-bg": "#1b2539", "input-border": "#3a4865",
                 "hl-k": "#d79bf0", "hl-s": "#a6d189", "hl-c": "#8f9ab0"}),
    "ayu": dict(scheme="dark", bg="#0f1419", fg="#c8cbc4", muted="#8d949c", border="#262c34", link="#ffb454",
                accent="#ffb454", **{"side-bg": "#0b0f13", "code-bg": "#191f26", "active-bg": "#1f2730",
                "note-bg": "#16202a", "warn-bg": "#2e2616", "warn": "#e6b450", "target-bg": "#3a3218",
                "topbar-bg": "rgba(15,20,25,.95)", "input-bg": "#141a20", "input-border": "#323a44",
                "hl-k": "#ff8f40", "hl-s": "#aad94c", "hl-c": "#87919b"}),
}
DEFAULT_LIGHT, DEFAULT_DARK = "light", "coal"


def theme_css():
    def block(sel, t):
        vs = "".join(" --%s: %s;" % (k, v) for k, v in t.items() if k != "scheme")
        return "%s { color-scheme: %s;%s }\n" % (sel, t["scheme"], vs)
    out = "/* Themes: html[data-theme=...] is set by book.js; without it the system decides. */\n"
    out += block(":root", THEMES[DEFAULT_LIGHT])
    out += "@media (prefers-color-scheme: dark) {\n" + block(":root:not([data-theme])", THEMES[DEFAULT_DARK]) + "}\n"
    for name, t in THEMES.items():
        out += block('html[data-theme="%s"]' % name, t)
    return out


def contrast(a, b):
    def lum(h):
        h = h.lstrip("#")
        c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
        c = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]
    la, lb = lum(a), lum(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)


def check_themes():
    """Text colours must be readable (WCAG AA 4.5:1) on the backgrounds they're used on."""
    pairs = [("fg", "bg"), ("muted", "bg"), ("link", "bg"), ("fg", "side-bg"), ("muted", "side-bg"),
             ("fg", "code-bg"), ("link", "code-bg"), ("hl-k", "code-bg"), ("hl-s", "code-bg"), ("hl-c", "code-bg"),
             ("accent", "active-bg"), ("fg", "note-bg"), ("fg", "warn-bg"), ("fg", "target-bg"), ("fg", "input-bg"),
             ("accent", "side-bg")]
    for name, t in THEMES.items():
        for f, b in pairs:
            r = contrast(t[f], t[b])
            if r < 4.5:
                err("theme %s: %s on %s has contrast %.2f (needs 4.5)" % (name, f, b, r))


CSS_BASE = r"""/* scala-native-fltk manual. Generated by tools/gen-book.py. */
:root { --sidebar-w: 300px; }
* { box-sizing: border-box; }
html { font-size: 16px; }
body { margin: 0; color: var(--fg); background: var(--bg); font: 1rem/1.6 -apple-system, BlinkMacSystemFont, "Segoe UI", Helvetica, Arial, sans-serif; }
a { color: var(--link); text-decoration: none; } a:hover { text-decoration: underline; }
.sidebar { position: fixed; top: 0; left: 0; bottom: 0; width: var(--sidebar-w); overflow-y: auto; background: var(--side-bg);
  border-right: 1px solid var(--border); padding: 0 0 2rem 0; font-size: .92rem; }
.sidebar-title { padding: 1rem 1.2rem .5rem; }
.sidebar-title a { font-weight: 700; font-size: 1.1rem; color: var(--fg); }
.sidebar-title .sub { display: block; color: var(--muted); font-size: .8rem; }
.chapters { list-style: none; margin: 0; padding: 0 .6rem; }
.chapters li { margin: 0; }
.chapters .part-title { margin: 1.1rem .6rem .3rem; color: var(--muted); font-weight: 700; font-size: .78rem; text-transform: uppercase; letter-spacing: .04em; }
.chapters a { display: block; padding: .22rem .6rem; border-radius: 4px; color: var(--fg); }
.chapters a strong { color: var(--muted); font-weight: 600; }
.chapters a.active { background: var(--active-bg); color: var(--accent); font-weight: 600; }
.chapters .sub a { padding-left: 1.8rem; font-size: .88rem; }
.search { padding: .3rem 1rem .4rem; position: relative; }
.search input { width: 100%; padding: .4rem .6rem; border: 1px solid var(--input-border); background: var(--input-bg); color: var(--fg); border-radius: 4px; font-size: .9rem; }
#search-results { list-style: none; margin: .3rem 0 0; padding: 0; max-height: 60vh; overflow-y: auto; }
#search-results li a { display: block; padding: .2rem .4rem; border-bottom: 1px solid var(--border); font-size: .85rem; }
#search-results li .k { color: var(--muted); font-size: .75rem; margin-left: .4rem; }
.page { margin-left: var(--sidebar-w); }
.topbar { position: sticky; top: 0; background: var(--topbar-bg); border-bottom: 1px solid var(--border); padding: .5rem 1rem; display: flex; gap: 1rem; align-items: center; z-index: 5; }
.topbar .menu { cursor: pointer; font-size: 1.2rem; user-select: none; }
.book-title { font-weight: 600; color: var(--muted); flex: 1; }
.theme { position: relative; }
.theme button { font: inherit; color: var(--fg); background: none; border: 1px solid var(--border); border-radius: 4px; padding: .15rem .5rem; cursor: pointer; }
.theme ul { position: absolute; right: 0; top: 2.1rem; margin: 0; padding: .3rem 0; list-style: none; background: var(--side-bg); border: 1px solid var(--border); border-radius: 6px; box-shadow: 0 4px 14px rgba(0,0,0,.25); z-index: 20; min-width: 11rem; }
.theme ul[hidden] { display: none; }
.theme li button { display: block; width: 100%; text-align: left; border: 0; border-radius: 0; padding: .3rem .9rem; }
.theme li button:hover { background: var(--active-bg); }
.theme li button[aria-checked="true"] { color: var(--accent); font-weight: 600; }
.sidebar-toggle { display: none; }
.sidebar-toggle:checked ~ .sidebar { display: none; }
.sidebar-toggle:checked ~ .page { margin-left: 0; }
/* Wide: tables and code get the room they need; running text stays readable. */
.content { max-width: 1500px; margin: 0 auto; padding: 1rem 2.5rem 4rem; }
.content > p, .content > ul, .content > ol, .content > blockquote, .content > .admonition { max-width: 62rem; }
h1, h2, h3, h4 { line-height: 1.25; margin: 1.8em 0 .6em; }
h1 { font-size: 2rem; margin-top: .6em; } h2 { font-size: 1.5rem; border-bottom: 1px solid var(--border); padding-bottom: .2em; }
h3 { font-size: 1.15rem; } h4 { font-size: 1rem; }
h1 a.anchor, h2 a.anchor, h3 a.anchor, h4 a.anchor { color: inherit; }
code { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: .88em; background: var(--code-bg); padding: .1em .3em; border-radius: 3px; }
pre { background: var(--code-bg); border: 1px solid var(--border); border-radius: 6px; padding: .8rem 1rem; overflow-x: auto; line-height: 1.45; }
pre code { background: none; padding: 0; font-size: .85rem; }
pre .k { color: var(--hl-k); } pre .s { color: var(--hl-s); } pre .c { color: var(--hl-c); font-style: italic; }
.table-wrap { overflow-x: auto; }
table { border-collapse: collapse; margin: 1rem 0; font-size: .9rem; }
/* A long identifier wraps only if it is wider than its whole column. */
td code { overflow-wrap: break-word; }
.nb { white-space: nowrap; }
th, td { border: 1px solid var(--border); padding: .35rem .6rem; vertical-align: top; text-align: left; }
th { background: var(--code-bg); }
blockquote { margin: 1rem 0; padding: .2rem 1rem; border-left: 4px solid var(--border); color: var(--muted); }
.admonition { margin: 1rem 0; padding: .6rem 1rem; border-left: 4px solid var(--accent); background: var(--note-bg); border-radius: 4px; }
.admonition.warning, .admonition.caution { border-color: var(--warn); background: var(--warn-bg); }
.admonition-title { font-weight: 700; margin: 0 0 .3rem; }
img { max-width: 100%; }
.diagram svg { display: block; max-width: 100%; height: auto; margin: .5rem 0; }
hr { border: 0; border-top: 1px solid var(--border); margin: 2rem 0; }
.pager { display: flex; justify-content: space-between; gap: 1rem; margin-top: 3rem; padding-top: 1rem; border-top: 1px solid var(--border); }
.pager a { padding: .5rem .8rem; border: 1px solid var(--border); border-radius: 6px; max-width: 48%; }
.pager .next { margin-left: auto; text-align: right; }
span.target { scroll-margin-top: 4rem; } h1, h2, h3, h4 { scroll-margin-top: 4rem; }
:target { background: var(--target-bg); }
@media (max-width: 900px) {
  .sidebar { display: none; } .page { margin-left: 0; }
  .sidebar-toggle:checked ~ .sidebar { display: block; z-index: 10; }
  .sidebar-toggle:checked ~ .page { margin-left: 0; }
  .content { padding: 1rem; }
}
"""

CSS = theme_css() + CSS_BASE


JS = r"""// scala-native-fltk manual. Generated by tools/gen-book.py. Offline search: no fetch().
(function () {
  var root = document.body.getAttribute("data-root") || "";
  var input = document.getElementById("search");
  var list = document.getElementById("search-results");
  var index = window.SEARCH_INDEX || [];
  function render(q) {
    list.innerHTML = "";
    q = q.trim().toLowerCase();
    if (q.length < 2) return;
    var words = q.split(/\s+/), scored = [];
    for (var i = 0; i < index.length; i++) {
      var t = index[i][0].toLowerCase(), ok = true;
      for (var w = 0; w < words.length; w++) if (t.indexOf(words[w]) < 0) { ok = false; break; }
      if (!ok) continue;
      var last = t.split(/[.›]/).pop().trim();
      var s = (last === q ? 0 : last.indexOf(q) === 0 ? 1 : t.indexOf(q) === 0 ? 2 : 3) * 1000 + t.length;
      scored.push([s, index[i]]);
    }
    scored.sort(function (a, b) { return a[0] - b[0]; });
    for (var j = 0; j < Math.min(scored.length, 60); j++) {
      var e = scored[j][1], li = document.createElement("li"), a = document.createElement("a");
      a.href = root + e[1]; a.textContent = e[0];
      var k = document.createElement("span"); k.className = "k"; k.textContent = e[2];
      a.appendChild(k); li.appendChild(a); list.appendChild(li);
    }
  }
  if (input) {
    input.addEventListener("input", function () { render(input.value); });
    input.addEventListener("keydown", function (ev) {
      if (ev.key === "Enter") { var a = list.querySelector("a"); if (a) window.location.href = a.href; }
      if (ev.key === "Escape") { input.value = ""; render(""); }
    });
    document.addEventListener("keydown", function (ev) {
      if (ev.key === "s" && document.activeElement !== input && !ev.metaKey && !ev.ctrlKey) { ev.preventDefault(); input.focus(); }
      if (document.activeElement === input) return;
      if (ev.key === "ArrowLeft") { var p = document.querySelector(".pager .prev"); if (p) window.location.href = p.href; }
      if (ev.key === "ArrowRight") { var n = document.querySelector(".pager .next"); if (n) window.location.href = n.href; }
    });
  }
  // Theme picker: "auto" follows the system (prefers-color-scheme); a choice is
  // remembered in localStorage (also from file://, where browsers allow it).
  var tb = document.getElementById("theme-button"), tl = document.getElementById("theme-list");
  function currentTheme() { return document.documentElement.getAttribute("data-theme") || "auto"; }
  function markTheme() {
    var bs = tl.querySelectorAll("button");
    for (var b = 0; b < bs.length; b++) bs[b].setAttribute("aria-checked", bs[b].getAttribute("data-theme") === currentTheme() ? "true" : "false");
  }
  function showThemes(on) { tl.hidden = !on; tb.setAttribute("aria-expanded", on ? "true" : "false"); if (on) markTheme(); }
  if (tb && tl) {
    tb.addEventListener("click", function (ev) { ev.stopPropagation(); showThemes(tl.hidden); });
    tl.addEventListener("click", function (ev) {
      var t = ev.target.getAttribute && ev.target.getAttribute("data-theme");
      if (!t) return;
      if (t === "auto") document.documentElement.removeAttribute("data-theme");
      else document.documentElement.setAttribute("data-theme", t);
      try { if (t === "auto") localStorage.removeItem("fltk-book-theme"); else localStorage.setItem("fltk-book-theme", t); } catch (e) {}
      showThemes(false);
    });
    document.addEventListener("click", function () { showThemes(false); });
    document.addEventListener("keydown", function (ev) { if (ev.key === "Escape") showThemes(false); });
  }
  var active = document.querySelector(".chapters a.active");
  if (active && active.scrollIntoView) active.scrollIntoView({ block: "center" });
  // On GitHub Pages (publishing the docs/ folder) only docs/ is online: links
  // to the rest of the repository (sources, LICENSE) and to Markdown files go
  // to the same file on github.com instead. Opened from file:// or any other
  // host, nothing changes.
  if (/\.github\.io$/.test(location.hostname)) {
    var docsRoot = new URL(root + "../", location.href).pathname; // "/<repo>/"
    var repo = docsRoot.split("/")[1] || location.hostname;
    var blob = "https://github.com/" + location.hostname.split(".")[0] + "/" + repo + "/blob/HEAD/";
    var here = "docs/" + location.pathname.slice(docsRoot.length);
    var links = document.querySelectorAll("a[href]");
    for (var i = 0; i < links.length; i++) {
      var h = links[i].getAttribute("href");
      if (/^([a-z][a-z0-9+.-]*:|#|\/)/i.test(h)) continue;
      var u = new URL(h, "https://repo.invalid/" + here);
      var path = u.pathname.slice(1);
      if (path.indexOf("docs/") !== 0 || /\.md$/.test(path)) links[i].href = blob + path + u.hash;
    }
  }
})();
"""


_TABLE_RE = re.compile(r"<table.*?</table>", re.S)
_TEXT_RE = re.compile(r">([^<]+)<")
_BREAK_AFTER = re.compile(r"(::|[_/.,(]|-(?!&gt;))(?=\S)")


def soften_tables(body):
    """In tables, a token longer than 24 characters (identifiers, C++ calls, paths)
    gets optional break points (<wbr>) after _ / . :: , ( -, so a column can be
    narrower than the token and the table fits the page; "->" never breaks. Only
    text is touched, never tags or attributes; <wbr> is invisible and not copied."""
    def token(m):
        w = m.group(0)
        return w if len(html.unescape(w)) <= 24 else _BREAK_AFTER.sub(lambda b: b.group(1) + "<wbr>", w)

    def text(m):
        # browsers may break after any "-": keep C++'s "->" in one piece
        t = re.sub(r"\S+", token, m.group(1)).replace("-&gt;", '<span class="nb">-&gt;</span>')
        return ">" + t + "<"
    return _TABLE_RE.sub(lambda t: _TEXT_RE.sub(text, t.group(0)), body)


THEME_PICKER = ('<div class="theme"><button id="theme-button" type="button" aria-haspopup="true" '
                'aria-expanded="false" title="Change the theme">Theme</button>'
                '<ul id="theme-list" role="menu" hidden>%s</ul></div>' % "".join(
                    '<li><button type="button" role="menuitemradio" data-theme="%s">%s</button></li>' % (k, v)
                    for k, v in THEME_NAMES))


SNIPPET_RE = re.compile(r"^<!-- snippet: (\S+?)(?:#([\w-]+))? -->\n(`{3,})(\w*)\n(?:(.*?)\n)??\3$", re.S | re.M)


def source_region(rel, name):
    """Without a name: the whole file, minus the comment lines it starts with (its licence line).
    With one: the Lines between `// ANCHOR: name` and `// ANCHOR_END: name` (mdBook's convention), dedented,
    without other anchor lines and without lines ending in `// test-only` (what the example's
    self-test needs but a reader doesn't). None if the file or the region is missing."""
    if not exists(rel):
        return None
    lines = read(rel).split("\n")
    if name is None:
        start = next((i for i, l in enumerate(lines) if l.strip() and not l.startswith("//")), len(lines))
        return "\n".join(l.rstrip() for l in lines[start:]).strip("\n")
    try:
        start = next(i for i, l in enumerate(lines) if l.strip() == "// ANCHOR: " + name)
        end = next(i for i in range(start + 1, len(lines)) if lines[i].strip() == "// ANCHOR_END: " + name)
    except StopIteration:
        return None
    body = [l for l in lines[start + 1:end]
            if not re.match(r"\s*// ANCHOR(_END)?: ", l) and not l.rstrip().endswith("// test-only")]
    indent = min((len(l) - len(l.lstrip()) for l in body if l.strip()), default=0)
    return "\n".join(l[indent:].rstrip() for l in body).strip("\n")


def check_snippets(fix):
    """A code block right after `<!-- snippet: path#name -->` must equal that region of the (compiled,
    self-tested) source file. With --sync-snippets, rewrite the blocks instead of complaining."""
    for f in sorted(os.listdir(os.path.join(ROOT, MANUAL))):
        if not f.endswith(".md"):
            continue
        rel = MANUAL + "/" + f
        text = read(rel)

        def repl(m):
            path, name, fence, lang, body = m.groups()
            body = body or ""  # an empty block: ``` right after the opening fence
            src = posixpath.normpath(posixpath.join(MANUAL, path))
            want = source_region(src, name)
            ref = path if name is None else path + "#" + name
            if want is None:
                err("%s: snippet %s: no such file or ANCHOR region" % (rel, ref))
                return m.group(0)
            if body != want and not fix:
                err("%s: snippet %s differs from the source (run tools/gen-book.py --sync-snippets)" % (rel, ref))
            return "<!-- snippet: %s -->\n%s%s\n%s\n%s" % (ref, fence, lang, want, fence)

        new = SNIPPET_RE.sub(repl, text)
        if fix and new != text:
            with open(os.path.join(ROOT, rel), "w", encoding="utf-8") as fh:
                fh.write(new)
            print("synced snippets in " + rel)


def main():
    os.chdir(ROOT)
    check_themes()
    check_snippets("--sync-snippets" in sys.argv)
    book = Book()
    book.load_api()
    if not book.have_cfltk and "--no-cfltk" not in sys.argv:
        raise SystemExit("cfltk's sources (%s) are missing, so the FLTK C++ columns would be empty.\n"
                         "Run native/fetch.sh first, or pass --no-cfltk to generate without them." % CFLTK)
    book.compute_callers()
    book.plan()
    book.render_all()
    book.check_anchors()
    files = book.write()
    st = book.stats
    print("pages: %d (+ book.css, book.js, search-index.js)" % len(book.pages))
    s = st["core"]
    print("fltk-core public members: %d (call cfltk directly %d, through another member %d, no C call found %d)"
          % (s["total"], s["direct"], s["via"], s["none"]))
    print("fltk-effect public members: %d" % st["effect"]["total"])
    print("cfltk implementations found: %d of %d fltk-sys functions%s" % (
        len(book.impls), len(book.sys_funcs), "" if book.have_cfltk else " (cfltk sources missing: run native/fetch.sh)"))
    if ERRORS:
        print("\n%d problem(s):" % len(ERRORS), file=sys.stderr)
        for e in ERRORS:
            print("  " + e, file=sys.stderr)
        print("\nWritten anyway (--keep-going)." if "--keep-going" in sys.argv else "\nNothing written.", file=sys.stderr)
        sys.exit(1)
    print("links and anchors: all resolve")


if __name__ == "__main__":
    main()
