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

import java.io.File;
import java.net.URL;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.eclipse.core.runtime.FileLocator;
import org.eclipse.jdt.annotation.Nullable;
import org.sonarlint.eclipse.core.SonarLintLogger;
import org.sonarlint.eclipse.core.internal.SonarLintCorePlugin;

import static java.util.stream.Collectors.toList;

public class PluginPathHelper {

  public static List<Path> getEmbeddedPluginPaths() {
    var pluginEntriesEnum = SonarLintCorePlugin.getInstance().getBundle().findEntries("/plugins", "*.jar", false);
    if (pluginEntriesEnum == null) {
      return List.of();
    }
    return Collections.list(pluginEntriesEnum).stream()
      .map(PluginPathHelper::toPath)
      .filter(Objects::nonNull)
      .collect(toList());
  }

  @Nullable
  public static Path toPath(URL bundleEntry) {
    try {
      var localURL = FileLocator.toFileURL(bundleEntry);
      SonarLintLogger.get().debug("Plugin extracted to " + localURL);
      return new File(localURL.getFile()).toPath();
    } catch (Exception e) {
      SonarLintLogger.get().error("Unable to load plugin " + bundleEntry, e);
      return null;
    }
  }

}
