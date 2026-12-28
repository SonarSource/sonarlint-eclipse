/*
 * SonarLint for Eclipse E2E tests
 * Copyright (C) 2009-2025 SonarSource Sàrl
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
package org.sonarlint.eclipse.e2e.shared.reddeer.dialogs;

import org.eclipse.reddeer.swt.impl.shell.DefaultShell;

public class ConfirmConnectionCreationDialog extends DefaultShell {
  private final boolean isSonarCloud;

  public ConfirmConnectionCreationDialog(Boolean isSonarCloud) {
    super(isSonarCloud
      ? "Do you trust this SonarQube Cloud organization?"
      : "Do you trust this SonarQube Server instance?");
    this.isSonarCloud = isSonarCloud;
  }

  public void trust() {
    new TrustButton(this, isSonarCloud).click();
  }

  public void donottrust() {
    new DoNotTrustButton(this).click();
  }

}
