// Helpers for the fp versions of the fltk-rs ports, written for this repo. No copyright
// is claimed; CC0-1.0 (LICENSE). See NOTICE.md.

package rs

private[rs] object PortKit:
  // Shared with the other fp ports (harness.Kit, harness.Assets).
  export harness.Kit.{built, render, at}

  /** Absolute path of `examples/upstream/assets/<name>`. */
  def asset(name: String): String = harness.Assets(name)
