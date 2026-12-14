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
import org.eclipse.ui.dialogs.PreferencesUtil;
import org.sonarlint.eclipse.core.analysis.SonarLintLanguage;
import org.sonarlint.eclipse.core.internal.backend.SonarLintBackendService;
import org.sonarlint.eclipse.core.internal.preferences.LanguageEnablementPreferences;
import org.sonarlint.eclipse.ui.internal.SonarLintImages;
import org.sonarlint.eclipse.ui.internal.preferences.LanguagesPreferencePage;
import org.sonarlint.eclipse.ui.internal.util.PopupUtils;

/**
 * One notification listing languages the backend asked the user to enable.
 * Enable unions them into the global selection. Choosing Don't ask again, or closing this notification, remembers
 * the languages so they are not asked again.
 */
public class EnableLanguagesPopup extends AbstractSonarLintPopup {

  private static final Object PENDING_LOCK = new Object();
  private static final EnumSet<SonarLintLanguage> PENDING = EnumSet.noneOf(SonarLintLanguage.class);
  private static boolean popupOpen;

  private final List<SonarLintLanguage> queued;
  private boolean accepted;

  private EnableLanguagesPopup(List<SonarLintLanguage> queued) {
    this.queued = List.copyOf(queued);
  }

  public static void display(Collection<SonarLintLanguage> languages) {
    queueAndShow(languages);
  }

  private static void showQueued() {
    queueAndShow(List.of());
  }

  /** Queues the languages, if any, and opens the popup for everything queued unless one is already open. */
  private static void queueAndShow(Collection<SonarLintLanguage> languages) {
    var snapshot = takeSnapshot(languages);
    if (snapshot == null) {
      return;
    }
    PopupUtils.scheduleAsyncDisplay(EnableLanguagesPopup.class, () -> openSnapshot(snapshot));
  }

  @Nullable
  private static List<SonarLintLanguage> takeSnapshot(Collection<SonarLintLanguage> languages) {
    synchronized (PENDING_LOCK) {
      PENDING.addAll(languages);
      if (popupOpen || PENDING.isEmpty()) {
        return null;
      }
      popupOpen = true;
      var snapshot = List.copyOf(PENDING);
      PENDING.clear();
      return snapshot;
    }
  }

  private static void openSnapshot(List<SonarLintLanguage> snapshot) {
    // Filter again at show time: a language queued while a popup was open may have been enabled or dismissed since.
    var visible = snapshot.stream()
      .filter(LanguageEnablementPreferences::isSuggestible)
      .collect(Collectors.toList());
    if (visible.isEmpty()) {
      PopupUtils.removeCurrentlyDisplayedPopup(EnableLanguagesPopup.class);
      synchronized (PENDING_LOCK) {
        popupOpen = false;
      }
      showQueued();
      return;
    }
    var popup = new EnableLanguagesPopup(visible);
    popup.setFadingEnabled(false);
    popup.setDelayClose(0L);
    popup.open();
  }

  @Override
  protected String getMessage() {
    var detected = languageList(queued);
    var languageWord = queued.size() == 1 ? "this language" : "these languages";
    return "We detected the usage of " + detected + ". Would you like to enable " + languageWord + " for analysis?";
  }

  private static String languageList(List<SonarLintLanguage> languages) {
    var labels = languages.stream().map(LanguageEnablementPreferences::label).sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.toList());
    if (labels.size() == 1) {
      return labels.get(0);
    }
    return String.join(", ", labels.subList(0, labels.size() - 1)) + " and " + labels.get(labels.size() - 1);
  }

  @Override
  protected void createContentArea(Composite composite) {
    super.createContentArea(composite);

    addLink("Enable", e -> {
      accepted = true;
      LanguageEnablementPreferences.enable(queued);
      SonarLintBackendService.get().applyEnabledLanguages();
      close();
    });
    addLink("Manage languages", e -> {
      accepted = true;
      PreferencesUtil.createPreferenceDialogOn(getParentShell(), LanguagesPreferencePage.ID, null, null).open();
      close();
    });
    addLink("Don't ask again", e -> close());

    composite.getShell().addDisposeListener(e -> {
      PopupUtils.removeCurrentlyDisplayedPopup(getClass());
      synchronized (PENDING_LOCK) {
        popupOpen = false;
      }
      showQueued();
    });
  }

  @Override
  public boolean close() {
    // The workbench disposes this shell when Eclipse exits without calling close(). Only a user choice reaches here.
    if (!accepted) {
      LanguageEnablementPreferences.dismiss(queued);
    }
    return super.close();
  }

  @Override
  protected String getPopupShellTitle() {
    return "SonarQube for Eclipse - " + (queued.size() > 1 ? "languages" : "language") + " detected";
  }

  @Override
  protected Image getPopupShellImage(int maximumHeight) {
    return SonarLintImages.BALLOON_IMG;
  }
}
