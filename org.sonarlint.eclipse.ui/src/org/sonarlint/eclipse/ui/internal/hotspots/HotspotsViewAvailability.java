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
package org.sonarlint.eclipse.ui.internal.hotspots;

import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.PlatformUI;
import org.sonarlint.eclipse.core.internal.SonarLintCorePlugin;
import org.sonarlint.eclipse.core.internal.backend.ConfigScopeSynchronizer;
import org.sonarlint.eclipse.core.internal.backend.HotspotsAvailability;
import org.sonarlint.eclipse.core.internal.utils.SonarLintUtils;
import org.sonarlint.eclipse.core.resource.ISonarLintProject;

/**
 * The Security Hotspots view is not tied to a project: it is offered while at least one open project can have
 * Security Hotspots, and closed once none can.
 */
public class HotspotsViewAvailability implements HotspotsAvailability.Listener {

  public static boolean isAvailable() {
    var availability = SonarLintCorePlugin.getHotspotsAvailability();
    return SonarLintUtils.allProjects().stream()
      .filter(ISonarLintProject::isOpen)
      .map(ConfigScopeSynchronizer::getConfigScopeId)
      .anyMatch(availability::isAvailable);
  }

  @Override
  public void onHotspotsAvailabilityChanged(String configScopeId, boolean available) {
    if (available) {
      return;
    }
    var display = Display.getDefault();
    if (display.isDisposed()) {
      return;
    }
    display.asyncExec(HotspotsViewAvailability::closeViewIfUnavailable);
  }

  private static void closeViewIfUnavailable() {
    if (isAvailable()) {
      return;
    }
    for (var window : PlatformUI.getWorkbench().getWorkbenchWindows()) {
      for (var page : window.getPages()) {
        var viewReference = page.findViewReference(HotspotsView.ID);
        if (viewReference != null) {
          page.hideView(viewReference);
        }
      }
    }
  }
}
