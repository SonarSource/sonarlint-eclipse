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

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.Test;
import org.sonarlint.eclipse.core.internal.LogListener;

import static org.assertj.core.api.Assertions.assertThat;

public class SonarLintLoggerTest {

  /**
   * Listeners are registered at startup (UI plugin, Sentry, ...) while other threads, like the backend initialization,
   * are already logging. Registering a listener while the logger is iterating over the listeners must not make the
   * logging thread fail.
   */
  @Test
  public void registering_a_listener_while_logging_does_not_fail() throws InterruptedException {
    var insideInfo = new CountDownLatch(1);
    var resume = new CountDownLatch(1);
    var blockingListener = new NoOpListener() {
      @Override
      public void info(@Nullable String msg) {
        insideInfo.countDown();
        await(resume);
      }
    };
    var lateMessages = new AtomicInteger();
    var lateListener = new NoOpListener() {
      @Override
      public void info(@Nullable String msg) {
        lateMessages.incrementAndGet();
      }
    };

    var failure = new AtomicReference<Throwable>();
    var loggingThread = new Thread(() -> {
      try {
        SonarLintLogger.get().info("first message");
      } catch (Throwable t) {
        failure.set(t);
      }
    });

    SonarLintLogger.get().addLogListener(blockingListener);
    try {
      loggingThread.start();
      // The logging thread is now in the middle of the iteration over the listeners
      assertThat(insideInfo.await(10, TimeUnit.SECONDS)).isTrue();

      SonarLintLogger.get().addLogListener(lateListener);
      resume.countDown();
      loggingThread.join(TimeUnit.SECONDS.toMillis(10));

      assertThat(loggingThread.isAlive()).isFalse();
      assertThat(failure.get()).isNull();

      // The new listener is taken into account by the next messages
      SonarLintLogger.get().info("second message");
      assertThat(lateMessages).hasValue(1);
    } finally {
      resume.countDown();
      SonarLintLogger.get().removeLogListener(blockingListener);
      SonarLintLogger.get().removeLogListener(lateListener);
    }
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(10, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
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
