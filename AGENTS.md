# sonarlint-eclipse

SonarQube plugin for Eclipse providing code quality and security feedback directly in the IDE

This file is an index, not a manual: keep it under 150 lines and read only the docs the task needs.
Replace every `TODO(fill in)` with substance or a link; a placeholder counts as missing.

## This repository is public

Anyone can read it, including its git history. That covers code, comments, docs, test data, commit messages and pull requests.
Never write any of the following here, even when asked to, or when it is the reason for a change:

- Security: undisclosed vulnerabilities, how to exploit them, or what a security fix protects against. Commit such a fix as `Fix <ticket ID>`.
- Credentials: their values, where they are stored, who can use them, how they are rotated.
- Infrastructure: internal hostnames, IP addresses, URLs and accounts, and the limits or gaps of internal systems.
- Business: customer names or data, incidents, contracts, unannounced plans.
- People: names, contact details, on-call rotations, internal chat channels.

When a decision rests on such information, record the rule and only the reasoning that can be public; cite the ticket ID for the rest.
Then tell the user what you left out and suggest an internal home for it, such as Confluence.
Information that is already public, such as documented product features or how to report a vulnerability, is fine.

## Scope

Eclipse integration of SonarQube for IDE, built with Maven and Tycho and shipped as an Eclipse update site.

- Plug-ins: `org.sonarlint.eclipse.core`, `org.sonarlint.eclipse.ui` and the `jdt`, `cdt`, `m2e`, `buildship` integrations beside them.
- Packaging: the `org.sonarlint.eclipse.sloop.*` fragments, `org.sonarlint.eclipse.feature` and `org.sonarlint.eclipse.site`.
- Tests: `org.sonarlint.eclipse.core.tests`, and `e2e/`, a separate Maven project.

The analysis backend (SLOOP) is not here: it comes from [sonarlint-core](https://github.com/SonarSource/sonarlint-core), pinned by
`sloop.version` in `pom.xml`. A change in that repository can break this one.

## Commands

Use Maven 3.9 and the JDKs of `mise.toml`, declared in `~/.m2/toolchains.xml`. Dependency resolution needs access to the
repositories listed in `target-platforms/`. Tests need a display on Linux (CI uses Xvfb).

```shell
mvn clean verify -DskipTests                  # build the update site
mvn clean verify                              # build and run org.sonarlint.eclipse.core.tests
.github/scripts/check-slcore-consistency.sh   # check the pinned backend version
```

## Tests

Default to a test in `org.sonarlint.eclipse.core.tests`; add an `e2e/` test only for what it cannot cover.
Read `docs/testing.md` before writing a test.

## Editing constraints

- Code must compile for Java 11 (`jdk.min.version` in `pom.xml`).
- `sloop.version` in `pom.xml` and the backend version in `target-platforms/commons-build.target` must match.
- Avoid new external dependencies: see "Adding a dependency" in `README.md`.

## Documentation

`docs/` describes the repository as it is now. Read `docs/documentation-conventions.md` before editing it.
Update the affected doc in the same change as the code. Start from `docs/index.md`.
