@CLAUDE.workflow_rules.md

## Commit and PR Guidelines
- Feature branch naming convention: `features/<Feature Issue ID>-<Feature Issue Title, cleaned to make it a valid GIT branch name>`
- Use concise commit messages:
  - the current issue ID and title this commit belongs to (inquire it from the user if unknown),
  - followed by an empty line
  - and a compact summary focused on the **intent** of the change (what it should achieve), not a description of the actual code changes or a list of touched files - the diff already shows that. Mention implementation details only where they are non-obvious and needed to understand the change.
- Describe only the state being committed, not the path you took to get there. Abandoned approaches, intermediate fixes, and "first I tried X then Y" narration do not belong in the message.
- Stage only what belongs to the change at hand.
- Close the message with an AI disclaimer: "Co-Authored-By: <Your Name>"

@CLAUDE.coding_rules.md
