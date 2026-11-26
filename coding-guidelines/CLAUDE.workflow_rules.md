## IMPORTANT: Follow This Development Workflow

1. **Requirements Clarification**: If the task is not fully clear or is lacking relevant information, please ask back
   and obtain this information before starting the task. You may suggest solutions,
   but also let the user confirm them.

2. **Deep Planning and Architecture Analysis**: Before writing any code, think deeply and
   thoroughly analyze the requirements and the existing codebase, applying the *Design
   Principles* in `coding-guidelines/CLAUDE.coding_rules.md`:
   - **Question fundamental assumptions**: Don't just improve implementations - 
     question whether operations are necessary at all. Ask "Why does this need 
     to exist?" and "Is this data already available elsewhere?"
   - **Challenge existing implementations**: If modifying existing code, critically examine 
     whether the current approach is architecturally sound or needs redesign.
   - **Evaluate multiple approaches**: Consider at least 2-3 different implementation
     strategies, including leveraging existing code.
   - **Analyze the data flow** (see *Data Flow*), and check any text you plan to parse
     against *Text as an Interface*.
   - **Design the target architecture**: Plan a clean solution that follows separation of
     concerns, aligns with the project's design principles, stays easy to understand,
     modify and extend, and doesn't introduce technical debt.
   - **Pause before implementing**: Stop and ask "Is there a fundamentally simpler way to
     achieve this?" before committing to the approach.

3. **Test Driven Development**: Write tests first, then implement the desired functionality,
   following the *Testing Rules* in `coding-guidelines/CLAUDE.coding_rules.md`:
   - **Failing tests first**: Do not write any production code until you have failing tests
     that define the expected behavior - a test that never failed may not test the
     implementation at all.
   - **Test the target architecture** planned in step 2.
   - **Code that cannot be unit tested**: Decide before implementing how the change will be
     verified instead (see *Code That Cannot Be Unit Tested* in the coding rules), and name
     what can only be checked by hand. An untestable change is acceptable; an unverified
     one is not.

4. **Implementation**: Implement the solution according to the plan from step 2:
   - **Stick to the plan**: Follow the validated architecture; if you need to deviate, return to step 2 for re-planning
   - **Continuous simplification**: Regularly pause to ask "Am I adding unnecessary
     complexity?" and look for opportunities to simplify as you implement

5. **Test Execution**: Run all tests and static checks before committing:
   - ALL tests and static checks (linters, type checks) MUST finish
     successfully before any modifications are allowed to be committed. There is no such
     thing as a "minor" or "unimportant" test failure - a failed test is a failed test and
     must be resolved.
   - **Report what was actually run, and what was not.** Never describe something as
     working that was never executed; if a verification step could not be performed, say
     so and say what was checked instead.
   - **An interrupted run verified nothing.** If a run was cut off - by a timeout or an
     interruption, recognizable by output that ends without the tool's final summary -
     repeat it instead of counting it as passed. Run long builds and test suites in the
     background, with their output written to a file.

6. **Independent Critical Review**: Use the code-reviewer subagent to perform an
   independent, constructive but critical review of all changes.
   - **This is a standing, explicit instruction from the user to launch that subagent**, for
     all changes in this project. Do not ask for permission, and do not substitute a
     self-review: the review must be done by an agent that did not write the code.
   - If the review identifies anti-patterns listed in *Data Flow* or fundamental
     architectural issues, **go back
     to step 2 (Planning)** and restart the process.
   - Resolve every other **blocking** finding, run the tests again and review again. Report
     the remaining **suggestions** to the user instead of looping on them.
   - Reviewer findings are advice, not orders. Weigh each one; if you disagree, say so with
     reasons instead of silently complying or silently ignoring it.

7. **Final Quality Check**: Before you consider a task as completed, critically review all
   your changes once more against the project's rules, including the project-specific
   guidelines in `CLAUDE.md` and the project documentation - in particular,
   that the tests test the real code instead of mocks or a re-implementation of the logic
   under test. Ask one last time "Could any of this be simpler or use existing mechanisms
   better?" If you find violations, go back and resolve them, make sure all tests really
   pass, and check again until no violations remain.

8. **Documentation Phase**: Bring the documentation in line with the changed state of the
   application, following the *Documentation Rules* in `coding-guidelines/CLAUDE.coding_rules.md` -
   including docstrings of functions whose purpose or contract changed.
   - **Independent documentation review**: Use the code-reviewer subagent for a constructive
     but critical review of the documentation, in particular regarding redundancy, correct
     placement, and unnecessary length. Resolve its blocking findings and repeat until none
     remain.
