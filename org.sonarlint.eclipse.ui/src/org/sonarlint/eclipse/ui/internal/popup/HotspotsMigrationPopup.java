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

import java.util.HashSet;
import java.util.Set;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.sonarlint.eclipse.core.internal.preferences.SonarLintGlobalConfiguration;
import org.sonarlint.eclipse.ui.internal.SonarLintImages;
import org.sonarlint.eclipse.ui.internal.util.BrowserUtils;

/** Popup indicating that a connected SonarQube Server still has Security Hotspots that need to be migrated */
public class HotspotsMigrationPopup extends AbstractSonarLintPopup {
  /** Only accessed from the UI thread: the IDs of the popups that are currently open, so that the same message is not stacked */
  private static final Set<String> DISPLAYED_IDS = new HashSet<>();

  private final String doNotShowAgainId;
  private final String message;
  private final String docsUrl;

  private HotspotsMigrationPopup(String doNotShowAgainId, String message, String docsUrl) {
    this.doNotShowAgainId = doNotShowAgainId;
    this.message = message;
    this.docsUrl = docsUrl;
  }

  /** Does not block the caller: the popup is opened on the UI thread, unless it was dismissed meanwhile or is already open */
  public static void displayIfNotDismissed(String doNotShowAgainId, String message, String docsUrl) {
    var display = Display.getDefault();
    if (display == null || display.isDisposed()) {
      return;
    }
    display.asyncExec(() -> {
      if (SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(doNotShowAgainId) || !DISPLAYED_IDS.add(doNotShowAgainId)) {
        return;
      }
      try {
        var popup = new HotspotsMigrationPopup(doNotShowAgainId, message, docsUrl);
        popup.setFadingEnabled(false);
        popup.setDelayClose(0L);
        popup.open();
      } catch (RuntimeException e) {
        DISPLAYED_IDS.remove(doNotShowAgainId);
        throw e;
      }
    });
  }

  @Override
  public boolean close() {
    DISPLAYED_IDS.remove(doNotShowAgainId);
    return super.close();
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
