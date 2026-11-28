## JavaScript / HTML / CSS / Web

### Code Organization
- JavaScript follows the
  [JavaScript Best Practices](https://dev.xwiki.org/xwiki/bin/view/Community/DevelopmentPractices#HJavaScriptBestPractices),
  in particular AMD modules and `async`/`await` for new code.
- Extract logic into helper functions in separate modules, to keep the actual browser scripts
  small.

### Data Flow
- Instead of mining the DOM or display texts (see *Data Flow* in
  `coding-guidelines/CLAUDE.coding_rules.md`), keep the data in the application state or
  pass it as function parameters. Where it has to be attached to the
  page or kept across page loads, use suitable means like `data-*` attributes, cookies or
  local storage.

### Additional JavaScript Specific Coding Conventions
- Do not use `var`. Use `const` and `let` instead.
- Use arrow function expressions for closures, where possible.
