@CLAUDE.workflow_rules.md

## Commit and PR Guidelines
Issues, branches, commit messages and pull requests follow the XWiki conventions: the
`xwiki-pull-request` and `xwiki-jira` skills, and the `Co-Authored-By` trailer naming the AI tool
and its model, as the [AI Policy](https://dev.xwiki.org/xwiki/bin/view/Community/AIPolicy)
requires. In addition:
- Describe only the state being committed, not the path you took to get there. Abandoned
  approaches, intermediate fixes, and "first I tried X then Y" narration do not belong in the
  message.
- Stage only what belongs to the change at hand.
- Name the branch of an issue `features/<issue key>-<issue title>`, with the title cleaned to a
  valid Git branch name, e.g. `features/XWIKI-12345-attachment-sorting`. A change across several
  repositories uses a `feature-deploy-*` branch of the same name in each repository instead
  (`xwiki-pull-request` skill). For a security issue that isn't disclosed yet, use the issue key
  and a neutral description instead of the title, since a pushed branch is public at once.

@CLAUDE.coding_rules.md
