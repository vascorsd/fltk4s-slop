package harness

/** A project examples were ported from, pinned to the exact commit that was
  * read. License texts are in `examples/upstream/licenses/`.
  */
enum Project(
    val title: String,
    val repo: String,
    val commit: String,
    val license: String,
    val licenseFile: String,
    val copyright: String
):
  /** Written in this repository (regression tests, recipes): no upstream file. */
  def local: Boolean = repo.isEmpty
  def tree: String = s"$repo/tree/$commit"
  def url(path: String): String = s"$repo/blob/$commit/$path"

  case FltkRs extends Project("fltk-rs", "https://github.com/fltk-rs/fltk-rs",
    "fbc13b491ac5a4d2030cefde61d6659f714cedc4", "MIT", "fltk-rs-MIT.txt",
    "Copyright (c) 2021 The fltk-rs Authors")
  case Cfltk extends Project("cfltk", "https://github.com/MoAlyousef/cfltk",
    "f14494e87eb772bdb9eb6cc1881e949218f41f6e", "MIT", "cfltk-MIT.txt",
    "Copyright (c) 2019 Mohammed Alyousef")
  case Fltk extends Project("FLTK", "https://github.com/fltk/fltk",
    "a4b9c2975a2d67435300e3f96a02c751dc458a04", "LGPL-2.0 with FLTK exceptions", "FLTK-COPYING.txt",
    "Copyright 1998-2025 by Bill Spitzak and others")
  case GoFltk extends Project("go-fltk", "https://github.com/pwiecz/go-fltk",
    "3e944122e7b1f66db5e3a968e679285930c7e10e", "MIT", "go-fltk-MIT.txt",
    "Copyright (c) 2021 Piotr Wieczorek")
  case Fltkhs extends Project("fltkhs", "https://github.com/deech/fltkhs",
    "71af56f7194946a495e0d9d6457470f97988f754", "MIT", "fltkhs-MIT.txt",
    "Copyright (c) 2013 Aditya Siram")
  case FltkhsDemos extends Project("fltkhs-demos", "https://github.com/deech/fltkhs-demos",
    "64ed6dfd281d309535ea94d6396c0260395b37d0", "MIT", "fltkhs-demos-MIT.txt",
    "Copyright (c) 2015 Aditya Siram")
  case Zfltk extends Project("zfltk", "https://github.com/MoAlyousef/zfltk",
    "e73965b6ea4bfc41b8f216d3653358569eef4a52", "MIT", "zfltk-MIT.txt",
    "Copyright (c) 2021 Mohammed Alyousef")
  case MoonFltk extends Project("MoonFLTK", "https://github.com/stetre/moonfltk",
    "8c63723dbbc85e41be97e3a4685ab66e4ea72e7b", "MIT", "moonfltk-MIT.txt",
    "Copyright (c) 2016 Stefano Trettel")
  case C3Cfltk extends Project("cfltk-c3-binding", "https://github.com/LukyGuyLucky/cfltk-c3-binding-",
    "d892e85403dce52c04fb0f4213aa07310197817b", "MIT", "c3-cfltk-MIT.txt",
    "Copyright (c) 2025 LukyGuyLucky")
  /** Written for this repo (regression tests). */
  case ThisRepo extends Project("scala-native-fltk", "", "", "CC0-1.0", "", "no copyright claimed")
  /** Written for this repo's manual (docs/manual/recipes.md): small programs that answer one question. */
  case Recipe extends Project("recipe", "", "", "CC0-1.0", "", "no copyright claimed")
  /** A step of one of the manual's tutorials (docs/manual/tutorial-*.md). */
  case Tutorial extends Project("tutorial", "", "", "CC0-1.0", "", "no copyright claimed")

/** A link to a bug report, a line of upstream code, a note... */
final case class Ref(title: String, url: String)

/** Where an example comes from.
  *
  * @param path        file in `project` at its pinned commit
  * @param derivedFrom what that file was itself ported from (e.g. FLTK's test/ programs)
  * @param refs        issues, source lines or notes the example is based on
  * @param summary     for regression tests: what is being checked
  */
final case class Source(
    project: Project,
    path: String,
    derivedFrom: List[Source] = Nil,
    refs: List[Ref] = Nil,
    summary: String = ""
):
  def url: Option[String] = Option.when(!project.local)(project.url(path))
  override def toString: String = url.getOrElse(s"${if project == Project.ThisRepo then "regression test" else project.title}: $summary")

object Source:
  def fltkRs(path: String, derived: Source*): Source      = Source(Project.FltkRs, path, derived.toList)
  def cfltk(path: String, derived: Source*): Source       = Source(Project.Cfltk, path, derived.toList)
  def fltk(path: String): Source                          = Source(Project.Fltk, path)
  def goFltk(path: String, derived: Source*): Source      = Source(Project.GoFltk, path, derived.toList)
  def fltkhs(path: String, derived: Source*): Source      = Source(Project.Fltkhs, path, derived.toList)
  def fltkhsDemos(path: String, derived: Source*): Source = Source(Project.FltkhsDemos, path, derived.toList)
  def zfltk(path: String, derived: Source*): Source       = Source(Project.Zfltk, path, derived.toList)
  def moonFltk(path: String, derived: Source*): Source    = Source(Project.MoonFltk, path, derived.toList)
  def c3Cfltk(path: String, derived: Source*): Source     = Source(Project.C3Cfltk, path, derived.toList)

  /** A regression test written here. `refs`: the reports/code it's based on. */
  def regression(summary: String, refs: Ref*): Source =
    Source(Project.ThisRepo, "", Nil, refs.toList, summary)

  /** A check of a recipe program in examples/learn. `program`: its file or
    * directory under examples/learn/src/main/scala; `summary`: the question it
    * answers; `refs`: where the idea came from.
    */
  def recipe(program: String, summary: String, refs: Ref*): Source =
    Source(Project.Recipe, program, Nil, refs.toList, summary)

  /** A check of a tutorial step program in examples/learn (see [[recipe]]). */
  def tutorial(program: String, summary: String, refs: Ref*): Source =
    Source(Project.Tutorial, program, Nil, refs.toList, summary)
