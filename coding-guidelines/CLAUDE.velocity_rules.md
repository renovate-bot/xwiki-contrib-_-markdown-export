## Velocity (XWiki)

Velocity code follows the [Velocity Code Style](https://dev.xwiki.org/xwiki/bin/view/Community/VelocityCodeStyle/),
and `coding-guidelines/CLAUDE.xwiki_rules.md`, in particular its rules on where logic belongs,
security and data access. The rules below add what the code style doesn't cover.

### Language Pitfalls
- **No method calls on literals.** `"$!foo".trim()` and `'abc'.length()` are parse errors, and a
  parse error breaks the whole page, not just the statement. Assign the value to a variable first
  and call the method on that variable.
- **`$!` only suppresses the output of a null reference**, it does not make a null usable. Build
  a defined value before working with it, the usual idiom being
  `#set ($value = "$!request.get('name')")`, which yields an empty string instead of null.
- **Prefer `#set` over long expressions.** Velocity has no operator precedence worth relying on
  and no way to break an expression across lines; intermediate variables are the readable and
  the portable option.
- **`#break`** (Velocity 1.7 and later) is the way out of a `#foreach`; there is no `continue`.
- **`#if` and `#foreach` have no scope of their own.** A `#set` in their body writes into the
  template-wide context. Initialize a variable before the block that fills it, and do not rely on
  a variable being undefined the second time a loop body runs. In a `#macro`, use the `$macro`
  scope for variables, as the Velocity Code Style describes.
- **Unchecked checkboxes are not submitted.** An absent form parameter therefore means *false*,
  not *unset*. Distinguish "form submitted" from "parameter present" explicitly, for instance
  through a hidden field that is always sent.
- Read request parameters through `$request.get('name')`.

### Emitting Wiki Syntax
XWiki parses the rendered result as wiki syntax, line by line, and renders Velocity with
backward compatible space gobbling. Both effects are invisible until the code runs in a wiki
(see also `kb/conventions/server-side-rendering.md` in the `xwiki` plugin):
- **A line that ends with a directive loses its newline.** `|$cell#{end}` at the end of a line
  swallows the line break, so the next table row is appended to the current one. **End every
  emitted line with text or a reference**, and compute what a directive would have decided into
  a variable beforehand. The same applies to a trailing `##` comment.
- **Leading whitespace is not your indentation.** The velocity macro strips the indentation of
  generated lines by default (`filter="indent"`). Do not rely on emitted leading whitespace, and
  never indent a line of wiki syntax that has to start in the first column.
- **Separate block elements with an empty line.** A table, a group and a block macro each need
  to start on a line of their own.
- Comment with `##`, which is removed before rendering, unlike wiki syntax comments; a longer
  comment is several `##` lines (Velocity Code Style).

### Wiki Macros
- Put the settings a maintainer may want to adapt - protection lists, class names, limits - in
  one block at the top of the code, not spread through it.
- Asynchronous rendering and caching must stay off for macros that render forms or react to the
  request: both serve a stale result, including a stale CSRF token.
- Every parameter used as `$xcontext.macro.params.<name>` needs a
  `XWiki.WikiMacroParameterClass` object on the macro page, otherwise it is silently empty.
- Several instances of the same macro on one page share the request. Give each instance an id
  and ignore submissions that carry a different one.
