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
package org.sonarlint.eclipse.core;

import java.util.concurrent.atomic.AtomicReference;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.Test;
import org.sonarlint.eclipse.core.internal.LogListener;

import static org.assertj.core.api.Assertions.assertThat;

public class SonarLintLoggerTest {

  /** Listeners are registered at startup while other threads (e.g. the backend initialization) are already logging */
  @Test
  public void registering_listeners_while_logging_does_not_fail() throws InterruptedException {
    var failure = new AtomicReference<Throwable>();
    var stop = new java.util.concurrent.atomic.AtomicBoolean();
    var logging = new Thread(() -> {
      try {
        while (!stop.get()) {
          SonarLintLogger.get().info("message");
        }
      } catch (Throwable t) {
        failure.set(t);
      }
    });
    logging.start();

    var listeners = new NoOpListener[20_000];
    for (var i = 0; i < listeners.length && failure.get() == null; i++) {
      listeners[i] = new NoOpListener();
      SonarLintLogger.get().addLogListener(listeners[i]);
    }
    stop.set(true);
    logging.join();
    for (var listener : listeners) {
      if (listener != null) {
        SonarLintLogger.get().removeLogListener(listener);
      }
    }

    assertThat(failure.get()).isNull();
  }

  private static class NoOpListener implements LogListener {
    @Override
    public void info(@Nullable String msg) {
      // nothing
    }

    @Override
    public void error(@Nullable String msg) {
      // nothing
    }

    @Override
    public void error(@Nullable String msg, Throwable t) {
      // nothing
    }

    @Override
    public void debug(@Nullable String msg) {
      // nothing
    }

    @Override
    public void debug(@Nullable String msg, Throwable t) {
      // nothing
    }

    @Override
    public void traceIdeMessage(@Nullable String msg) {
      // nothing
    }

    @Override
    public void traceIdeMessage(@Nullable String msg, Throwable t) {
      // nothing
    }
  }
}
