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
package org.sonarlint.eclipse.core.internal.backend;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Whether Security Hotspots are possible in the workspace: they are as long as one open project can have them, as told by
 * the backend. An open project it did not tell about yet counts as available, and so does the workspace until its projects
 * are known.
 */
public class HotspotsAvailability {

  public interface Listener {
    void onHotspotsAvailabilityChanged(boolean available);
  }

  private final Map<String, Boolean> availabilityByOpenScopeId = new HashMap<>();
  private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
  private boolean available = true;
  private boolean scopesInitialized;

  public synchronized boolean isAvailable() {
    return available;
  }

  /** The open projects at startup, kept next to a project opened in the meantime. */
  public void initializeScopes(Collection<String> openScopeIds) {
    update(() -> {
      scopesInitialized = true;
      openScopeIds.forEach(id -> availabilityByOpenScopeId.putIfAbsent(id, Boolean.TRUE));
    });
  }

  /** A project that is already known keeps what the backend told about it: it can be reported opened twice, around the startup. */
  public void scopesAdded(Collection<String> openedScopeIds) {
    if (openedScopeIds.isEmpty()) {
      return;
    }
    update(() -> openedScopeIds.forEach(id -> availabilityByOpenScopeId.putIfAbsent(id, Boolean.TRUE)));
  }

  public void scopeRemoved(String scopeId) {
    update(() -> availabilityByOpenScopeId.remove(scopeId));
  }

  /** Ignored for a scope that is not open, so that a late notification cannot bring a closed project back. */
  public void changeAvailability(String scopeId, boolean scopeAvailable) {
    update(() -> availabilityByOpenScopeId.computeIfPresent(scopeId, (id, previous) -> scopeAvailable));
  }

  /** Back to the state before the backend started, without telling the listeners. */
  public synchronized void reset() {
    availabilityByOpenScopeId.clear();
    scopesInitialized = false;
    available = true;
  }

  public void addListener(Listener listener) {
    listeners.add(listener);
  }

  public void removeListener(Listener listener) {
    listeners.remove(listener);
  }

  private void update(Runnable change) {
    Boolean newValue = null;
    synchronized (this) {
      change.run();
      // Without the startup scopes the empty map does not mean that no project is open
      var current = !scopesInitialized || availabilityByOpenScopeId.containsValue(Boolean.TRUE);
      if (current != available) {
        available = current;
        newValue = current;
      }
    }
    if (newValue != null) {
      for (var listener : listeners) {
        listener.onHotspotsAvailabilityChanged(newValue);
      }
    }
  }
}
