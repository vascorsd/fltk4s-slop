# Strings and C memory

`fltk-core` takes and returns Scala `String`s. Underneath, every string crosses into C as a
NUL-terminated UTF-8 byte array, and FLTK and cfltk have three different rules for what happens to it.
This chapter explains those rules, what the library does with each, and what to watch for if you call
`fltk.sys` directly.

## Strings going into C

Scala Native's `toCString(s)` (from `scala.scalanative.unsafe`) copies a `String` into memory
allocated in a `Zone`, and the zone frees it when its block ends. Most setters look like this one,
from [`Widget.label_=`](api:Widget.label_=) in [Widget.scala](../../modules/fltk-core/src/main/scala/fltk/Widget.scala):

```scala
final def label_=(s: String): Unit = { val q = p; Zone(ops.set_label(q, toCString(s))) }
```

This is safe only because cfltk's `Fl_X_set_label` calls FLTK's `copy_label`, which copies the text.
The zone's memory is freed right after the call, and FLTK keeps its own copy.

FLTK and cfltk handle string arguments in three ways:

| What C does with the pointer | Examples | What the library does |
|---|---|---|
| Copies it during the call | `set_label` (`copy_label`), `set_tooltip` (`copy_tooltip`), `Fl_Text_Buffer_set_text`, dialogs | A `Zone` string, freed after the call. |
| Keeps the pointer, never frees it | Widget constructors `X_new(x, y, w, h, title)`, `Browser::column_widths`, `File_Browser::filter`, `File_Chooser` strings, `Fl::set_font`, `fl_add_symbol` names | Constructors get `NULL` and the label is set afterwards with `copy_label`. For the rest, a `malloc`'d copy that the library owns: freed when the widget is deleted, or kept for the life of the process (fonts, symbols). |
| Keeps the pointer and may `free()` it itself | Menu item labels added through `Fl_Menu_::add` | Labels go through `add`, which copies. `MenuItem.label_=` passes a `malloc`'d copy, so FLTK's `free()` is valid. |

The constructor case is the one that bites every binding. cfltk's `Fl_Button_new(x, y, w, h, title)`
passes `title` to FLTK's constructor, which stores the pointer without copying it. With a zone string,
the label points at freed memory as soon as the zone ends. The internal `Widget.create` therefore passes `null`
and then sets the label:

```scala
val wd = wrap(ops.`new`(x, y, w, h, null))
if label.nonEmpty then wd.label = label
```

([Widget.scala](../../modules/fltk-core/src/main/scala/fltk/Widget.scala);
[Findings 2.1](../FINDINGS.md#21-constructors-and-label-setters-keep-the-callers-pointer-cfltkfltk-behaviour-high)
and [2.2](../FINDINGS.md#22-setters-that-keep-pointers-browsercolumn_widths-file_browserfilter-file_chooser-strings-fl_add_symbol-names-fltk-behaviour);
[`upstreambugs/pointers_kept`](../EXAMPLES.md#upstreambugs-pointers-kept) shows that FLTK still keeps
them.)

Arrays follow the same rules. [`columnWidths_=`](api:BrowserExt.columnWidths_=) copies the widths
into `malloc`'d memory, gives FLTK the pointer, and frees the copy when it is replaced or when the
browser is deleted ([Browser.scala](../../modules/fltk-core/src/main/scala/fltk/Browser.scala)).

## Strings coming out of C

Getters return one of two kinds of pointer:

- **Borrowed**: the string belongs to FLTK and stays valid only until the widget changes. Most
  getters (`label`, `tooltip`, `Input.value`) return one. The library copies it into a Scala `String`
  at once. `null` becomes `""` or `None`.
- **Owned by the caller**: `Fl_Text_Buffer_text`, `selection_text`, `line_text`, `text_range`, and the
  terminal's text functions return `malloc`'d memory. The library copies the string and frees the C
  memory with cfltk's `Fl_free_str` ([Findings 2.3](../FINDINGS.md#23-text-getters-return-mallocd-strings-that-the-caller-must-free-cfltk-api-contract),
  [`regress/text_buffer_text_freed`](../EXAMPLES.md#regress-text-buffer-text-freed)).

[`TextBuffer.text`](api:TextBuffer.text) is the second kind:

```scala
def text: String = NativeStrings.takeMalloced(t.Fl_Text_Buffer_text(p)).getOrElse("")
```

([TextBuffer.scala](../../modules/fltk-core/src/main/scala/fltk/TextBuffer.scala),
[NativeStrings.scala](../../modules/fltk-core/src/main/scala/fltk/NativeStrings.scala)).

A few cfltk functions return memory that is wrong to free with `free()`, or don't terminate their
result. The library works around them:

- `Fl_Tree_item_pathname` ignores the buffer length and doesn't write a terminator, so
  [`Tree.itemPathname`](api:Tree.itemPathname) passes a zeroed 257-byte buffer
  ([Findings 2.6](../FINDINGS.md#26-fl_tree_item_pathname-ignores-the-callers-buffer-length-and-doesnt-terminate-cfltk-bug)).
- `Fl_Tree_Item_label` returns `new[]` memory and crashes on an item without a label. The library
  never creates such an item
  ([Findings 2.7](../FINDINGS.md#27-fl_tree_item_label-returns-new-memory-and-crashes-on-an-item-with-no-label-cfltk-bug)).
- `fl_read_image` with a `NULL` buffer returns `new[]` memory, so [`Draw.readImage`](api:Draw.readImage)
  passes its own array instead.

## UTF-8 and byte positions

FLTK works in UTF-8 and counts in **bytes**. Positions in inputs and text buffers are byte offsets
into the UTF-8 text, not `String` indices: [`InputExt.position`](api:InputExt.position),
[`InputExt.mark`](api:InputExt.mark), [`InputExt.replace`](api:InputExt.replace) and every
`TextBuffer` position. For ASCII text they are the same. For other text, convert, for example with
`s.substring(0, i).getBytes("UTF-8").length`.

A text display's style buffer needs one style byte per text byte, including newlines and every byte
of a multi-byte character. FLTK reads only the style of a character's first byte, so the value of the
others doesn't matter, but the lengths must match ([Findings 13](../FINDINGS.md#13-from-fltks-and-fltk-rss-own-documentation)).

## Characters with a meaning

- **NUL.** C strings end at the first `\u0000`, so FLTK sees only the text before it. fltk-rs rejects
  such strings; here they are cut
  ([`regress/nul_in_strings`](../EXAMPLES.md#regress-nul-in-strings)).
  [`TextBuffer.appendBytes`](api:TextBuffer.appendBytes) takes raw bytes, NULs included.
- **`@` and `&` in labels.** A leading or trailing `@` draws a symbol, and `&` marks a keyboard
  shortcut. [`Labels.escape`](api:Labels.escape) doubles both
  ([`regress/label_special_chars`](../EXAMPLES.md#regress-label-special-chars)).
- **`/` and `_` in menu paths.** `/` separates submenus, and a leading `_` adds a divider after the
  item. Escape `/` as `\/` in an item's name.
- **`%` in dialog text.** FLTK's dialogs are printf-style, but cfltk passes your text as an argument
  to `"%s"`, so write `%` as is ([`regress/message_percent`](../EXAMPLES.md#regress-message-percent)).

## When you call `fltk.sys` yourself

The raw layer is a 1:1 copy of cfltk's C API, with no checks. Before calling a function, read its
implementation in cfltk (the API reference shows the body of each one) and decide:

1. Does it copy the string or keep the pointer? If it keeps it, pass `malloc`'d memory that outlives
   the widget, not a zone string.
2. Does it return memory you must free? If it's a cfltk-allocated string, free it with
   `fltk.sys.term.Fl_free_str`.
3. Can it block? Then it is declared `@blocking`. Never leave an extra, unbalanced `Fl_lock()` on the
   GUI thread; on a worker, take the lock explicitly around raw calls
   ([Threads and the event loop](concepts-threading.md#fltks-lock-and-the-garbage-collector)).

`Zone` memory is the right choice for strings and arrays that C copies or reads only during the call,
which is most of them.
