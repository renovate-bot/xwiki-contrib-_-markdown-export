# Instructions for Developers and AI Agents

Markdown Export is an XWiki contrib extension that exports one or more wiki pages to a single Markdown file, from
the export dialog. For an overview see the [README](README.md).

## Application Basics

- `markdown-export-api`: the Java components - the script service `$services.markdownExport` in
  `org.xwiki.contrib.markdownexport.script`, everything else in `internal`. The export runs as a job
  (`internal.job.MarkdownExportJob`), which writes the file as a temporary resource. `MarkdownExporter` renders the
  pages as in view mode and `PageContentConverter` prepares the rendered XDOM for the `markdown/1.2` renderer of the
  CommonMark Markdown Syntax 1.2 extension (`org.xwiki.contrib.markdown:syntax-markdown-commonmark12`).
- `markdown-export-ui`: the XAR with the technical pages in `MarkdownExport.Code` - the export format
  `ExportFormatUIX` (UI extension of `org.xwiki.platform.template.exportFormats`) with its dialog
  (`ExportFormatUIX.jsx.js`), which works like the one of the PDF export and uses XWiki's job runner; the service page
  `ExportService` (`ExportService.content.xwiki`), which starts, reports and cancels exports and serves the Markdown
  file; and the translations.

## Setup and Development

AI agents need the `xwiki` Claude Code plugin (`/plugin marketplace add xwiki/xwiki-dev-llm`, then
`/plugin install xwiki@xwiki-dev-llm`): these instructions rely on its skills, knowledge base and hooks. If its skills
(e.g. `xwiki-build`) are not available, tell the user before starting any work instead of working without them.

Build from the repository root with `xmvn`, as the `xwiki-build` skill describes.

- Full build with all checks: `xmvn clean install -B -ntp -Pquality,integration-tests,docker -DskipITs`; Checkstyle,
  Revapi and the Enforcer run in every build, `-Pquality` adds the JaCoCo coverage check (`xwiki-build` skill), the
  other profiles add the modules of the functional test, which `-DskipITs` builds without running it.
- Deploy to a development XWiki: install `org.xwiki.contrib.markdownexport:markdown-export-ui` through the Extension
  Manager from the local Maven repository, which the development XWikis use as extension repository. A new build of
  an already installed version is only picked up after uninstalling it, stopping XWiki and deleting its folders
  under `data/extension/repository`: the Extension Manager reads that repository only at startup. For page-only
  changes, `deploy-xar.sh` in `markdown-export-ui` is faster.

## Testing

- Unit tests: JUnit 5 with XWiki's component test framework, in the API module:
  `xmvn clean install -B -ntp -Pquality -pl markdown-export-api`. The tests use the real `xwiki/2.1` parser,
  `html/5.0` parser and `markdown/1.2` renderer.
- Page test of the service page in the UI module (`MarkdownExportServicePageTest`, XWiki's `PageTest`): it renders
  `ExportService.content.xwiki` itself, since the XML of the page is empty until the build inserts the code.
  Components the page needs beyond `PageTest`'s set go into its `@ComponentList`.
- Functional test: `MarkdownExportIT` in `markdown-export-test/markdown-export-test-docker` exports pages through the
  export dialog of an XWiki in Docker (`@UITest`), with the page objects of `markdown-export-test-pageobjects`. After
  the full build, run it as the *Docker ITs* section of the `xwiki-build` skill describes, with
  `-Pdocker,integration-tests`.
- On a development XWiki, on top of the tests: export pages through the export dialog in the browser, and check the
  progress, the cancel button and the downloaded file. Exports of a few pages finish almost at once; select several
  spaces to see the progress and to cancel.

## Code Quality and Verification

- Run the full build (see *Setup and Development*) before committing, and the functional test after changes to the
  export dialog or the service page.
- Missing license headers: `mvn license:format -B -ntp`. Wiki pages: `mvn xar:format` and `mvn xar:verify` in
  `markdown-export-ui` (`xwiki-xar-pages` skill).

## Documentation

The user documentation is the [README](README.md) until the extension page on extensions.xwiki.org exists.

## Project-Specific Guidelines

- This is an XWiki contrib project: the official XWiki development practices take precedence over this file as well
  (see the introduction of `CLAUDE.xwiki_rules.md`).
- Code in wiki pages: the common rule on separate source files (`CLAUDE.xwiki_rules.md`) applies as follows. Code
  longer than a few lines - page content, the code of JavaScript and style sheet skin extensions (JSX, SSX) and of
  wiki macros - is a file next to the page's XML, inserted by an `INSERT_TEXT` transformation
  (https://dev.xwiki.org/xwiki/bin/view/Community/XARPlugin) in `markdown-export-ui/pom.xml`; the element in the XML
  stays empty. Short values such as UI extension parameters and titles stay in the XML, and so do translation pages,
  which translation tools work on.
  - An XPath that matches nothing only logs `Can't find any node matching the xpath` and the page ships empty: after
    changing a transformation, check the build log for that warning.
  - Name the file after the page and the part it holds, with the extension of its syntax: `<Page>.content.xwiki`,
    `<Page>.macro.xwiki`, `<Page>.ssx.css` or `.less`, `<Page>.jsx.js`.
  - License header: as the
    [Development Practices](https://dev.xwiki.org/xwiki/bin/view/Community/DevelopmentPractices#HCopyrightheaderinsourcefiles)
    describe (the build checks only `.js`). In wiki syntax files a leading header would be rendered: put the Velocity
    variant right after the opening `{{velocity ...}}` line, or into a `{{comment}}` macro if the page has no
    Velocity.
- Commits use the issue key `XWIKI-25872` until the project has its own JIRA project.

## Important Implementation Details

- The code has to run on XWiki 17.10.0 and later (`platform.version` of the parent `parent-platform` 17.10.0-3): use
  only APIs available in 17.10.0.
- It uses internal XWiki classes, which have no compatibility guarantee: `DocumentSelectionResolver` and
  `XWikiContextContextStore` (oldcore), `NavigationTreeDocumentReferenceComparator`
  (`xwiki-platform-export-pdf-default`), `DocumentDisplayer` (`xwiki-platform-display-api`) and
  `SafeCancelableJobStatus` (`xwiki-commons-job-default`), and the `standard` URL resolvers of
  `xwiki-platform-url-scheme-standard`, by their component hint.
  Check them when raising the minimal XWiki version. Contrib extensions must not use core internal packages
  (`kb/conventions/backward-compatibility.md` of the `xwiki` plugin), so these are a known deviation: add no new ones,
  ask the core project for public APIs, and replace them once available.
- Only the user who started an export may get its status and file, since the pages are rendered as this user, and
  only through scripts of the same author: every request of an export (start, status, cancel, download) must go
  through the service page; scripts of another content author, e.g. in a translation of the service page saved by
  another user, get no status. Use
  `$services.markdownExport.getJobStatus`, never `$services.job.getJobStatus`, and serve the file through
  `writeMarkdownFile`, never through the URL of its temporary resource (see their Javadoc).
- Everything outside the `internal` packages is public API, under XWiki's
  [Backward Compatibility](https://dev.xwiki.org/xwiki/bin/view/Community/DevelopmentPractices#HBackwardCompatibility)
  rules; Revapi checks it.

---

## Common Development Rules

The following common development rules and best practices apply here and must be followed:

@coding-guidelines/CLAUDE.main_agent_rules.md
@coding-guidelines/CLAUDE.java_rules.md
@coding-guidelines/CLAUDE.javascript_rules.md
@coding-guidelines/CLAUDE.velocity_rules.md
@coding-guidelines/CLAUDE.xwiki_rules.md
