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

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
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
 * Enable unions them into the global selection. Choosing Don't ask again, or closing this notification, remembers
 * the languages so they are not asked again.
 */
public class EnableLanguagesPopup extends AbstractSonarLintPopup {

  private static final Object PENDING_LOCK = new Object();
  private static final EnumMap<SonarLintLanguage, QueuedLanguage> PENDING = new EnumMap<>(SonarLintLanguage.class);
  private static boolean popupOpen;

  private final List<QueuedLanguage> queued;
  private boolean accepted;
  private boolean closedByUser;

  private EnableLanguagesPopup(List<QueuedLanguage> queued) {
    this.queued = List.copyOf(queued);
  }

  public static void display(Collection<SonarLintLanguage> languages, LanguageEnablementTrigger trigger, @Nullable String projectName) {
    var snapshot = takeSnapshot(languages, trigger, projectName);
    if (snapshot == null) {
      return;
    }
    PopupUtils.scheduleAsyncDisplay(EnableLanguagesPopup.class, () -> openSnapshot(snapshot));
  }

  @Nullable
  private static List<QueuedLanguage> takeSnapshot(Collection<SonarLintLanguage> languages, @Nullable LanguageEnablementTrigger trigger,
    @Nullable String projectName) {
    synchronized (PENDING_LOCK) {
      if (trigger != null) {
        for (var language : languages) {
          // Keep the project and trigger that first detected this language.
          PENDING.putIfAbsent(language, new QueuedLanguage(language, trigger, projectName));
        }
      }
      if (popupOpen || PENDING.isEmpty()) {
        return null;
      }
      popupOpen = true;
      var snapshot = List.copyOf(PENDING.values());
      PENDING.clear();
      return snapshot;
    }
  }

  private static void showQueued() {
    var snapshot = takeSnapshot(List.of(), null, null);
    if (snapshot == null) {
      return;
    }
    PopupUtils.scheduleAsyncDisplay(EnableLanguagesPopup.class, () -> openSnapshot(snapshot));
  }

  private static void openSnapshot(List<QueuedLanguage> snapshot) {
    // Filter again at show time: a language queued while a popup was open may have been enabled or dismissed since.
    var visible = snapshot.stream()
      .filter(queued -> !LanguageEnablementPreferences.isDismissed(queued.language))
      .filter(queued -> !LanguageEnablementPreferences.isEnabled(queued.language))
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
    var groups = groups();
    if (groups.size() == 1) {
      var group = groups.get(0);
      return message(group.languages, group.trigger, group.projectName);
    }
    var text = new StringBuilder();
    for (var group : groups) {
      if (text.length() > 0) {
        text.append(' ');
      }
      text.append(situation(group.languages, group.trigger, group.projectName));
    }
    text.append(languages().size() > 1
      ? " Analysis is turned off for these languages."
      : " Analysis is turned off for this language.");
    return text.toString();
  }

  private List<Group> groups() {
    var groups = new LinkedHashMap<String, Group>();
    for (var item : queued) {
      var key = item.trigger.name() + '\0' + (item.projectName == null ? "" : item.projectName);
      var group = groups.get(key);
      if (group == null) {
        group = new Group(item.trigger, item.projectName);
        groups.put(key, group);
      }
      group.languages.add(item.language);
    }
    return List.copyOf(groups.values());
  }

  private static String message(List<SonarLintLanguage> languages, LanguageEnablementTrigger trigger, @Nullable String projectName) {
    var analysis = languages.size() > 1
      ? " Analysis is turned off for these languages."
      : " Analysis is turned off for this language.";
    return situation(languages, trigger, projectName) + analysis;
  }

  private static String situation(List<SonarLintLanguage> languages, LanguageEnablementTrigger trigger, @Nullable String projectName) {
    var list = languageList(languages);
    var plural = languages.size() > 1;
    if (trigger == LanguageEnablementTrigger.FILE_OPENED) {
      var where = projectName == null ? "" : " in " + projectName;
      return plural
        ? "You opened " + list + " files" + where + "."
        : "You opened a " + list + " file" + where + ".";
    }
    var project = projectName == null ? "This project" : projectName;
    return project + " contains " + list + " files.";
  }

  private static String languageList(List<SonarLintLanguage> languages) {
    var labels = languages.stream().map(LanguageEnablementPreferences::label).collect(Collectors.toList());
    if (labels.size() == 1) {
      return labels.get(0);
    }
    if (labels.size() == 2) {
      return labels.get(0) + " and " + labels.get(1);
    }
    return String.join(", ", labels.subList(0, labels.size() - 1)) + ", and " + labels.get(labels.size() - 1);
  }

  private List<SonarLintLanguage> languages() {
    var languages = new ArrayList<SonarLintLanguage>(queued.size());
    for (var item : queued) {
      languages.add(item.language);
    }
    return languages;
  }

  @Override
  protected void createContentArea(Composite composite) {
    super.createContentArea(composite);

    addLink("Enable", e -> {
      accepted = true;
      LanguageEnablementPreferences.enable(languages());
      SonarLintBackendService.get().applyEnabledLanguages();
      close();
    });
    addLink("Don't ask again", e -> close());

    composite.getShell().addDisposeListener(e -> {
      PopupUtils.removeCurrentlyDisplayedPopup(getClass());
      if (!accepted && closedByUser) {
        LanguageEnablementPreferences.dismiss(languages());
      }
      synchronized (PENDING_LOCK) {
        popupOpen = false;
      }
      showQueued();
    });
  }

  @Override
  public boolean close() {
    // The workbench disposes this shell when Eclipse exits without calling close(). Only a user choice reaches here.
    closedByUser = true;
    return super.close();
  }

  @Override
  protected String getPopupShellTitle() {
    return "SonarQube for Eclipse - Enable " + (queued.size() > 1 ? "languages" : "language");
  }

  @Override
  protected Image getPopupShellImage(int maximumHeight) {
    return SonarLintImages.BALLOON_IMG;
  }

  private static final class QueuedLanguage {
    private final SonarLintLanguage language;
    private final LanguageEnablementTrigger trigger;
    @Nullable
    private final String projectName;

    private QueuedLanguage(SonarLintLanguage language, LanguageEnablementTrigger trigger, @Nullable String projectName) {
      this.language = language;
      this.trigger = trigger;
      this.projectName = projectName;
    }
  }

  private static final class Group {
    private final LanguageEnablementTrigger trigger;
    @Nullable
    private final String projectName;
    private final List<SonarLintLanguage> languages = new ArrayList<>();

    private Group(LanguageEnablementTrigger trigger, @Nullable String projectName) {
      this.trigger = trigger;
      this.projectName = projectName;
    }
  }
}
