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

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Whether Security Hotspots are possible, per configuration scope, as told by the backend. A scope it did not tell
 * about yet counts as available.
 */
public class HotspotsAvailability {

  public interface Listener {
    void onHotspotsAvailabilityChanged(String configScopeId, boolean available);
  }

  private final Set<String> unavailableConfigScopeIds = ConcurrentHashMap.newKeySet();
  private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

  public boolean isAvailable(String configScopeId) {
    return !unavailableConfigScopeIds.contains(configScopeId);
  }

  public void changeAvailability(String configScopeId, boolean available) {
    var changed = available
      ? unavailableConfigScopeIds.remove(configScopeId)
      : unavailableConfigScopeIds.add(configScopeId);
    if (changed) {
      for (var listener : listeners) {
        listener.onHotspotsAvailabilityChanged(configScopeId, available);
      }
    }
  }

  public void addListener(Listener listener) {
    listeners.add(listener);
  }

  public void removeListener(Listener listener) {
    listeners.remove(listener);
  }
}
