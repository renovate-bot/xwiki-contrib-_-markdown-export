## JavaScript / HTML / CSS / Web

### Code Organization
- Extract logic into helper methods or functions. Move as many of such methods as
  possible into separate JavaScript modules to keep the actual browser scripts small.

### Data Flow
- Instead of mining the DOM or display texts (see *Data Flow* in
  `coding-guidelines/CLAUDE.coding_rules.md`), keep the data in the application state or
  pass it as function parameters. Where it has to be attached to the
  page or kept across page loads, use suitable means like `data-*` attributes, cookies or
  local storage.

### Additional JavaScript Specific Coding Conventions
- Do not use `var`. Use `const` and `let` instead.
- Use arrow function expressions for closures, where possible.
- Avoid inline CSS and use CSS stylesheets or style blocks whenever it makes the
  HTML more readable.
