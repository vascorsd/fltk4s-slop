package fltk

/** Small helpers from Rust's `fltk::utils` (pure functions, any thread). */
object Utils:
  /** (r, g, b) to 0xRRGGBB. */
  def rgb2hex(r: Int, g: Int, b: Int): Int = ((r & 0xff) << 16) | ((g & 0xff) << 8) | (b & 0xff)
  /** (r, g, b, a) to 0xRRGGBBAA. */
  def rgba2hex(r: Int, g: Int, b: Int, a: Int): Int = ((r & 0xff) << 24) | ((g & 0xff) << 16) | ((b & 0xff) << 8) | (a & 0xff)
  /** 0xRRGGBB to (r, g, b). */
  def hex2rgb(v: Int): (Int, Int, Int) = ((v >> 16) & 0xff, (v >> 8) & 0xff, v & 0xff)
  /** 0xRRGGBBAA to (r, g, b, a). */
  def hex2rgba(v: Int): (Int, Int, Int, Int) = ((v >>> 24) & 0xff, (v >> 16) & 0xff, (v >> 8) & 0xff, v & 0xff)
