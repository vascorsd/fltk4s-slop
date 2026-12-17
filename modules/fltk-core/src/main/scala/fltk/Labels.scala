package fltk

/** Label text helpers. FLTK gives some characters in labels a meaning
  * (docs/FINDINGS.md §13): `@` at the start or end draws a symbol (`@->` is an
  * arrow) and `&` underlines the next character as a shortcut. Escape text
  * that comes from users or files before using it as a label.
  */
object Labels:
  /** `text` as a label that shows exactly these characters: `@` becomes `@@`
    * and `&` becomes `&&`. For menu paths, also escape `/` as `\\/` (see `Menu`).
    */
  def escape(text: String): String = text.replace("@", "@@").replace("&", "&&")
