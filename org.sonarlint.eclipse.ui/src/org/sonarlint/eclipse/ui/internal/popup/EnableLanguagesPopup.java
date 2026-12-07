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

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;
import org.eclipse.jdt.annotation.Nullable;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Composite;
import org.sonarlint.eclipse.core.analysis.SonarLintLanguage;
import org.sonarlint.eclipse.core.internal.backend.SonarLintBackendService;
import org.sonarlint.eclipse.core.internal.preferences.LanguageEnablementPreferences;
import org.sonarlint.eclipse.ui.internal.SonarLintImages;
import org.sonarlint.eclipse.ui.internal.util.PopupUtils;
import org.sonarsource.sonarlint.core.rpc.protocol.client.language.LanguageEnablementTrigger;

/**
 * One notification listing languages the backend asked the user to enable.
 * Enable unions them into the global selection. Closing the notification remembers them so they are not asked again.
 */
public class EnableLanguagesPopup extends AbstractSonarLintPopup {

  private static final Object PENDING_LOCK = new Object();
  private static final EnumSet<SonarLintLanguage> PENDING = EnumSet.noneOf(SonarLintLanguage.class);
  private static boolean popupOpen;
  @Nullable
  private static LanguageEnablementTrigger pendingTrigger;
  @Nullable
  private static String pendingProjectName;

  private final List<SonarLintLanguage> languages;
  private final LanguageEnablementTrigger trigger;
  @Nullable
  private final String projectName;
  private boolean accepted;

  public EnableLanguagesPopup(List<SonarLintLanguage> languages, LanguageEnablementTrigger trigger, @Nullable String projectName) {
    this.languages = List.copyOf(languages);
    this.trigger = trigger;
    this.projectName = projectName;
  }

  public static void display(Collection<SonarLintLanguage> languages, LanguageEnablementTrigger trigger, @Nullable String projectName) {
    List<SonarLintLanguage> snapshot;
    LanguageEnablementTrigger snapshotTrigger;
    String snapshotProject;
    synchronized (PENDING_LOCK) {
      PENDING.addAll(languages);
      if (!languages.isEmpty()) {
        pendingTrigger = trigger;
        pendingProjectName = projectName;
      }
      var triggerToShow = pendingTrigger;
      if (popupOpen || PENDING.isEmpty() || triggerToShow == null) {
        return;
      }
      popupOpen = true;
      snapshot = List.copyOf(PENDING);
      snapshotTrigger = triggerToShow;
      snapshotProject = pendingProjectName;
      PENDING.clear();
    }
    var toShow = snapshot;
    var toTrigger = snapshotTrigger;
    var toProject = snapshotProject;
    PopupUtils.scheduleAsyncDisplay(EnableLanguagesPopup.class, () -> {
      var popup = new EnableLanguagesPopup(toShow, toTrigger, toProject);
      popup.setFadingEnabled(false);
      popup.setDelayClose(0L);
      popup.open();
    });
  }

  @Override
  protected String getMessage() {
    var list = languageList();
    var plural = languages.size() > 1;
    if (trigger == LanguageEnablementTrigger.FILE_OPENED) {
      var where = projectName == null ? "" : " in " + projectName;
      return plural
        ? "You opened " + list + " files" + where + ". Analysis is turned off for these languages."
        : "You opened a " + list + " file" + where + ". Analysis is turned off for this language.";
    }
    var project = projectName == null ? "This project" : projectName;
    return plural
      ? project + " contains " + list + " files. Analysis is turned off for these languages."
      : project + " contains " + list + " files. Analysis is turned off for this language.";
  }

  private String languageList() {
    var labels = languages.stream().map(LanguageEnablementPreferences::label).collect(Collectors.toList());
    if (labels.size() == 1) {
      return labels.get(0);
    }
    if (labels.size() == 2) {
      return labels.get(0) + " and " + labels.get(1);
    }
    return String.join(", ", labels.subList(0, labels.size() - 1)) + ", and " + labels.get(labels.size() - 1);
  }

  @Override
  protected void createContentArea(Composite composite) {
    super.createContentArea(composite);

    addLink("Enable", e -> {
      accepted = true;
      LanguageEnablementPreferences.enable(languages);
      SonarLintBackendService.get().applyEnabledLanguages();
      close();
    });
    addLink("Don't ask again", e -> close());

    composite.getShell().addDisposeListener(e -> {
      PopupUtils.removeCurrentlyDisplayedPopup(getClass());
      if (!accepted) {
        LanguageEnablementPreferences.dismiss(languages);
      }
      synchronized (PENDING_LOCK) {
        popupOpen = false;
      }
      display(List.of(), trigger, projectName);
    });
  }

  @Override
  protected String getPopupShellTitle() {
    return "SonarQube for Eclipse - Enable " + (languages.size() > 1 ? "languages" : "language");
  }

  @Override
  protected Image getPopupShellImage(int maximumHeight) {
    return SonarLintImages.BALLOON_IMG;
  }
}
