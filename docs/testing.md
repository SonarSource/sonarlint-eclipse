---
title: Testing
description: Which test level to use in this repository, the harnesses to use, what to fake and how to run tests.
---

# Testing

## Choose a test level

1. **Default: a JUnit 4 test in `org.sonarlint.eclipse.core.tests`.** It runs inside a real Eclipse runtime without the UI
   harness, for core, UI, JDT and CDT code. Surefire only picks up classes named `*Test`.
   - Pure logic: a plain test class, such as `EnabledLanguagesModelTest`.
   - Workspace, projects, preferences or connections: extend `SonarTestCase`.
2. **E2E test in `e2e/`** (RedDeer, driving a real Eclipse IDE) only when the behaviour depends on:
   - views, wizards, dialogs or other workbench wiring;
   - analysis results produced by the real backend (no enabled core test covers them);
   - a SonarQube Server or Cloud instance;
   - m2e or Buildship project import, analysis of a real CDT project in the IDE, or a specific target platform.

Test through the public entry point of the behaviour, not its internal collaborators.

## Harnesses and fixtures

`SonarTestCase` and `JobHelpers` are in `org.sonarlint.eclipse.core.tests/src/test/java/org/sonarlint/eclipse/tests/common/`.

| Need | Use |
|---|---|
| A workspace project | `SonarTestCase.importEclipseProject` with a project from `org.sonarlint.eclipse.core.tests/testdata/` |
| Wait for workspace and build jobs | `JobHelpers.waitForJobsToComplete` |
| Wait for an asynchronous result | `SonarTestCase.awaitAssertions` |
| Temporary files | JUnit `TemporaryFolder` |
| Logic behind a UI element | Keep it out of SWT and test it directly: `EnabledLanguagesModelTest`, or `PopupUtilsTest`, which injects the async executor |

For E2E, add the test to the matching module (`e2e/org.sonarlint.eclipse.e2e.standalone`, `.cdt`, `.connected.sq`, `.connected.sc`):

- Extend `AbstractSonarLintTest`, or `AbstractSonarQubeConnectedModeTest` for SonarQube Server (started with Orchestrator).
- Reuse or extend the page objects and wait conditions under `e2e/org.sonarlint.eclipse.e2e.shared/`.
- Put sample projects in `e2e/projects/`.

All test classes of `org.sonarlint.eclipse.core.tests` share one Eclipse runtime. `SonarTestCase` removes projects and connections
once per class, so reset the preferences and listeners your test changes. `org.sonarlint.eclipse.core.tests/plugin_customization.ini`
predefines a connection named `default`.

## Fake vs real

- Real: the Eclipse runtime, workspace, preferences, secure storage and temporary files.
- Do not mock the backend (`SonarLintBackendService`), which the UI plug-in starts. Test behaviour that depends on its answers in E2E.
- Mock only Eclipse, JDT or CDT interfaces that are impractical to create for real, as `JdtUtilsTest` does with `IJavaProject`.
- Fake the outside world. There is no fake SonarQube or HTTP server in this repository: server behaviour is tested in E2E against
  a real instance.

## Avoid

- Mocking this repository's own classes. Some existing tests do; do not copy them.
- An E2E test for behaviour a core test can cover.
- New tests that call public websites, as `HttpClientTest` and `EclipseUpdateSiteTest` do.
- `Thread.sleep`: wait with the helpers above, or with Awaitility and RedDeer `WaitUntil` in E2E.
- Copying or counting on `AnalyzeStandaloneProjectJobTest` and `SonarLintMarkerUpdaterTest`: both are `@Ignore`d as flaky.

## Run

```shell
mvn clean verify                             # all core tests, from the repository root
mvn clean verify -Dtest=PopupUtilsTest       # one test class
```

E2E tests need the update site from `mvn clean verify -DskipTests`, and a `-Dtarget.platform` naming a file in `target-platforms/`.
`e2e/README.md` holds the command for each module; add `-Dtest=<Class>` to it to run one class. For `latest-java-25`, CI also raises JAXP size limits through `MAVEN_OPTS`
(`.github/workflows/build.yml`); set the same if target platform resolution fails with `JAXP00010003`.

For the SonarQube Cloud module, `export SONARCLOUD_IT_TOKEN` and then call `mvn` without the `env` prefix shown in
`e2e/README.md`, so that the token stays off the command line.
