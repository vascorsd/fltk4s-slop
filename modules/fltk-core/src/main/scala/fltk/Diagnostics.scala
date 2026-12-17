package fltk

/** Sizes of the binding's global registries, for leak tests (`examples/soak`,
  * `regress/widget_lifecycle`). Each one should return to its baseline once
  * the widgets, timers, buffers and callbacks that filled it are gone.
  * GUI thread only.
  */
object Diagnostics:
  def counts: Map[String, Int] =
    App.checkThread()
    Map(
      "widgets.own"           -> Registry.own.size,
      "widgets.foreign"       -> Registry.foreign.size,
      "widgets.ids"           -> App.ids.size,
      "timeouts"              -> Timeout.live.size,
      "idle"                  -> IdleHandle.live.size,
      "menu.callbacks"        -> MenuCallbacks.live.size,
      "menu.owners"           -> MenuCallbacks.byOwner.size,
      "textbuffers"           -> TextBuffer.live.size,
      "textbuffer.modify"     -> TextBuffer.modify.size,
      "textbuffer.predelete"  -> TextBuffer.predelete.size,
      "editor.keybindings"    -> KeyBindings.byKey.size,
      "filechooser.callbacks" -> FileChooser.callbacks.size,
    )

  /** The entries of `now` that grew compared to `baseline`. */
  def grown(baseline: Map[String, Int], now: Map[String, Int] = counts): Map[String, (Int, Int)] =
    now.collect { case (k, v) if v > baseline.getOrElse(k, 0) => k -> (baseline.getOrElse(k, 0), v) }
