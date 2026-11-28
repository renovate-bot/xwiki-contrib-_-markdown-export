# Coding Rules

## Design Principles

### Simplicity and Existing Mechanisms
- **Start from what exists**: search for existing functions, patterns and mechanisms that
  could handle the requirement, and extend or compose them rather than building a new or
  parallel system.
- **Compare solutions by total system complexity**, not local complexity, and choose the
  simplest one that meets the requirements - usually the smallest addition to existing code.
- **Justify every new abstraction, special case, configuration option or layer.** If you
  cannot clearly explain why it is necessary, leave it out.
- **Handle edge cases through general mechanisms** rather than special-case code.
- Further red flags for unnecessary complexity: complex fallback logic, and temporary or
  marker systems, where a simpler, direct approach is available.

### Data Flow
- **Trace where data originates** (backend API, user input, calculated values) and how it
  is transformed on its way through the system.
- **Use data from its source, in structured form.** Before extracting, parsing or deriving
  a value, check whether it is already available - in the application state, a backend
  response, a parameter. Do not duplicate data or add unnecessary transformations.
- **Anti-patterns** - eliminate them, do not improve them:
  - **Output Parsing**: Never parse text that was formatted for a person - display text, a
    message, a log line, aligned console output - to recover a value. That includes the
    output of your own code; use the original data source instead.
  - **Redundant Calculations**: recalculating values that are already computed and available.
  - **DOM Mining**: querying DOM elements for data that should be passed as parameters; it
    breaks as soon as the UI structure or display format changes.
  - **Format Dancing**: converting structured data to text and parsing it back.

### Text as an Interface
Where text is the only interface - files, command line tools, other processes - passing a
value as text is legitimate. What decides is whether the text is a **defined format**
(fields specified, e.g. a documented file format or a tool's documented output) or an
**incidental rendering** meant for a person, whose layout nobody promised to keep:
- Where a tool offers a structured mode (JSON, XML), use it, and read it with a real parser
  rather than a regular expression.
- A format the project defines itself states its delimiter and guarantees that the
  delimiter cannot occur in a field - enforced where the data is written.
- Where a rendering is the only source, parse it defensively: match exactly what is
  needed, check that it matched, fail with a clear message if not, and say in a comment
  why nothing better is available.

### Refactoring
- **Replace, do not run in parallel.** When refactoring away an anti-pattern or deprecated
  functionality, do not keep transitional code or fallback paths supporting both the old
  and the new approach, and no tests of "backwards compatibility" with the problematic
  pattern. Test the new implementation only.
- **Remove completely, in the same commit**: the deprecated code, its tests and its
  documentation - a dropped option or file format must not survive in the README as a
  second, now wrong, way of doing it. Verify that no traces remain.
- Ensure tests fail if deprecated patterns are reintroduced.
- These rules apply to code that isn't public API. Public API is deprecated before it's removed,
  as the [Backward Compatibility](https://dev.xwiki.org/xwiki/bin/view/Community/DevelopmentPractices#HBackwardCompatibility)
  rules of XWiki describe.

## Testing Rules
These rules add to XWiki's [Testing](https://dev.xwiki.org/xwiki/bin/view/Community/Testing/) rules and the
`xwiki-test-guidelines` skill.

1. **Main Principle: Test production code.**
   A test's purpose is to ensure that the PRODUCTION CODE works, is reliable and does not contain bugs.
   Any test which fails to achieve this goal is meaningless!
   Every test MUST test the production code in the first place - not code copies, not helper facades - and assert on its *observable* outputs or side-effects.
2. **Write strict assertions.**
   Tests must ensure that the production code works correctly - **always and reliably**.
   Never write assertions which check if the code "mostly" works, or "sometimes" works - this fails the entire purpose of tests.
3. **One reason to fail.**
   Structure each unit test around a single behaviour or branch (Arrange → Act → Assert). Multiple assertions are fine if they cover the same concept.
   Functional tests are scenarios sharing one fixture instead, as
   [Docker Testing](https://dev.xwiki.org/xwiki/bin/view/Community/Testing/DockerTesting/#HScenarios) describes.
4. **Mock collaborators, never the subject.**
   Mock the collaborators of the class under test - in XWiki its injected components (`@MockComponent`) - or use the real ones where they are cheap (`@ComponentList`), but never the class or function under test.
   If a piece of logic can only be tested by mocking away most of what it does, a unit test verifies nothing - test it in an integration or functional test instead.
5. **Don't re-implement logic in the test.**
   Hard-code simple inputs and the expected result; duplicating algorithms inside the test just hides bugs.
   Derive the expected result independently - from the specification, a reference or a hand calculation -
   never by running the code under test and copying its output. When a test fails after a change,
   re-derive the expected value before changing it.
6. **Keep unit tests independent and stateless.**
   No shared globals, singletons, or reused objects across test cases; reset or re-create fresh fixtures every run.
7. **Fail fast, diagnostically.**
   A failing assertion must read like an error message a human can act on instantly - avoid cryptic comparisons or large diffs.
8. **Adapt the test, not the production code.**
   If a deliberate refactor breaks a test, fix the test. Add logic to production code *only* when it serves real behaviour, never as a shim to appease a test.
9. **Be deterministic and fast.**
   Eliminate randomness and real time; keep unit tests free of network and file-system dependencies, and aim for sub-second execution so the suite can be run constantly.
10. **Cover contracts, not percentages.**
    Strive for meaningful paths and edge cases, and a **good quality coverage** of more than 90%. The coverage threshold of the project (`xwiki.jacoco.instructionRatio`) is a floor that a change doesn't lower.
    100 % line-coverage is worthless if assertions are superficial or completely missing.
11. **Validate external-system assumptions separately.**
    Where tests rely on assumptions about another system, check them in a contract or integration test against the real implementation - e.g. a Java integration test with the real components - to ensure your mocks reflect reality.
12. **One clear purpose per test module and class.**
    Do not combine tests for different production modules in one file, avoid redundant test
    classes, and do not rename test modules without a compelling reason.

### Code That Cannot Be Unit Tested
Some code consists almost entirely of side effects on systems a test cannot stand in for -
deployment and provisioning scripts, glue code driving external tools. Forcing unit tests onto
it produces tests of mocks. Verify it in layers instead, as `CLAUDE.md` describes for the
project. Wiki pages, templates and JavaScript are not of this kind: XWiki has automated tests for
them (see *Testing* in `CLAUDE.xwiki_rules.md`).
- **Static checks** (linters, syntax and build checks) for every change - they are cheap.
- **Unit tests for the pure logic.** Extract side-effect-free logic so it can be tested,
  and test it following the rules above.
- **Prefer an automated check over a manual one**: a build-time check of the sources saves
  a manual verification round for the rest of the project's life.
- **A real run** for everything else, verified by hand on a development system.

## Coding Conventions and Implementation Rules
- Code is read much more often than it is written - it should be designed to be easily readable and understandable.
- Follow established best practices: separation of concerns, encapsulation,
  extracting common functionality / modularization, and in general write maintainable
  code. Avoid duplicating logic and use properly tested common methods and functions
  instead. Leave modified code in a better state than it was before.
- New code follows these rules completely, even where the surrounding code does not -
  copying a bad pattern because the surrounding code uses it is not acceptable. If cleaning
  up the touched code would cost more than the task itself, propose it to the user with an
  effort estimate instead of doing it unasked.
- Ensure a clear and understandable control flow. Avoid deeply nested jumps with statements like `return`, `break` or `continue`. Guard clauses at the beginning of a block in which it modifies the control flow are ok.
- When changing interfaces, update all callers, tests and relevant documentation.
- Silence a linter or static analysis finding at the scope of the affected element, with a
  comment giving the reason - for Java as the
  [Java Code Style](https://dev.xwiki.org/xwiki/bin/view/Community/CodeStyle/JavaCodeStyle/#HQualitycheckignores)
  describes, never with `NOSONAR`. Never disable a rule for the whole project because of one
  occurrence. Likewise, never lower a threshold (such as the test coverage) or exclude code
  from a check to make it pass, beyond such justified exceptions; a change that only removes
  covered code adjusts the coverage threshold as the `xwiki-increase-test-coverage` skill
  describes.

### Error Handling Guidelines
- Say what failed and what to do about it: name the file, the host, the missing tool.
  `config.ini: key 'url' is missing` is an error message; `setup failed` is not.
- Validate inputs and prerequisites up front, before the first irreversible step, and
  report all problems found at once rather than only the first one.
- Never substitute a default, a placeholder or a guess for missing, invalid or ambiguous
  data just to keep going. Fail, or leave the affected item open and report it - a wrong
  result that looks plausible is worse than none.
- Log all unexpected exceptions with enough context for debugging.
- Always notify the user if something goes wrong; in a frontend with a user-friendly
  message for common issues like network failures. Use consistent error response formats
  from the backend to the frontend.

## Dealing With Unexpected Application or Code Behaviour
- First make sure you really understand the occurring problem properly.
- Challenge and validate your assumptions. Is there really happening what you
  assume to happen? Incorrect assumptions about what is happening are a frequent
  reason for unexpected problems. Use additional tests and logging as required to
  confirm what's actually happening.
- Assume external systems, services and frameworks you need to interface with are working
  correctly according to the specification, unless you explicitly know otherwise.
  Do not create workaround code for hypothetical problems in other services which
  most likely don't exist.
- Always identify and resolve the root cause, and remove or correct defective code,
  instead of layering "work-around code" on top. Such code is nearly always the wrong
  approach and adds unnecessary complexity and maintenance issues.

## Security Considerations
- Inject credentials from the outside - environment variables, a secret store, or a file
  outside the project directory - rather than storing them in plain text in files within
  the project.
- Never pass a credential as a command line argument: arguments are visible to every local
  user in the process list, and end up in the shell history. Pass it through the
  environment, a file with mode 600 or standard input.
- Create files holding credentials with mode 600 from the start: write a temporary file
  created with restrictive permissions and move it into place, rather than fixing the mode
  afterwards. Delete credentials that are no longer needed instead of leaving them behind
  in temporary or generated files.
- Never commit credentials to GIT. Ensure that config files containing credentials are
  excluded by .gitignore - check that they still are whenever you add another one - and
  that example config files never contain real credentials.
- Never log sensitive values like passwords or access tokens, mask them in log messages.
- Never read a credential into the conversation with an AI agent, and never write one into
  a commit message, a comment or the documentation. The same applies to confidential data -
  customer or personal data, raw data exports: an agent works with it only in the way
  `CLAUDE.md` permits, e.g. on anonymized copies or through tools that print aggregates
  only.
- Validate and sanitize all input from outside - in particular from the frontend - before
  using it in backend logic or requests. Validate input that ends up in a path, pass
  commands as argument lists rather than as a shell string, and bind query parameters
  instead of concatenating them.
- Avoid using `eval` or unsafe dynamic code execution in either frontend or backend.
- Encrypt all network communication - HTTPS, or TLS for other protocols such as SMTP or
  IMAP - and do not switch off certificate verification.
- In web applications: use secure cookies for session management, enforce a CORS policy,
  and never expose API keys or tokens to the frontend.

# Documentation Rules

Apply technical writing best practices: documentation must be clear, precise,
understandable, helpful and concise. Avoid filler prose, padding and repetition.

## General Principles
- Document the **current state** of the application - neither a former state which no longer
  exists, nor the current task which only matters right now: no documentation files
  describing the changes made for a task, they clutter the documentation and are obsolete
  almost immediately. Whenever you change the application, check whether the documentation
  needs to be extended or corrected.
- **Document intent, not implementation.** The code already shows *how* something works;
  documentation states *what* it achieves and *why*. Document key concepts and decisions,
  not every detail - over-documented detail goes stale quickly, because someone will forget
  to update it. Exception: genuinely obscure or hard to follow mechanics may be explained.
- **No redundancy.** Every point should be documented exactly once, in one canonical place.
  Merge overlapping information within a document; reference the canonical location across
  documents instead of repeating it. Duplicated text bloats the documentation, makes it hard
  to read and drifts out of sync as soon as one copy is changed.
  - Allowed exception: a "Getting started" section may name a feature and link to its
    canonical description - but without explaining it a second time.
- Refer to code by name - a function, a constant, a section - never by line number. A line
  number is wrong after the next edit anywhere above it, and nothing reports that.

## Wording and Terminology
These rules apply to all prose written for humans: comments, docstrings, Javadoc,
explanations, message and help texts, and the documents listed below.

- **Established terms, never invented ones.** For the thing you mean, use the expression
  that is customary in technical writing: "is rolled back", not "is turned back"; "aborts",
  not "goes down". Established figures of speech like "bottleneck" or "frozen" are fine;
  the rule targets self-coined labels, which leave the reader guessing - in a help text,
  a reader who is already stuck. If a genuinely new concept has no customary term, describe
  it, or introduce the new term explicitly at first use.
  **Check: is this expression familiar to me, for this meaning, from technical writing?**
  If not, use the more sober, more boring word.
- **The same term for the same thing, throughout.** Do not alternate between synonyms when
  you mean the same thing: either "job" everywhere or "task" everywhere. In an explanation,
  variation raises the suspicion that two different things are meant, which costs the
  reader more time than the repetition would have.
  **Check: have I already called this same thing something else in this text?**
  - Where this collides with the rule above - an invented term is established in this
    project - the rule above wins: do not carry the invented term forward, replace it with
    the customary one, and do not coin a third term in the process.
  - Prose should use the same term as the identifiers it describes: if the class is called
    `RetryPolicy`, write "retry policy", not "repeat strategy". Where the identifier cannot
    be renamed (public API, database column, protocol field) and its name is an invented
    one, use the customary term in prose and note the discrepancy once per document: "the
    job (called `Task` in the code)".
- **Documentation in a language other than English.** The language of these guidelines, or
  of the prompt you were given, does not determine the language of what you write: follow
  the project's documentation language and keep one language per document. Both rules above
  then apply to *that* language. The question is always what practitioners actually write in
  it - not what an English term translates to.
  - Many English terms are used untranslated in other languages, and should stay that way.
    German technical prose says *Thread*, *Commit*, *Deployment*, *Pull Request*; "Faden",
    "Übergabe" or "Abrufanfrage" are inventions in the sense of the first rule, and the
    reader has to translate them back before understanding them.
  - Conversely, where the target language has a customary word of its own, use it instead of
    the English one - German *Verzeichnis*, *Datensatz*, *Abfrage*, not "Directory",
    "Record", "Query".
  - Do not calque English idiom or sentence structure. Rendering "make sure that" as "mache
    sicher, dass" produces something no German speaker writes, where "stelle sicher, dass"
    is the plain expression.
  - Identifiers, configuration keys, error codes and log messages are quoted, not
    translated.

## Where Documentation Belongs
- **`README.md`** - the essentials only: what the project is and does, a compact "from zero
  to usable" getting-started example, and usage instructions. The user documentation of an
  XWiki contrib extension is its page on extensions.xwiki.org once it exists; the README then
  follows the [contrib template](https://contrib.xwiki.org/xwiki/bin/view/Main/WebHome#HREADMEmdTemplate) and
  links to it.
- **`README_DETAILS.md`** (or the project's `docs/`) - general architecture and design
  decisions and comparable background. Referenced from the README, never duplicated in it.
- **Code comments / docstrings** - local implementation decisions, and explanations of
  obscure mechanics, where the exception above applies, belong next to the code they
  describe, not in the README.
- **`CLAUDE.md`** - loaded in full into every AI agent session, so only what is needed
  before opening any code: commands, constraints that are easy to violate, and pointers
  into the documentation. A description of the modules and how they work belongs in the
  docstrings and the design documentation, not here.

## Code Comments and Docstrings
- Document every public API element and every non-trivial function, method or class with
  a short docstring stating *what* it does, or which goal it serves - a precise sentence or
  two beats a novel.
- Document non-obvious contracts, constraints and side effects (error behaviour, thread
  safety, ownership); these are not visible from the signature.
- Don't describe a function's callers in its comment (e.g. "called by X", "only used
  during Y"): callers change, nobody revisits the callee's comment when they do, and it
  silently becomes wrong.
- Don't restate what the code already makes obvious. That is redundancy as well, and it
  becomes inconsistent with the actual behaviour over time.
- When refactoring, remove obsolete comments. Avoid notes about where code used to live;
  keep the codebase clean and focused on its current structure.
