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
package org.sonarlint.eclipse.core.internal.preferences;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.eclipse.jdt.annotation.Nullable;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.PluginStatusDto;

/**
 * Fan-out for {@code didChangePluginStatuses}. The preference page listens while it is open.
 */
public final class EnabledLanguagesEvents {

  public interface Listener {
    void onStatusesChanged(@Nullable String configScopeId, List<PluginStatusDto> statuses);
  }

  private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

  private EnabledLanguagesEvents() {
  }

  public static void addListener(Listener listener) {
    LISTENERS.add(listener);
  }

  public static void removeListener(Listener listener) {
    LISTENERS.remove(listener);
  }

  public static void publish(@Nullable String configScopeId, List<PluginStatusDto> statuses) {
    for (var listener : LISTENERS) {
      listener.onStatusesChanged(configScopeId, statuses);
    }
  }
}
