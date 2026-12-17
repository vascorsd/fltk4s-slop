package fltk.effect

import cats.effect.{IO, Resource}
import fs2.Stream

import fltk.{MenuFlag, Shortcut}

/** A menu item to add with [[subscribeItems]]: picking it emits `value`. */
final case class MenuEntry[+A](
    path: String,
    value: A,
    shortcut: Shortcut = Shortcut.None,
    flag: MenuFlag = MenuFlag.Normal
)

extension [M <: fltk.MenuExt](menu: Widget[M])
  /** Adds `items` to the menu (menu bar, menu button, choice...); every pick
    * of one, by the user, its shortcut or `item.doCallback(menu)`, emits its
    * value. Already subscribed once acquired, so no pick is lost.
    *
    * Each item has its own callback (core's `menu.add(...)(cb)`), so the
    * menu widget's own callback stays free. The items stay in the menu,
    * which owns them; after release, picking them does nothing. The stream
    * ends when the menu is deleted.
    */
  def subscribeItems[A](items: Seq[MenuEntry[A]]): Resource[IO, Stream[IO, A]] =
    Resource
      .eval(menu.exec { m =>
        val hub = Hub[A](menu.gui)
        m.onDelete(() => hub.close())
        hub
      })
      .flatMap { hub =>
        hub.subscribe(identity) {
          items.foreach(i => menu.core.add(i.path, i.shortcut, i.flag)(_ => hub.publish(i.value)))
        }
      }
