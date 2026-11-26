# Instructions for Developers and AI Agents

Markdown Export is an XWiki contrib extension that exports one or more wiki pages to a single Markdown file, from
the export dialog. For an overview see the [README](README.md).

## Application Basics

- `markdown-export-api`: the Java components - the script service `$services.markdownExport` in
  `org.xwiki.contrib.markdownexport.script`, everything else in `internal`. The export runs as a job
  (`internal.job.MarkdownExportJob`), which writes the file as a temporary resource. `MarkdownExporter` renders the
  pages as in view mode and `PageContentConverter` prepares the rendered XDOM for the `markdown/1.2` renderer of the
  CommonMark Markdown Syntax 1.2 extension (`org.xwiki.contrib.markdown:syntax-markdown-commonmark12`).
- `markdown-export-ui`: the XAR with the space `MarkdownExport` - the export format (UI extension of
  `org.xwiki.platform.template.exportFormats`), the page that starts an export and shows its status with XWiki's
  job UI (`job_macros.vm`), and the translations.

## Setup and Development

Build from the repository root with `xmvn`, as the `xwiki-build` skill describes.

- Full build with all checks: `xmvn clean install -B -ntp -Pquality`
- Deploy to a development XWiki: install `org.xwiki.contrib.markdownexport:markdown-export-ui` through the Extension
  Manager from the local Maven repository, which the development XWikis use as extension repository. A new build of
  an already installed version is only picked up after uninstalling it and deleting its folders under
  `data/extension/repository`. For page-only changes, `deploy-xar.sh` in `markdown-export-ui` is faster.

## Testing

- Unit tests: JUnit 5 with XWiki's component test framework, in the API module:
  `xmvn clean install -B -ntp -Pquality -pl markdown-export-api`. `-Pquality` enforces the coverage threshold
  `xwiki.jacoco.instructionRatio` in its `pom.xml`. The tests use the real `xwiki/2.1` parser, `html/5.0` parser and
  `markdown/1.2` renderer.
- On a development XWiki: export pages through the export dialog in the browser, and check the progress, the cancel
  button and the downloaded file. Exports of a few pages finish almost at once; select several spaces to see the
  progress and to cancel.

## Code Quality and Verification

- `-Pquality` runs Checkstyle, Revapi, the Enforcer and the JaCoCo check. Run it before committing.
- Missing license headers: `mvn license:format -B -ntp`. Wiki pages: `mvn xar:format` and `mvn xar:verify` in
  `markdown-export-ui` (`xwiki-xar-pages` skill).

## Documentation

The user documentation is the [README](README.md) until the extension page on extensions.xwiki.org exists.

## Project-Specific Guidelines

- This is an XWiki contrib project. Where the common rules below conflict with the official XWiki development
  conventions (the `xwiki` plugin's skills and knowledge base, dev.xwiki.org, contrib.xwiki.org), the XWiki
  conventions take precedence.
- Commit messages follow the XWiki convention (`xwiki-pull-request` skill) with the issue key `XWIKI-25872` until the
  project has its own JIRA project; this replaces the commit message format of the common rules.

## Important Implementation Details

- The code has to run on XWiki 17.10.0 and later (`platform.version` of the parent `parent-platform` 17.10.0-3): use
  only APIs available in 17.10.0.
- It uses internal XWiki classes, which have no compatibility guarantee: `DocumentSelectionResolver` and
  `XWikiContextContextStore` (oldcore), `NavigationTreeDocumentReferenceComparator`
  (`xwiki-platform-export-pdf-default`), `DocumentDisplayer` (`xwiki-platform-display-api`) and
  `SafeCancelableJobStatus` (`xwiki-commons-job-default`).
  Check them when raising the minimal XWiki version.
- Only the user who started an export may get its status and file, since the pages are rendered as this user. Use
  `$services.markdownExport.getJobStatus`, never `$services.job.getJobStatus`, and serve the file through
  `writeMarkdownFile`, never through the URL of its temporary resource (see their Javadoc).
- Everything outside the `internal` packages is public API; Revapi checks it for compatibility with the last release.

---

## Common Development Rules

The following common development rules and best practices apply here and must be followed:

@coding-guidelines/CLAUDE.main_agent_rules.md
@coding-guidelines/CLAUDE.java_rules.md
@coding-guidelines/CLAUDE.javascript_rules.md
@coding-guidelines/CLAUDE.velocity_rules.md
@coding-guidelines/CLAUDE.xwiki_rules.md
