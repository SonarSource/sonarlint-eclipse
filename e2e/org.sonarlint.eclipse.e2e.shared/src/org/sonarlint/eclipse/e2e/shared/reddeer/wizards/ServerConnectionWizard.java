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
package org.sonarlint.eclipse.e2e.shared.reddeer.wizards;

import org.eclipse.reddeer.common.wait.WaitUntil;
import org.eclipse.reddeer.core.condition.WidgetIsFound;
import org.eclipse.reddeer.core.reference.ReferencedComposite;
import org.eclipse.reddeer.eclipse.selectionwizard.NewMenuWizard;
import org.eclipse.reddeer.jface.wizard.WizardPage;
import org.eclipse.reddeer.swt.impl.button.CheckBox;
import org.eclipse.reddeer.swt.impl.button.RadioButton;
import org.eclipse.reddeer.swt.impl.label.DefaultLabel;
import org.eclipse.reddeer.swt.impl.table.DefaultTable;
import org.eclipse.reddeer.swt.impl.text.DefaultText;
import org.eclipse.swt.widgets.Table;
import org.sonarlint.eclipse.e2e.shared.reddeer.conditions.OrganizationsAreFetched;

public class ServerConnectionWizard extends NewMenuWizard {
  public ServerConnectionWizard() {
    super("Connect to SonarQube (Server, Cloud)", "SonarQube", "New SonarQube (Server, Cloud) Connection");
  }

  public static class ServerTypePage extends WizardPage {

    public ServerTypePage(ReferencedComposite referencedComposite) {
      super(referencedComposite);
    }

    public void selectSonarCloud() {
      new RadioButton(this).click();
    }

    public void selectSonarQube() {
      getSonarQubeRB().click();
    }

    public void selectSonarQubeCloudEuRegion() {
      getSonarQubeCloudEuRegionRB().click();
    }

    public void selectSonarQubeCloudUsRegion() {
      getSonarQubeCloudUsRegionRB().click();
    }

    public void selectSonarQubeCloudAuRegion() {
      getSonarQubeCloudAuRegionRB().click();
    }

    public boolean isSonarQubeSelected() {
      return getSonarQubeRB().isSelected();
    }

    public boolean isSonarQubeCloudEuRegionEnabled() {
      return getSonarQubeCloudEuRegionRB().isEnabled();
    }

    public boolean isSonarQubeCloudEuRegionSelected() {
      return getSonarQubeCloudEuRegionRB().isSelected();
    }

    public boolean isSonarQubeCloudUsRegionEnabled() {
      return getSonarQubeCloudUsRegionRB().isEnabled();
    }

    public boolean isSonarQubeCloudAuRegionSelected() {
      return getSonarQubeCloudAuRegionRB().isSelected();
    }

    public boolean isSonarQubeCloudAuRegionEnabled() {
      return getSonarQubeCloudAuRegionRB().isEnabled();
    }

    private RadioButton getSonarQubeRB() {
      return new RadioButton(this, 1);
    }

    private RadioButton getSonarQubeCloudEuRegionRB() {
      return new RadioButton(this, 2);
    }

    private RadioButton getSonarQubeCloudUsRegionRB() {
      return new RadioButton(this, 3);
    }

    private RadioButton getSonarQubeCloudAuRegionRB() {
      return new RadioButton(this, 4);
    }
  }

  public static class ServerUrlPage extends WizardPage {

    public ServerUrlPage(ReferencedComposite referencedComposite) {
      super(referencedComposite);
    }

    public void setUrl(String url) {
      new DefaultText(this).setText(url);
    }

    public String getUrl() {
      return new DefaultText(this).getText();
    }
  }

  public static class AuthenticationPage extends WizardPage {
    public AuthenticationPage(ReferencedComposite referencedComposite) {
      super(referencedComposite);
    }

    public void setToken(String token) {
      new DefaultText(this).setText(token);
    }

    public String getDeprecationMessage() {
      return new DefaultLabel(this, 2).getText();
    }
  }

  public static class OrganizationsPage extends WizardPage {

    public OrganizationsPage(ReferencedComposite referencedComposite) {
      super(referencedComposite);
    }

    public void waitForOrganizationsToBeFetched() {
      new WaitUntil(new OrganizationsAreFetched(this));
    }

    public String getOrganization() {
      return new DefaultText(this).getText();
    }

    public void typeOrganizationAndSelectFirst(String organizationName) {
      new DefaultText(this).setText(organizationName);

      new WaitUntil(new WidgetIsFound(Table.class));
      new DefaultTable(this).getItem(0).select();
    }

    public void setOrganization(String organizationName) {
      new DefaultText(this).setText(organizationName);
    }
  }

  public static class ConnectionNamePage extends WizardPage {

    public ConnectionNamePage(ReferencedComposite referencedComposite) {
      super(referencedComposite);
    }

    public void setConnectionName(String connectionName) {
      new DefaultText(this).setText(connectionName);
    }

    public String getConnectionName() {
      return new DefaultText(this).getText();
    }
  }

  public static class NotificationsPage extends WizardPage {

    public NotificationsPage(ReferencedComposite referencedComposite) {
      super(referencedComposite);
    }

    public boolean areNotificationsEnabled() {
      return new CheckBox(this).isChecked();
    }
  }

}
