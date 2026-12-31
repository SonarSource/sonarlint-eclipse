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

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import org.eclipse.jdt.annotation.Nullable;
import org.sonarlint.eclipse.core.internal.LogListener;
import org.sonarlint.eclipse.core.internal.preferences.SonarLintGlobalConfiguration;

public class SonarLintLogger {
  private static final SonarLintLogger instance = new SonarLintLogger();
  // Listeners are registered from several threads during the startup (UI plugin, Sentry, ...) while other threads, like the
  // backend initialization job, are already logging: a plain list fails with a ConcurrentModificationException in the logging
  // thread, which silently killed the backend initialization.
  private final List<LogListener> logListeners = new CopyOnWriteArrayList<>();

  private SonarLintLogger() {
    // singleton
  }

  public static SonarLintLogger get() {
    return instance;
  }

  public void addLogListener(LogListener listener) {
    logListeners.add(listener);
  }

  public void removeLogListener(LogListener listener) {
    logListeners.remove(listener);
  }

  public void error(@Nullable String msg) {
    for (LogListener listener : logListeners) {
      listener.error(msg);
    }
  }

  public void error(String msg, Throwable t) {
    for (var listener : logListeners) {
      listener.error(msg, t);
    }
  }

  public void info(@Nullable String msg) {
    for (LogListener listener : logListeners) {
      listener.info(msg);
    }
  }

  public void debug(@Nullable String msg) {
    for (LogListener listener : logListeners) {
      listener.debug(msg);
    }
  }


  public void debug(String msg, Throwable t) {
    for (var listener : logListeners) {
      listener.debug(msg, t);
    }
  }

  /** To be used when the message is costly to build: it is only evaluated when the IDE-specific tracing is enabled. */
  public void traceIdeMessage(Supplier<String> msg) {
    if (SonarLintGlobalConfiguration.isIdeTracingEnabled()) {
      traceIdeMessage(msg.get());
    }
  }

  public void traceIdeMessage(String msg) {
    for (LogListener listener : logListeners) {
      listener.traceIdeMessage(msg);
    }
  }

  public void traceIdeMessage(String msg, Throwable t) {
    for (var listener : logListeners) {
      listener.traceIdeMessage(msg, t);
    }
  }
}
