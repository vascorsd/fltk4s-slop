# Licenses of ported examples

The programs in `src/main/scala/<origin>/` (of `examples/ports`) are ports of example programs from
other projects; each starts with its upstream file's URL, copyright line and license. `assets/` holds
files copied from those projects. A ported program's check is `examples/upstream/src/main/scala/<origin>/<Name>Check.scala`,
which names the upstream file again in `def source`. The fp versions are in
`examples/fp/src/main/scala/<origin>/`. `examples/upstream/src/main/scala/regress/` holds regression
tests written for this repo, based on bug reports and notes about those projects, and `upstreambugs/`
holds tests showing that upstream bugs listed in `docs/FINDINGS.md` are still present. Both are
CC0-1.0, like the rest of what was written here.

| Directory | Origin | License |
|---|---|---|
| `rs/` | [fltk-rs](https://github.com/fltk-rs/fltk-rs) `fltk/examples/`, `fltk-sys/examples/` (tag 1.5.24) | MIT, © 2021 The fltk-rs Authors: `fltk-rs-MIT.txt` |
| `cfltk/` | [cfltk](https://github.com/MoAlyousef/cfltk) `examples/` (as shipped in fltk-sys 1.5.24) | MIT, © 2019 Mohammed Alyousef: `cfltk-MIT.txt` |
| `go/`, `sevenguis/` | [go-fltk](https://github.com/pwiecz/go-fltk) `examples/` (incl. `examples/7GUIs`) | MIT, © 2021 Piotr Wieczorek: `go-fltk-MIT.txt` |
| `fltkhs/` | [fltkhs](https://github.com/deech/fltkhs) and [fltkhs-demos](https://github.com/deech/fltkhs-demos) | MIT, © 2013/2015 Aditya Siram: `fltkhs-MIT.txt`, `fltkhs-demos-MIT.txt` |
| `zfltk/` | [zfltk](https://github.com/MoAlyousef/zfltk) `examples/` | MIT, © 2021 Mohammed Alyousef: `zfltk-MIT.txt` |
| `moonfltk/` | [MoonFLTK](https://github.com/stetre/moonfltk) `examples/` | MIT, © 2016 Stefano Trettel: `moonfltk-MIT.txt` |
| `fltktest/`, `fltkexamples/` | [FLTK](https://github.com/fltk/fltk) 1.4.5 `test/` and `examples/` (`a4b9c297`, as bundled with cfltk) | LGPL-2.0 with the FLTK exceptions, © Bill Spitzak and others (each file header gives its years and any other authors): `FLTK-COPYING.txt` |
| `c3cfltk/` | [cfltk-c3-binding](https://github.com/LukyGuyLucky/cfltk-c3-binding-) `examples/` | MIT, © 2025 LukyGuyLucky: `c3-cfltk-MIT.txt` |

Several of these upstream examples are themselves ports of FLTK's own `test/` and `examples/` programs.
Examples are `fltkhs/TreeOfTables` (FLTK `examples/tree-of-tables.cxx`) and the moonfltk ones. FLTK is
LGPL 2 with static-linking exceptions: `FLTK-COPYING.txt`.

Assets:
- `RustLogo.svg`, `calc.jpg` and `calc2.jpg` come from fltk-rs `screenshots/`.
- `flutter_like.jpg` and `img.png` come from cfltk `examples/`.
- These come from the FLTK 1.4 sources bundled with cfltk, under `FLTK-COPYING.txt`:
  - `fluid.animated.gif` (`fluid/icons`)
  - `sudoku.ico` (`test`)
  - `ew.xbm` (`src`)
  - `tile.xpm`, `porsche.xpm`, `blast.xpm`, `sorceress.xbm` and `sudoku.xbm` (`test/pixmaps`)
  - the blocks `red.xpm`, `green.xpm`, `blue.xpm`, `yellow.xpm`, `cyan.xpm`, `magenta.xpm`, `gray.xpm`
    and their `*_bomb.xpm` (`test/pixmaps`, for `fltktest/Blocks`)
  - `compressed.xpm` (`fluid/pixmaps`)
  - `fltk_animated.gif` (`test/images`)
  - `black_checker.png`, `white_checker.png`, `black_checker_king.png` and `white_checker_king.png`
    (`test/pixmaps`, for `fltktest/Checkers`; the original builds them in through `checkers_pieces.fl`)
  - `browser.cxx` (`test`: `fltktest/BrowserTest` shows FLTK's own source, as the original does)
  - `rgb.txt` (`test`: X.Org's color database, as FLTK ships it for `fltktest/Colbrowser`)
  - `help_dialog/help_dialog.html` (`test/help_dialog.html`) and `help_dialog/images/*` (`test/images`)

Whatever copyright applies to AI-ported code is unclear; see the warning at the top of the main README.
