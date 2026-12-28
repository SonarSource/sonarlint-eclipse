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
package org.sonarlint.eclipse.e2e.shared.reddeer.conditions;

import org.eclipse.reddeer.common.condition.AbstractWaitCondition;
import org.eclipse.reddeer.jface.dialogs.TitleAreaDialog;

public class DialogMessageIsExpected extends AbstractWaitCondition {

  private final TitleAreaDialog dialog;
  private final String expectedMessage;

  public DialogMessageIsExpected(TitleAreaDialog dialog, String expectedMessage) {
    this.dialog = dialog;
    this.expectedMessage = expectedMessage;
  }

  @Override
  public boolean test() {
    String message;
    try {
      message = dialog.getMessage();
    } catch (StringIndexOutOfBoundsException e) {
      // Workaround for https://github.com/eclipse/reddeer/issues/2165
      message = "";
    }
    return message.equals(expectedMessage);
  }

}
