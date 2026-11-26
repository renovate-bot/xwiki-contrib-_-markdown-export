## XWiki

If the `xwiki` Claude Code plugin is installed, its skills (`xwiki-knowledge`,
`xwiki-xar-pages`, `xwiki-translations`, `xwiki-test-guidelines`) provide the general XWiki
conventions. The rules below add practices for code quality.

### Structure and Modularization
- Put logic where it can be tested and reused. Preferred order:
  1. **Java component** (script service, macro, event listener, component role) for anything
     non-trivial: business logic, data access, permission checks, transformations. It is unit
     testable and compiled.
  2. **Groovy** in a wiki page (`{{groovy}}`) for glue logic that has to stay in a page and is
     too complex for Velocity. Requires programming rights, so keep it small and prefer a Java
     script service if the logic is reusable.
  3. **Velocity** only for presentation: output, simple conditions and loops, calling script
     services.
- **Velocity is not suited for complex logic.** It is untyped, has surprising null/empty
  handling, cannot be unit tested and is hard to debug. If a Velocity block needs nested
  conditions, data transformation, string manipulation or more than a screenful of code, move
  the logic into Groovy or Java and let Velocity render the result.
- Keep pages small and single purpose. Split sheets, UI extensions, services (JSON/AJAX
  endpoints), jobs, classes and translations into separate pages. Share code across pages via a
  script service or a wiki component instead of copying it.
- Where the build supports it, keep larger script code in its own source file and let the build
  insert it into the page XML. Never edit code embedded in the XML when such a source file exists.
- Keep the Java API and `internal` packages separated: only interfaces and `script` service
  classes are public API. Register every component in `META-INF/components.txt`.
- Use a wiki class (XClass) with a sheet for structured data, and keep class definitions, sheets,
  templates and code in separate pages.

### Security and Data Access
- **Never write on a page view.** A page or macro renders on every view, including views
  triggered by a crawler or a link. Anything that modifies documents happens only on a `POST`
  with a valid CSRF token (`$services.csrf.isTokenValid(...)`), and only after an explicit
  confirmation step where the change is destructive or affects many pages.
- **Escape everything that reaches the output**: `$escapetool.xml(...)` for HTML attributes and
  text, `$escapetool.javascript(...)` inside scripts. Values from a request or from page content
  are never trusted.
- **Bind query parameters** of HQL/XWQL and Solr queries, never concatenate input into a query.
  `_` and `%` are legal in page names but wildcards in a `LIKE` pattern, so re-check a prefix
  match on the result.
- Save through the document API, which keeps rights checks in place. Check rights
  (`$xwiki.hasAccessLevel('edit', ...)`, or the authorization manager in Java) yourself as well,
  so pages the user may not change are reported rather than failing silently.
- Do not query or modify the database directly.

### Frontend (JavaScript, CSS, LESS)
- **Centralize styling.** Define a style once in a skin extension (`XWiki.SSX`, LESS) and reuse
  it. Do not repeat the same or similar rules in several pages or inline `style` attributes.
  Extract shared values (colors, spacing) into LESS variables, and prefer existing
  XWiki/Bootstrap classes and LESS variables of the active skin over custom rules.
- Scope selectors to the application (a wrapper class) so the styles do not leak into the rest
  of the wiki.
- Put JavaScript into JavaScript skin extensions (`XWiki.JSX`) or ES modules loaded via
  RequireJS, not into inline `<script>` blocks in pages. Load extensions only where needed
  ("on demand", `$xwiki.jsx.use` / `$xwiki.ssx.use`) and avoid globals.
- Fetch data from a JSON or REST service and render it; do not scrape the rendered HTML.
- Use XWiki's UI building blocks where they exist (LiveData or Livetable, the icon theme via
  `$services.icon`, UI extension points, modal and notification APIs) instead of reimplementing
  them.
- Write accessible markup: labels for form fields, semantic elements, no information conveyed by
  color only.

### Wiki Pages in the XAR
- Edit the `.xml` pages under `src/main/resources` in the format the build expects (page version
  `1.1`; `mvn xar:format`, `xar:verify`), following the `xwiki-xar-pages` skill where available.
- Externalize all user-facing strings into translation pages.
- Keep the minimal supported XWiki version in mind: do not use APIs, macros or Velocity tools
  introduced in later versions without checking the `@since` tag or the release notes.

### Testing
- **Java components**: test driven, following the testing rules.
- **Wiki pages, Velocity, Groovy in pages, JavaScript and LESS/CSS** cannot be unit tested in a
  meaningful way (see *Code That Cannot Be Unit Tested* in
  `coding-guidelines/CLAUDE.coding_rules.md`). Move complex logic into a Java component to make
  it testable. Check the structure of the sources in the build where possible, verify the rest
  on a development instance (REST API and browser), and cover important user flows with a
  Docker based UI test (`@UITest`).

### Documentation Resources
Consult the official documentation before inventing a solution. Some pages are outdated, so
verify against the XWiki version in use.

- [Scripting API Guide](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Scripting/APIGuide/),
  [Velocity User Guide](https://velocity.apache.org/engine/1.7/user-guide.html),
  [XWiki Velocity Training](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Scripting/XWikiVelocityTraining/)
- [FAQ Tutorial](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Tutorials/FAQTutorial/):
  structured data storage (XClass, sheet, template)
- [Wiki Macro Tutorial](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Tutorials/WritingMacros/WikiMacroTutorial/),
  [Skin Extension Tutorial](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Tutorials/SkinExtensionsTutorial/),
  [Front-end Resources](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/FrontendResources/)
- [UIX Tutorial](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Tutorials/UIXTutorial/),
  [Available Extension Points](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/ExtensionPoint/)
- [Writing Components](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Tutorials/WritingComponents/),
  [Event Listener Tutorial](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Tutorials/WritingEventListenerTutorial/),
  [Query Module](https://extensions.xwiki.org/xwiki/bin/view/Extension/Query%20Module)
- [Snippets](https://snippets.xwiki.org/): examples for concrete tasks (not all current)
- Helpful extensions for a development wiki:
  [Query Tester](https://extensions.xwiki.org/xwiki/bin/view/Extension/Query%20Tester/),
  [Scripting Reference](https://extensions.xwiki.org/xwiki/bin/view/Extension/Scripting%20Documentation%20Application)

### Good to Know
- Page rights are inherited: a user with edit rights on a parent page has them on sub pages
  unless the sub page defines its own rights.
- To find the temporary directory, run in a `{{groovy}}` macro (e.g. in the Sandbox):
  `println services.component.getInstance(org.xwiki.environment.Environment).temporaryDirectory`
