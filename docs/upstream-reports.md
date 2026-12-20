# Draft upstream reports (NOT filed)

These are drafts for a human to review, re-check against the current upstream `main`, and file if
they still apply. AI agents found and wrote them, and they were verified only against the pinned
commits in [FINDINGS.md](FINDINGS.md). Before filing anything, search the tracker for duplicates.

Suggested order: cfltk first (it is the shared base), then fltk-rs, whose issues are mostly
inherited.

---

## cfltk (https://github.com/MoAlyousef/cfltk), against 1.5.24 `f14494e8`

### 1. `Fl_Menu_*_set_mode` calls the getter

`src/cfl_menu.cpp:104-106`

```cpp
void widget##_set_mode(widget *self, int i, int fl) {
    LOCK(self->mode(fl));          // calls int mode(int i) const
}
```

Expected: `self->mode(i, fl)`. Today the call does nothing, and it can read out of bounds when `fl`
is larger than the menu size.

### 2. `Fl_choice*` crashes when button 2 is NULL

`src/cfl_dialog.cpp:135,148,156`: `strlen(b2)` is called without a null check. NULL is the natural way
to say "no third button" in C, so either guard it (`if (!b2 || !*b2) b2 = nullptr;`) or document that
callers must pass `""`.

### 3. `Fl_draw5` dereferences `img` unconditionally

`src/cfl_draw.cpp:556-566`: `(Fl_Image *)*img`, where the parameter is `void **img`. Passing NULL, the
natural "no image", crashes. Suggest `img ? (Fl_Image *)*img : nullptr`, or a `void *img` parameter.

### 4. `Fl_Surface_Device_pop_current` always returns NULL

`src/cfl_surface.cpp:28-31`: the result of `pop_current()` is discarded:
`LOCK(Fl_Surface_Device::pop_current());` then `return ret;` with `ret` still `nullptr`. Suggest
`LOCK(ret = Fl_Surface_Device::pop_current());`.

### 5. `Fl_SVG_File_Surface_new` doesn't check `fopen`

`src/cfl_surface.cpp:91`: an unwritable path gives a surface holding a NULL `FILE*`. Suggest
returning NULL.

### 6. `Fl_Tree_close` ignores `docallback`

`src/cfl_tree.cpp:199-201`: `self->close(path, 1)` should be `self->close(path, docallback)`.

### 7. `Fl_Tree_item_pathname`: no terminator, buffer length ignored

`src/cfl_tree.cpp:609-619`: `strncpy(pathname, temp, strlen(temp))` copies no terminator and ignores
`pathnamelen`. Suggest `snprintf(pathname, pathnamelen, "%s", temp)`, or passing `pathname`/`pathnamelen`
straight to `item_pathname`.

### 8. `Fl_Tree_Item_label` crashes on unlabeled items; allocator mismatch

`src/cfl_tree.cpp:710-715`: `strlen(label)` with no null check, and the returned buffer comes from
`new[]` while the other string getters in the API use `malloc` (freed with `Fl_free_str`). Suggest
`strdup` and a null return.

### 9. `Fl_capture_window_part` returns row pointers and leaks the image

`src/cfl_draw.cpp:623-629`: the `Fl_RGB_Image*` from `fl_capture_window` is never freed, and
`tmp->data()` is a `const char* const*` array of row pointers, not the pixel buffer. Suggest returning a
copied pixel buffer (with its size), or the image.

### 10. `Fl_JPEG_Image_from` has no length parameter

`src/cfl_image.cpp:225`: `new Fl_JPEG_Image(nullptr, data)`. A truncated or malicious buffer is read
past its end. FLTK 1.4 has `Fl_JPEG_Image(const char *name, const unsigned char *data, int maxsize)`.
Suggest adding a length parameter. FLTK confirms the risk for untrusted data in
[fltk #1601](https://github.com/fltk/fltk/issues/1601) (open), where a maintainer says passing the
data length "will make this risk go away".

### 11. `Fl_Tiled_Image_new` leaks its copy

`src/cfl_image.cpp:135-137`: `new Fl_Tiled_Image(i->copy(), w, h)`. The tiled image is built with
`alloc_image_ = 0`, so the copy is never freed.

### 12. `Fl_RGB_Image_from_pixmap` dereferences before its null check

`src/cfl_image.cpp:175-177`: it calls `pxm->data_w()` before `if (pxm && ...)`.

### 13. `Fl_Shared_Image_from_rgb(rgb, 0)` leaks

`src/cfl_image.cpp:368-370`: it always passes `rgb->copy()`. With `own_it = 0`, nothing owns the copy.

### 14. `Fl_ICO_Image_icondirentry` size

`src/cfl_image.cpp:387-388`: `*size = idcount()` is an entry count, not a byte size. The
`memcpy(temp, ret, *size)` right after it (`:390`) then copies `*size` **bytes** into an array of
`*size` entries, so only the first bytes of the entries are copied and the rest is uninitialised.

### 15. `Fl_RGB_Image_new` with a negative `ld`

`src/cfl_image.cpp:143-151`: `abs(ld)` sizes the buffer, but the copy treats the data as top-down.
FLTK's own negative-`ld` convention (bottom-up rows) is lost.

### 16. `*_set_highlight_data` leaks a style table per call

`src/cfl_text.cpp:98-107`: a new `Style_Table_Entry[sz]` on every call, and the previous table is never
freed (`Fl_Text_Display` doesn't own it). Suggest keeping the table per widget and freeing it on the
next call and on deletion.

### 17. Window `set_icon` casts any image to `Fl_RGB_Image*`

`src/cfl_window.cpp:131-133`. Suggest converting with `Fl_RGB_Image(const Fl_Pixmap*)` or a
`copy()`-to-RGB path, or documenting that only RGB images are accepted. The `icon()` getter
(lines 134-136) returns FLTK's legacy platform icon data, not an `Fl_Image*`.

The same cast is in `set_cursor_image` (`:212-216`, `(const Fl_RGB_Image *)image`) and in
`set_icons` (`:271-273`, `(const Fl_RGB_Image **)images`), and `set_icons` doesn't take the lock
(no `LOCK(...)`, unlike its neighbours). Same lines on cfltk `main`.

### 18. Synthetic event 28

`include/cfltk/cfl_widget.hpp:61`: `Fl::handle(28, top_window())`. Undocumented, and it
crashed at least zfltk (enum conversion). A named constant in `cfl_enums.h` would help bindings.

More urgent for cfltk2 (`main`, which targets FLTK 1.5): FLTK 1.5 gives 28 to `FL_BEFORE_TOOLTIP`
(and 29 to `FL_BEFORE_MENU`, 30/31 to `FL_APP_ACTIVATE`/`FL_APP_DEACTIVATE`, FLTK master
`FL/Enumerations.H`), so a widget handler can no longer tell cfltk's resize notice from a tooltip
event. cfltk2 still sends 28 (`include/cfltk2/cfl_widget.hpp:61`). Suggest a number FLTK doesn't use.

### 19. `Fl_Menu_Item_new` arrays can't grow

`src/cfl_menu.cpp:201-209` allocates exactly `sz + 1` items, while `Fl_Menu_Item_add`/`insert`
(`:451`, `:462`) assume FLTK's growable array. Document it, or allocate through `Fl_Menu_Item::add`'s
expectations.

---

### 20. Shared images as tree icons or window shapes are deleted while still pooled

`src/cfl_tree.cpp:410-414` (`Fl_Tree_set_usericon`), `:1059-1063` (`Fl_Tree_Item_set_usericon`) and
`src/cfl_window.cpp:192-196` (`*_set_shape`) store `img->copy()` and `delete` the previous one. For an
`Fl_Shared_Image`, `copy()` returns the pooled image itself (with its refcount raised), so the
`delete` frees an image the pool still holds; setting the same shared image twice crashed here
(FINDINGS 3.15). Suggest `old->release()` when the old image is an `Fl_Shared_Image`. Separately,
`Fl_Tree_set_openicon` / `set_closeicon` (`:424-438`) store a copy and never free the previous one.

### 21. `Fl_watch_widget_pointer` watches its own parameter

`src/cfl.cpp:895-905`: `Fl::watch_widget_pointer(w)` takes `Fl_Widget *&` and later writes NULL
through it, but `w` is the function's by-value parameter, so FLTK keeps the address of a stack slot
that is gone when the function returns (FINDINGS 8.11). Suggest taking `Fl_Widget **`.

---

## fltk-rs (https://github.com/fltk-rs/fltk-rs), against 1.5.24 `fbc13b49`

### A. `XbmImage::load` always fails

`fltk/src/image.rs:720`: `if Fl_XBM_Image_fail(image_ptr) < 0`. FLTK's `Fl_Image::fail()` returns
`ERR_NO_IMAGE` whenever depth is 0 (`src/Fl_Image.cxx:203-210`), and bitmaps always have depth 0. Check
`w() > 0 && h() > 0` instead. `TiledImage` has the same problem if `fail()` is used on it.
FLTK master fixed `fail()` for bitmaps ([ad537edd](https://github.com/fltk/fltk/commit/ad537eddce76482de084fb6202c38649afe0b1fa),
not on `branch-1.4`), so this goes away once fltk-rs moves to FLTK 1.5; worth filing for 1.5.x only.
Tiled images still have `count_ == 0` there, so they would still fail (from reading, not tested).

### B. `TextBuffer::remove_modify_callback` can't remove anything

`fltk/src/text.rs:658-667`: it boxes a new closure and passes its pointer as `data`. FLTK matches
on `(cb, data)`, so it never matches the registered one, and the new box leaks. The same applies to
`remove_modify_callback2`. Suggest returning a handle from `add_modify_callback`.

### C. `MenuExt::set_mode` does nothing

Inherited from cfltk #1 above.

### D. Pointer-keeping setters leak by design

`FileBrowser::set_filter` leaks one string per call (its comment says the C++ side deletes it; FLTK
only stores it, `src/Fl_File_Browser.cxx:482-490`). Separately, `SimpleTerminal::text()` doesn't free
cfltk's malloc'd result. (`Browser::set_column_widths` was fixed in 1.5.24, fltk-rs #1698.)

---

## FLTK (https://github.com/fltk/fltk)

Nothing here is a confirmed bug; the `fl_read_image` alpha item (FINDINGS 3.7) may be one. Possible
documentation improvements:

- `Fl::remove_timeout(cb, NULL)` removes *every* timeout with `cb`. This is documented, but language
  bindings regularly trip on it (pyFltk, MoonFLTK).
- An extra, *unbalanced* `Fl::lock()` on the main thread starves workers, because `Fl::wait` releases
  the lock only once. The docs already require balanced calls (`advanced.dox`), so this is at most a
  clarification.
- `fl_read_image` with `alpha != 0` on macOS image surfaces returns the surface's own alpha (0)
  instead of the requested value. *This needs a minimal C++ reproduction before reporting*: it was only
  observed through cfltk.
