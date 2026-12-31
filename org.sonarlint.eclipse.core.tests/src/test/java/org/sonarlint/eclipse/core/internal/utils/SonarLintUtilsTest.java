/*
 * SonarLint for Eclipse
 * Copyright (C) SonarSource Sàrl
 * sonarlint@sonarsource.com
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package org.sonarlint.eclipse.core.internal.utils;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.sonarlint.eclipse.core.SonarLintLogger;
import org.sonarlint.eclipse.core.internal.LogListener;
import org.sonarlint.eclipse.core.internal.SonarLintCorePlugin;
import org.sonarlint.eclipse.core.internal.preferences.SonarLintGlobalConfiguration;
import org.sonarlint.eclipse.core.resource.ISonarLintProject;

import static org.assertj.core.api.Assertions.assertThat;

public class SonarLintUtilsTest {

  private final TraceListener traceListener = new TraceListener();

  @Before
  public void registerTraceListener() {
    SonarLintLogger.get().addLogListener(traceListener);
  }

  @After
  public void resetTracing() {
    SonarLintLogger.get().removeLogListener(traceListener);
    InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).remove(SonarLintGlobalConfiguration.PREF_IDE_TRACING_OUTPUT);
  }

  @Test
  public void shouldNotBuildTraceOfFailedAdaptationWhenTracingIsDisabled() {
    setIdeTracing(false);
    var element = new NotAdaptable();
    var evaluatedTraces = new AtomicInteger();

    assertThat(SonarLintUtils.adapt(element, ISonarLintProject.class, () -> "trace " + evaluatedTraces.incrementAndGet())).isNull();
    assertThat(SonarLintUtils.adapt(null, ISonarLintProject.class, () -> "trace " + evaluatedTraces.incrementAndGet())).isNull();

    assertThat(evaluatedTraces).hasValue(0);
    assertThat(element.toStringCalls).hasValue(0);
    assertThat(traceListener.traces).noneMatch(trace -> trace.contains("trace "));
  }

  @Test
  public void shouldTraceFailedAdaptationWhenTracingIsEnabled() {
    setIdeTracing(true);

    assertThat(SonarLintUtils.adapt(new NotAdaptable(), ISonarLintProject.class, () -> "not adaptable trace")).isNull();
    assertThat(SonarLintUtils.adapt(null, ISonarLintProject.class, () -> "null trace")).isNull();

    // Other threads of the shared Eclipse runtime can log traces as well
    assertThat(traceListener.traces).contains(
      "not adaptable trace -> 'NotAdaptable' could not be adapted to '" + ISonarLintProject.class.getCanonicalName() + "'",
      "null trace");
  }

  @Test
  public void shouldForwardTracedExceptionWhenTracingIsDisabled() {
    setIdeTracing(false);
    var exception = new IllegalStateException("expected");

    SonarLintLogger.get().traceIdeMessage("message", exception);

    assertThat(traceListener.exceptions).contains(exception);
  }

  @Test
  public void shouldReturnPid() {
    assertThat(SonarLintUtils.getPlatformPid()).isNotZero();
  }

  @Test
  public void shouldReturnEuUrlWhenRegionIsMissingOrEu() {
    assertThat(SonarLintUtils.getSonarCloudUrl(null)).isEqualTo("https://sonarcloud.io");
    assertThat(SonarLintUtils.getSonarCloudUrl("EU")).isEqualTo("https://sonarcloud.io");
  }

  @Test
  public void shouldReturnUsUrlForUsRegion() {
    assertThat(SonarLintUtils.getSonarCloudUrl("US")).isEqualTo("https://sonarqube.us");
    assertThat(SonarLintUtils.getSonarCloudUrl("us")).isEqualTo("https://sonarqube.us");
  }

  @Test
  public void shouldReturnAuUrlForAuRegion() {
    assertThat(SonarLintUtils.getSonarCloudUrl("AU")).isEqualTo("https://sonarqube.au");
    assertThat(SonarLintUtils.getSonarCloudUrl("au")).isEqualTo("https://sonarqube.au");
  }

  @Test
  public void shouldAllowOverridingAuUrl() {
    var property = "sonarlint.internal.sonarcloud.au.url";
    System.setProperty(property, "https://au-staging.example");
    try {
      assertThat(SonarLintUtils.getSonarCloudUrl("AU")).isEqualTo("https://au-staging.example");
    } finally {
      System.clearProperty(property);
    }
  }

  private static void setIdeTracing(boolean enabled) {
    InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).putBoolean(SonarLintGlobalConfiguration.PREF_IDE_TRACING_OUTPUT, enabled);
  }

  private static class NotAdaptable {
    private final AtomicInteger toStringCalls = new AtomicInteger();

    @Override
    public String toString() {
      toStringCalls.incrementAndGet();
      return "NotAdaptable";
    }
  }

  private static class TraceListener implements LogListener {
    private final List<String> traces = new CopyOnWriteArrayList<>();
    private final List<Throwable> exceptions = new CopyOnWriteArrayList<>();

    @Override
    public void info(@Nullable String msg) {
      // not a trace
    }

    @Override
    public void error(@Nullable String msg) {
      // not a trace
    }

    @Override
    public void error(@Nullable String msg, Throwable t) {
      // not a trace
    }

    @Override
    public void debug(@Nullable String msg) {
      // not a trace
    }

    @Override
    public void debug(@Nullable String msg, Throwable t) {
      // not a trace
    }

    @Override
    public void traceIdeMessage(@Nullable String msg) {
      traces.add(msg);
    }

    @Override
    public void traceIdeMessage(@Nullable String msg, Throwable t) {
      exceptions.add(t);
    }
  }
}
