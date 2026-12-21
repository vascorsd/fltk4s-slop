package harness

import cats.effect.{IO, Resource}
import fs2.Stream

/** `fltk.effect.Mvu`, with its failures recorded in [[BackgroundErrors]],
  * which fails a smoke run even if nothing awaits `failed`.
  */
type Mvu[M] = fltk.effect.Mvu[M]

object Mvu:
  def apply[M, Msg](init: M, messages: Stream[IO, Msg])(update: (M, Msg) => M)(
      view: (Option[M], M) => IO[Unit]
  ): Resource[IO, Mvu[M]] =
    fltk.effect.Mvu(init, messages, BackgroundErrors.record)(update)(view)
