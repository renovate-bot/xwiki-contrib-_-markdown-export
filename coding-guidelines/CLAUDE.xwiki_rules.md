## XWiki

The official XWiki development practices, which contrib projects are asked to follow as well
([contrib.xwiki.org](https://contrib.xwiki.org/xwiki/bin/view/Main/WebHome#HDevelopmentPractices)), take precedence
in this project over the rules below and the common rules: in particular
[Development Practices](https://dev.xwiki.org/xwiki/bin/view/Community/DevelopmentPractices),
[Application Development Best Practices](https://dev.xwiki.org/xwiki/bin/view/Community/ApplicationDevelopmentBestPractices),
the [Code Style](https://dev.xwiki.org/xwiki/bin/view/Community/CodeStyle/) with its pages per language,
[Testing](https://dev.xwiki.org/xwiki/bin/view/Community/Testing/) and the
[Security guide](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Security/). The skills and the
knowledge base of the `xwiki` Claude Code plugin summarize them. The rules below add practices for code quality.

### Structure and Modularization
- Put logic where it can be tested and reused:
  1. **Java component** (script service, macro, event listener, component role) for anything
     non-trivial: business logic, data access, permission checks, transformations.
  2. **Velocity** only for presentation: output, simple conditions and loops, calling script
     services.
- Avoid script languages that require programming rights, such as Groovy, as far as possible,
  as the Application Development Best Practices ask: write such logic as a Java component.
- **Velocity is not suited for complex logic.** It is untyped, has surprising null/empty
  handling and is hard to debug. If a Velocity block needs nested conditions, data
  transformation, string manipulation or more than a screenful of code, move the logic into
  Java and let Velocity render the result.
- Keep pages small and single purpose. Split sheets, UI extensions, services (JSON/AJAX
  endpoints), jobs, classes and translations into separate pages. Share code across pages via a
  script service or a wiki component instead of copying it.
- Where the build supports it, keep larger script code in its own source file and let the build
  insert it into the page XML. Never edit code embedded in the XML when such a source file exists.
- Keep code that isn't API in `internal` packages: everything else is public API (Java Code
  Style). Register every component in `META-INF/components.txt`.
- Use a wiki class (XClass) with a sheet for structured data, and keep class definitions, sheets,
  templates and code in separate pages.

### Security and Data Access
- **Never write on a page view.** A page or macro renders on every view, including views
  triggered by a crawler or a link. Anything that modifies documents happens only on a `POST`
  with a valid CSRF token (`$services.csrf.isTokenValid(...)`), and only after an explicit
  confirmation step where the change is destructive or affects many pages.
- **Escape everything that reaches the output**, with the escaping for the exact place it ends up
  in, as the Security guide describes. Values from a request, from page content or from
  translations are never trusted.
  - HTML text and attributes: `$escapetool.xml`, not `$escapetool.html`, which leaves the single
    quote. An attribute with a special meaning, such as `href`, also needs
    `$services.html.isAttributeSafe($element, $attribute, $value)`: an escaped `javascript:` URL
    still runs.
  - JavaScript strings: `$escapetool.javascript`, or `$escapetool.json` for a JSON value. Never
    insert a Velocity value into a JavaScript template literal, which no escaping tool supports.
  - Wiki syntax: `$services.rendering.escape($value, 'xwiki/2.1')`, twice in a link label, which
    is parsed twice.
  - Never `#evaluate` a value a user can control: no escaping makes it safe.
- **Bind query parameters** instead of escaping them with `$escapetool.sql`, as the Security
  guide describes. `_` and `%` are legal in page names but wildcards in a `LIKE` pattern, so
  re-check a prefix match on the result.
- Save through the document API, which keeps rights checks in place. Check rights yourself as
  well, so pages the user may not change are reported rather than failing silently; script
  services check the rights of the context author as well as those of the user (Security guide).
- Do not query or modify the database directly.

### Frontend (HTML, JavaScript, CSS, LESS)
- **Centralize styling** in a style sheet skin extension (`XWiki.SSX`), following the
  [HTML & CSS Code Style](https://dev.xwiki.org/xwiki/bin/view/Community/CodeStyle/XhtmlCssCodeStyle/): no inline
  styles, and colors and font weights from the variables of the color theme. Extract other shared
  values, such as spacing, into LESS variables. Prefer existing XWiki/Bootstrap classes over custom
  rules, and define a style once instead of repeating it.
- Scope selectors to the application (a wrapper class) so the styles do not leak into the rest
  of the wiki.
- JavaScript is organized as `CLAUDE.javascript_rules.md` describes, in skin extensions
  (`XWiki.JSX`) or WebJars, never in inline `<script>` blocks in pages. Load extensions only where
  needed ("on demand", `$xwiki.jsx.use` / `$xwiki.ssx.use`) and avoid globals.
- Fetch data from a JSON or REST service and render it; do not scrape the rendered HTML.
- Use XWiki's UI building blocks where they exist (LiveData, the icon theme via
  `$services.icon`, UI extension points, modal and notification APIs) instead of reimplementing
  them.
- Markup meets WCAG 2.2 level AA, to which XWiki has committed
  ([Accessibility](https://dev.xwiki.org/xwiki/bin/view/Community/Accessibility/)). Its
  [Development Rules](https://dev.xwiki.org/xwiki/bin/view/Community/Accessibility/DevelopmentRules/)
  add rules the automated tests can't check. Easy to miss:
  - Every icon has a text alternative, which may be visually hidden (Development Rules). An
    image gets an `alt` text, `alt=""` if it is decorative; without one, `[[image:...]]` takes
    the file name (WCAG 1.1.1).
  - Targets for pointer input are at least 24 by 24 CSS pixels (`@target-size-minimum`,
    `var(--target-size-minimum)`), better 44 by 44 (`@target-size-recommended`,
    `var(--target-size-recommended)`), with the exceptions the Development Rules list.
  - Every form field has an associated label (`<label for>`, in XWiki's `<dl>` forms inside the
    `<dt>`). A term without one, such as the wiki syntax `; term`, is not a label, and neither is
    a prompt in the `value` (WCAG 1.3.1, 4.1.2).
  - Information is never conveyed by color alone (WCAG 1.4.1).

### Wiki Pages in the XAR
- Edit the `.xml` pages under `src/main/resources` as the `xwiki-xar-pages` skill describes
  (`mvn xar:format`, `xar:verify`).
- Externalize all user-facing strings into translation pages, and render them as the
  `xwiki-translations` skill describes.
- Keep the minimal supported XWiki version in mind: do not use APIs, macros or Velocity tools
  introduced in later versions without checking the `@since` tag or the release notes.

### Testing
- Code comes with automated tests, as [Testing](https://dev.xwiki.org/xwiki/bin/view/Community/Testing/)
  describes - wiki pages, templates and JavaScript included: Java components get unit tests,
  wiki pages and `.vm` templates page tests (`PageTest`) where they are the cheapest test,
  JavaScript modules unit tests, and each feature at least one functional test (Docker
  `@UITest`). Load the `xwiki-test-guidelines`
  skill before writing a test.
- Move complex logic into a Java component, where it is tested cheaply. A check on a development
  instance (REST API and browser) comes on top of the tests, never instead.

### Documentation Resources
Consult the official documentation before inventing a solution. Some pages are outdated, so
verify against the XWiki version in use.

- [Scripting API Guide](https://www.xwiki.org/xwiki/bin/view/Documentation/DevGuide/Scripting/APIGuide/),
  [Velocity User Guide](https://velocity.apache.org/engine/2.4/user-guide.html),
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
