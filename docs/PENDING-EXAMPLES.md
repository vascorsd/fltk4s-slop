# FLTK's own test/ and examples/ programs: port status

Generated from FLTK 1.4.5 [`a4b9c297`](https://github.com/fltk/fltk/tree/a4b9c2975a2d67435300e3f96a02c751dc458a04) as vendored by cfltk 1.5.24.
These are the obvious next examples to port. All of them are LGPL-2.0 with the FLTK exceptions
(see ../NOTICE.md): ports would carry FLTK's copyright header, as the 8 second-hand ports already do.

Summary: 16 blocked: no GL in cfltk build, 53 candidate, 78 easy candidate, 2 needs FLUID UI translated by hand, 8 ported (second-hand) (157 programs).

"easy candidate" means 150 lines or fewer, with no GL and no FLUID. Line counts include the license header.

| Program | Lines | What it is | Needs | Status |
|---|---:|---|---|---|
| [`test/CubeMain.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/CubeMain.cxx) | 32 | (no description line) |  | easy candidate |
| [`test/CubeView.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/CubeView.cxx) | 167 | CubeView class implementation | OpenGL | blocked: no GL in cfltk build |
| [`test/adjuster.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/adjuster.cxx) | 51 | Adjuster test program |  | easy candidate |
| [`test/animated.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/animated.cxx) | 147 | Alpha rendering benchmark program |  | easy candidate |
| [`test/arc.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/arc.cxx) | 82 | Arc drawing test program |  | ported (second-hand) |
| [`test/ask.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/ask.cxx) | 170 | Standard dialog test program |  | candidate |
| [`test/bitmap.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/bitmap.cxx) | 67 | Bitmap label test program |  | easy candidate |
| [`test/blocks.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/blocks.cxx) | 1092 | (no description line) |  | candidate |
| [`test/boxtype.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/boxtype.cxx) | 185 | Boxtype test program |  | candidate |
| [`test/browser.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/browser.cxx) | 231 | Browser test program |  | candidate |
| [`test/button.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/button.cxx) | 55 | Button/callback test program |  | easy candidate |
| [`test/buttons.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/buttons.cxx) | 71 | Another button test program |  | easy candidate |
| [`test/cairo_test.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/cairo_test.cxx) | 219 | Cairo drawing test program |  | candidate |
| [`test/checkers.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/checkers.cxx) | 1363 | Checkers game |  | candidate |
| [`test/clipboard.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/clipboard.cxx) | 223 | Clipboard display test application | platform dialog/menu | candidate |
| [`test/clock.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/clock.cxx) | 57 | Clock test program |  | easy candidate |
| [`test/colbrowser.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/colbrowser.cxx) | 322 | X Color Browser demo program |  | candidate |
| [`test/color_chooser.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/color_chooser.cxx) | 143 | Color chooser test program |  | easy candidate |
| [`test/contrast.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/contrast.cxx) | 494 | Contrast function test program |  | candidate |
| [`test/coordinates.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/coordinates.cxx) | 126 | Coordinate demonstration program |  | easy candidate |
| [`test/cube.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/cube.cxx) | 441 | OpenGL test program | OpenGL, platform dialog/menu | blocked: no GL in cfltk build |
| [`test/cursor.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/cursor.cxx) | 127 | Cursor test program |  | easy candidate |
| [`test/curve.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/curve.cxx) | 100 | Curve test program |  | ported (second-hand) |
| [`test/demo.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/demo.cxx) | 659 | Main demo program |  | candidate |
| [`test/device.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/device.cxx) | 786 | Device test program | platform dialog/menu | candidate |
| [`test/doublebuffer.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/doublebuffer.cxx) | 111 | Double-buffering test program |  | easy candidate |
| [`test/editor.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/editor.cxx) | 1105 | A simple text editor program | platform dialog/menu | candidate |
| [`test/file_chooser.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/file_chooser.cxx) | 412 | File chooser test program. |  | candidate |
| [`test/flex_demo.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/flex_demo.cxx) | 162 | Fl_Flex demo program |  | candidate |
| [`test/flex_login.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/flex_login.cxx) | 142 | Fl_Flex demo program |  | easy candidate |
| [`test/fltk-versions.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fltk-versions.cxx) | 142 | Library version test program |  | easy candidate |
| [`test/fonts.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fonts.cxx) | 378 | Font demo program |  | candidate |
| [`test/forms.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/forms.cxx) | 193 | Another forms demo |  | candidate |
| [`test/fractals.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fractals.cxx) | 826 | Fractal drawing demo | OpenGL | blocked: no GL in cfltk build |
| [`test/fracviewer.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fracviewer.cxx) | 534 | (no description line) | OpenGL | blocked: no GL in cfltk build |
| [`test/fullscreen.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/fullscreen.cxx) | 363 | Fullscreen test program | OpenGL | blocked: no GL in cfltk build |
| [`test/gl_overlay.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/gl_overlay.cxx) | 143 | OpenGL overlay test program | OpenGL | blocked: no GL in cfltk build |
| [`test/glpuzzle.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/glpuzzle.cxx) | 1512 | OpenGL puzzle demo | OpenGL | blocked: no GL in cfltk build |
| [`test/glut_test.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/glut_test.cxx) | 172 | GLUT test program | OpenGL | blocked: no GL in cfltk build |
| [`test/grid_alignment.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_alignment.cxx) | 203 | Fl_Grid demo program |  | candidate |
| [`test/grid_buttons.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_buttons.cxx) | 75 | Fl_Grid demo program |  | easy candidate |
| [`test/grid_dialog.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_dialog.cxx) | 160 | Fl_Grid based dialog window |  | candidate |
| [`test/grid_login.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/grid_login.cxx) | 94 | Fl_Grid demo program |  | easy candidate |
| [`test/handle_events.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/handle_events.cxx) | 125 | Event test program | OpenGL | blocked: no GL in cfltk build |
| [`test/handle_keys.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/handle_keys.cxx) | 406 | Keyboard event test program |  | candidate |
| [`test/hello.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/hello.cxx) | 31 | Hello, World! program |  | easy candidate |
| [`test/help_dialog.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/help_dialog.cxx) | 64 | Fl_Help_Dialog test program. |  | easy candidate |
| [`test/icon.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/icon.cxx) | 61 | Window icon test program |  | easy candidate |
| [`test/iconize.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/iconize.cxx) | 68 | Iconize test program |  | easy candidate |
| [`test/image.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/image.cxx) | 146 | Fl_Image test program |  | easy candidate |
| [`test/input.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/input.cxx) | 164 | Input field test program |  | candidate |
| [`test/input_choice.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/input_choice.cxx) | 97 | Test program for Fl_Input_Choice and Fl_Choice |  | easy candidate |
| [`test/keyboard.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/keyboard.cxx) | 154 | Keyboard/event test program | FLUID UI | needs FLUID UI translated by hand |
| [`test/label.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/label.cxx) | 238 | Label test program |  | candidate |
| [`test/line_style.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/line_style.cxx) | 162 | Line style demo |  | candidate |
| [`test/line_style_docs.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/line_style_docs.cxx) | 151 | Line style image (docs) |  | candidate |
| [`test/list_visuals.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/list_visuals.cxx) | 212 | Visual list utility |  | candidate |
| [`test/mandelbrot.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/mandelbrot.cxx) | 284 | Mandelbrot set demo | FLUID UI | needs FLUID UI translated by hand |
| [`test/menubar.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/menubar.cxx) | 308 | Menubar test program | platform dialog/menu | candidate |
| [`test/message.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/message.cxx) | 54 | Message test program |  | easy candidate |
| [`test/minimum.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/minimum.cxx) | 67 | Minimal update test program |  | easy candidate |
| [`test/native-filechooser.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/native-filechooser.cxx) | 169 | Simple test of the Fl_Native_File_Chooser. | platform dialog/menu | candidate |
| [`test/navigation.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/navigation.cxx) | 68 | Navigation test program |  | easy candidate |
| [`test/offscreen.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/offscreen.cxx) | 264 | Offscreen drawing test program |  | candidate |
| [`test/output.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/output.cxx) | 90 | Output test program |  | easy candidate |
| [`test/overlay.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/overlay.cxx) | 71 | Overlay window test program |  | easy candidate |
| [`test/pack.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pack.cxx) | 142 | Fl_Pack or Fl_Flex test program |  | easy candidate |
| [`test/pixmap.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pixmap.cxx) | 124 | Pixmap label test program |  | easy candidate |
| [`test/pixmap_browser.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/pixmap_browser.cxx) | 168 | A shared image test program | platform dialog/menu | candidate |
| [`test/resize-arrows.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-arrows.cxx) | 59 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example1.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example1.cxx) | 128 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example2.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example2.cxx) | 132 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example3a.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example3a.cxx) | 119 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example3b.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example3b.cxx) | 119 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example3c.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example3c.cxx) | 126 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example4a.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example4a.cxx) | 99 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example4b.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example4b.cxx) | 115 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example5a.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5a.cxx) | 97 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example5b.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5b.cxx) | 122 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resize-example5c.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resize-example5c.cxx) | 114 | Resize example for use in the Fast Light Tool Kit (FLTK) documentation. |  | easy candidate |
| [`test/resizebox.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/resizebox.cxx) | 87 | Resize box test program |  | easy candidate |
| [`test/rotated_text.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/rotated_text.cxx) | 213 | Label test program |  | candidate |
| [`test/scroll.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/scroll.cxx) | 129 | Fl_Scroll test program |  | easy candidate |
| [`test/shadow_variables.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/shadow_variables.cxx) | 29 | Public header compilation test program |  | easy candidate |
| [`test/shape.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/shape.cxx) | 103 | Tiny OpenGL demo program | OpenGL | blocked: no GL in cfltk build |
| [`test/subwindow.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/subwindow.cxx) | 177 | Nested window test program |  | candidate |
| [`test/sudoku.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/sudoku.cxx) | 1443 | (no description line) | platform dialog/menu | candidate |
| [`test/symbols.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/symbols.cxx) | 146 | Symbol test program |  | easy candidate |
| [`test/table.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/table.cxx) | 506 | Simple demonstration class to derive from Fl_Table_Row |  | candidate |
| [`test/threads.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/threads.cxx) | 194 | Threading example program |  | candidate |
| [`test/tile.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tile.cxx) | 134 | Fl_Tile test program |  | easy candidate |
| [`test/tiled_image.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/tiled_image.cxx) | 87 | Fl_Tiled_Image test program |  | ported (second-hand) |
| [`test/twowin.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/twowin.cxx) | 54 | Cross-window focus test program |  | easy candidate |
| [`test/unittest_about.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_about.cxx) | 56 | Unit tests | unittest module | easy candidate |
| [`test/unittest_circles.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_circles.cxx) | 214 | Unit tests | OpenGL, unittest module | blocked: no GL in cfltk build |
| [`test/unittest_complex_shapes.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_complex_shapes.cxx) | 435 | Unit tests | OpenGL, unittest module | blocked: no GL in cfltk build |
| [`test/unittest_core.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_core.cxx) | 423 | Unit tests | unittest module | candidate |
| [`test/unittest_fast_shapes.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_fast_shapes.cxx) | 384 | Unit tests | OpenGL, unittest module | blocked: no GL in cfltk build |
| [`test/unittest_images.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_images.cxx) | 312 | Unit tests | unittest module | candidate |
| [`test/unittest_points.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_points.cxx) | 309 | Unit tests | OpenGL, unittest module | blocked: no GL in cfltk build |
| [`test/unittest_schemes.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_schemes.cxx) | 339 | Unit tests | unittest module | candidate |
| [`test/unittest_scrollbarsize.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_scrollbarsize.cxx) | 257 | Unit tests | unittest module | candidate |
| [`test/unittest_symbol.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_symbol.cxx) | 93 | Unit tests | unittest module | ported (second-hand) |
| [`test/unittest_terminal.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_terminal.cxx) | 98 | Unit tests | unittest module | easy candidate |
| [`test/unittest_text.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_text.cxx) | 107 | Unit tests | unittest module | easy candidate |
| [`test/unittest_unicode.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_unicode.cxx) | 119 | Unit tests | unittest module | easy candidate |
| [`test/unittest_viewport.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittest_viewport.cxx) | 51 | Unit tests | unittest module | easy candidate |
| [`test/unittests.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/unittests.cxx) | 477 | Unit tests | unittest module | candidate |
| [`test/utf8.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/utf8.cxx) | 728 | UTF-8 test program |  | candidate |
| [`test/windowfocus.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/windowfocus.cxx) | 58 | Cross-window show/focus test program |  | easy candidate |
| [`test/wizard.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/test/wizard.cxx) | 66 | (no description line) |  | easy candidate |
| [`examples/OpenGL3-glut-test.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/OpenGL3-glut-test.cxx) | 226 | Tiny OpenGL v3 + glut demo program | OpenGL | blocked: no GL in cfltk build |
| [`examples/OpenGL3test.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/OpenGL3test.cxx) | 265 | Tiny OpenGL v3 demo program | OpenGL | blocked: no GL in cfltk build |
| [`examples/animgifimage-play.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage-play.cxx) | 237 | Also demonstrates how to use a single animation |  | candidate |
| [`examples/animgifimage-resize.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage-resize.cxx) | 185 | Test program for Fl_Anim_GIF_Image::copy(). |  | candidate |
| [`examples/animgifimage-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage-simple.cxx) | 40 | Minimal program for displaying an animated GIF file |  | easy candidate |
| [`examples/animgifimage.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/animgifimage.cxx) | 303 | Test program for displaying animated GIF files using the |  | candidate |
| [`examples/browser-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/browser-simple.cxx) | 79 | Simple Fl_Browser widget example. - erco 07/26/2019 |  | easy candidate |
| [`examples/cairo-draw-x.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/cairo-draw-x.cxx) | 65 | Simple demo of drawing an "X" in Cairo (antialiased lines) |  | easy candidate |
| [`examples/callbacks.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/callbacks.cxx) | 151 | Callback macros example program |  | candidate |
| [`examples/chart-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/chart-simple.cxx) | 66 | (no description line) |  | easy candidate |
| [`examples/draggable-group.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/draggable-group.cxx) | 270 | fltk.general, thread "[fltk.general] Draggable Group for examples FLTK": |  | candidate |
| [`examples/grid-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/grid-simple.cxx) | 50 | Fl_Grid Example Program |  | easy candidate |
| [`examples/howto-add_fd-and-popen.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-add_fd-and-popen.cxx) | 71 | (no description line) |  | easy candidate |
| [`examples/howto-browser-with-icons.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-browser-with-icons.cxx) | 180 | (no description line) |  | candidate |
| [`examples/howto-drag-and-drop.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-drag-and-drop.cxx) | 152 | A simple demo of 'drag and drop' with FLTK. |  | candidate |
| [`examples/howto-draw-an-x.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-draw-an-x.cxx) | 48 | (no description line) |  | easy candidate |
| [`examples/howto-flex-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-flex-simple.cxx) | 63 | Very simple Fl_Flex demo program |  | easy candidate |
| [`examples/howto-menu-with-images.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-menu-with-images.cxx) | 216 | (no description line) |  | candidate |
| [`examples/howto-parse-args.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-parse-args.cxx) | 106 | (no description line) |  | easy candidate |
| [`examples/howto-remap-numpad-keyboard-keys.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-remap-numpad-keyboard-keys.cxx) | 87 | Numeric keypad demo program |  | easy candidate |
| [`examples/howto-simple-svg.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-simple-svg.cxx) | 70 | Simple example of how to use an SVG image in an FLTK program. |  | easy candidate |
| [`examples/howto-text-over-image-button.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/howto-text-over-image-button.cxx) | 76 | Simple example of a button with text over an image |  | easy candidate |
| [`examples/menubar-add.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/menubar-add.cxx) | 78 | An example of using Fl_Menu_Bar's add() to dynamically create menubars | platform dialog/menu | ported (second-hand) |
| [`examples/nativefilechooser-simple-app.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/nativefilechooser-simple-app.cxx) | 146 | An example of how to use Fl_Native_File_Chooser to open & save files. | platform dialog/menu | easy candidate |
| [`examples/nativefilechooser-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/nativefilechooser-simple.cxx) | 71 | Simple example of using Fl_Native_File_Chooser. | platform dialog/menu | easy candidate |
| [`examples/progress-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/progress-simple.cxx) | 72 | (no description line) |  | easy candidate |
| [`examples/shapedwindow.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/shapedwindow.cxx) | 124 | shapedwindow example source file |  | easy candidate |
| [`examples/simple-terminal.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/simple-terminal.cxx) | 54 | (no description line) |  | easy candidate |
| [`examples/table-as-container.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-as-container.cxx) | 157 | Originally the 'widgettable.cxx' example program that came with |  | candidate |
| [`examples/table-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-simple.cxx) | 115 | Simple example of using Fl_Table - Greg Ercolano 11/29/2010 |  | easy candidate |
| [`examples/table-sort.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-sort.cxx) | 304 | table-sort -- An example application using a sortable Fl_Table |  | candidate |
| [`examples/table-spreadsheet-with-keyboard-nav.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-spreadsheet-with-keyboard-nav.cxx) | 338 | Simple example of an interactive spreadsheet using Fl_Table. |  | candidate |
| [`examples/table-spreadsheet.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-spreadsheet.cxx) | 273 | Simple example of an interactive spreadsheet using Fl_Table. |  | candidate |
| [`examples/table-with-keynav.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-keynav.cxx) | 176 | Started with the "testkeyboardnav.cxx" example from the original |  | candidate |
| [`examples/table-with-right-click-menu.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-right-click-menu.cxx) | 131 | Simple example of using Fl_Table with popup menus - Greg Ercolano 12/16/2023 |  | easy candidate |
| [`examples/table-with-right-column-stretch-fit.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/table-with-right-column-stretch-fit.cxx) | 147 | (no description line) |  | easy candidate |
| [`examples/tabs-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tabs-simple.cxx) | 77 | Simple Fl_Tabs widget example. |  | easy candidate |
| [`examples/textdisplay-with-colors.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/textdisplay-with-colors.cxx) | 53 | For an example of a color text *editor*, see the 'editor' |  | ported (second-hand) |
| [`examples/texteditor-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/texteditor-simple.cxx) | 47 | A simple example of Fl_Text_Editor |  | easy candidate |
| [`examples/texteditor-with-dynamic-colors.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/texteditor-with-dynamic-colors.cxx) | 132 | to text while the user types. For demonstration purposes, we trivially |  | easy candidate |
| [`examples/tree-as-container.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-as-container.cxx) | 84 | (no description line) |  | easy candidate |
| [`examples/tree-custom-draw-items.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-custom-draw-items.cxx) | 192 | This demonstrates that item content can be dynamic and highly customized. |  | candidate |
| [`examples/tree-custom-sort.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-custom-sort.cxx) | 75 | Simple Fl_Tree custom (numeric) sort example. - erco 12/16/2013 |  | easy candidate |
| [`examples/tree-of-tables.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-of-tables.cxx) | 141 | (no description line) |  | ported (second-hand) |
| [`examples/tree-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/tree-simple.cxx) | 85 | Simple Fl_Tree widget example. - erco 06/05/2010 |  | ported (second-hand) |
| [`examples/wizard-simple.cxx`](https://github.com/fltk/fltk/blob/a4b9c2975a2d67435300e3f96a02c751dc458a04/examples/wizard-simple.cxx) | 75 | Simple Fl_Wizard widget example. |  | easy candidate |
