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
package org.sonarlint.eclipse.ui.internal.popup;

import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Composite;
import org.sonarlint.eclipse.core.internal.preferences.SonarLintGlobalConfiguration;
import org.sonarlint.eclipse.ui.internal.SonarLintImages;
import org.sonarlint.eclipse.ui.internal.util.BrowserUtils;

/** Popup indicating that a connected SonarQube Server still has Security Hotspots that need to be migrated */
public class HotspotsMigrationPopup extends AbstractSonarLintPopup {
  private final String doNotShowAgainId;
  private final String message;
  private final String docsUrl;

  public HotspotsMigrationPopup(String doNotShowAgainId, String message, String docsUrl) {
    this.doNotShowAgainId = doNotShowAgainId;
    this.message = message;
    this.docsUrl = docsUrl;
  }

  @Override
  protected String getMessage() {
    return message;
  }

  @Override
  protected void createContentArea(Composite composite) {
    super.createContentArea(composite);

    addLink("Learn more", e -> BrowserUtils.openExternalBrowser(docsUrl, getShell().getDisplay()));

    addLink("Don't show again", e -> {
      SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(doNotShowAgainId);
      close();
    });
  }

  @Override
  protected String getPopupShellTitle() {
    return "SonarQube Server - Security Hotspots migration";
  }

  @Override
  protected Image getPopupShellImage(int maximumHeight) {
    return SonarLintImages.SONARQUBE_SERVER_ICON_IMG;
  }
}
