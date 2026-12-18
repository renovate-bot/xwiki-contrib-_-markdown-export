# Markdown Export

Export one or more wiki pages to a single Markdown file

* Committers: see [xwiki-committers](https://github.com/xwiki/xwiki-committers/blob/master/xwiki-contrib.yaml)
* Documentation & Download: N/A (not yet published on extensions.xwiki.org)
* [Issue Tracker](https://jira.xwiki.org/browse/MDEXPORT)
* Communication: [Forum](https://forum.xwiki.org), [Chat](https://dev.xwiki.org/xwiki/bin/view/Community/Chat)
* [Development Practices](https://dev.xwiki.org)
* Minimal XWiki version supported: XWiki 17.10.0
* License: LGPL 2.1
* Translations: N/A
* Sonar Dashboard: N/A
* Continuous Integration Status: N/A

## Usage

Open the *Export* dialog of a page and choose *Markdown*. On a page that can have child pages (not a terminal page),
select the pages to export in the page tree, as for the PDF export. The export runs in the background, in a dialog that
shows its progress and lets you cancel it; once it's finished, the browser downloads the Markdown file. Exports run one
at a time, so an export waits while those other users started before are running. Only the user who started an export
gets the file. The file is temporary: it's gone after a restart of XWiki. The dialog lists the warnings and errors
logged during the export, including those of the pages: up to 50 of them, errors taking precedence over warnings. All of
them go to the server log.

The selected pages are exported, in the order of the page tree, to a single Markdown file:

* Each page starts with its title as a level 1 heading; the headings of the page content start at level 2.
* Links to exported pages and their headings, by reference or by URL, point to the headings in the file, using the
  anchors GitHub generates. Other links and images to wiki pages, attachments and icons without a symbol (see below),
  and relative URLs point to the wiki.
* The icons that XWiki shows in place of symbols such as `(/)`, `(!)` or `(x)` are written as these symbols, as
  configured for the icon transformation (`rendering.transformation.icon.mappings`).
* Code macros and verbatim text become Markdown code, message boxes (info, warning, error, success) become block
  quotes, and HTML produced by macros is converted to Markdown.

The pages are rendered as in view mode, so the file contains the output of the macros, not the macro calls.

## Known Limitations

* With the CommonMark Markdown Syntax 1.2 extension 8.9.x, tables with header cells in the first column and list items
  containing several blocks are written incorrectly (MARKDOWN-97, MARKDOWN-111, fixed for 8.10.0).
* With the CommonMark Markdown Syntax 1.2 extension 8.9.x, `*` in text is not escaped (MARKDOWN-94, fixed but not
  released yet): text such as `a*b*c`, or two `(*)` symbols in a paragraph, becomes emphasis.
* Other Markdown viewers than GitHub's, e.g. GitLab, generate different anchors for some headings.
* Embedded content such as iframes is lost.
* Links by URL are recognized as links to exported pages only if they use the host name under which the export runs.
* Only pages that the content author of `MarkdownExport.Code.ExportService` may view are exported, as with the PDF
  export and its service page: if a user with fewer rights than the exporting users last changed its content, pages
  are missing from the file without notice. Have an administrator restore the page, e.g. by upgrading the extension,
  or by uninstalling and installing it again.
* All guests count as the same user: a guest who knows the address of another guest's export can download its file.
  Guests only export what guests can view, though.

## Building

Build with Maven and Java 17: `mvn clean install`. Then install `org.xwiki.contrib.markdownexport:markdown-export-ui`
through the Extension Manager, from a Maven repository that holds the build.
