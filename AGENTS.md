# AGENTS.md

zdb is an embedded relational database without dependencies. The process lives in `README.md`, the rules in the skills, the contract in each `package-info.java`.

- `/sbce` — the spec comes before the code; a new or changed statement needs the user's approval
- `/bug-fix` — the loop for fixing a bug
- `/performance-round` — the loop for improving speed or memory
- `/java-cli-script` — for `zdbBench`
- Build and test with `zb`. The `Publish to Maven Central` workflow publishes with `zcentral`; never run `zcentral -publish` locally.

Skills are installed from [airails.dev](https://airails.dev).

## Before changing `src`

- Fixing a bug: follow [Bug fixes](README.md#bug-fixes). `zfix` has to exit with 0.
- Improving speed or memory, or touching a path that every statement or confirmation takes: open a round first, see [Performance changes](README.md#performance-changes).
- Make one change at a time. Stop after each one, so the user can review and commit it.

## Never

- Commit or push. A push to `main` publishes a release.
- Run anything else while a benchmark runs.
- Shorten `zdbBench` by hand; use `zround check --trial`.
- Report a speed gain without `zround check`.
