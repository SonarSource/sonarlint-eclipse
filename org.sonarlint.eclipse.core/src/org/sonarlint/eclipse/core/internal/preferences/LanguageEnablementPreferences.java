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
package org.sonarlint.eclipse.core.internal.preferences;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.jdt.annotation.Nullable;
import org.osgi.service.prefs.BackingStoreException;
import org.sonarlint.eclipse.core.SonarLintLogger;
import org.sonarlint.eclipse.core.analysis.SonarLintLanguage;
import org.sonarlint.eclipse.core.internal.SonarLintCorePlugin;
import org.sonarlint.eclipse.core.internal.utils.SonarLintUtils;
import org.sonarsource.sonarlint.core.rpc.protocol.common.Language;

/**
 * Global language enablement, shared by every project.
 * <p>
 * The preference is absent until the user changes it. Absence enables every standalone language.
 * Connected-only languages are not stored. An empty value means the user turned every standalone language off.
 * Values are {@link SonarLintLanguage} enum names.
 * Dismissed enablement suggestions are stored the same way and are not asked again.
 */
public final class LanguageEnablementPreferences {

  public static final String PREF_ENABLED_LANGUAGES = "enabledLanguages";
  public static final String PREF_DISMISSED_LANGUAGE_SUGGESTIONS = "dismissedLanguageSuggestions";

  private LanguageEnablementPreferences() {
  }

  /**
   * Languages this IDE declares as supported: the standalone catalog plus languages that are only available once a
   * project is bound.
   */
  public static List<SonarLintLanguage> supportedLanguages() {
    return supportedLanguageSet().stream()
      .sorted(Comparator.comparing(LanguageEnablementPreferences::label))
      .collect(Collectors.toList());
  }

  public static String label(SonarLintLanguage language) {
    try {
      return org.sonarsource.sonarlint.core.client.utils.Language.valueOf(language.name()).getLabel();
    } catch (IllegalArgumentException e) {
      return language.name();
    }
  }

  /**
   * @return {@code null} when the user has never customized enablement, otherwise the stored selection (possibly empty)
   */
  @Nullable
  public static Set<SonarLintLanguage> getPersistedEnabledLanguages() {
    var raw = preferences().get(PREF_ENABLED_LANGUAGES, null);
    if (raw == null) {
      return null;
    }
    return Set.copyOf(parse(raw));
  }

  public static boolean isEnabled(SonarLintLanguage language) {
    if (!SonarLintUtils.getStandaloneEnabledLanguages().contains(language)) {
      return false;
    }
    var persisted = getPersistedEnabledLanguages();
    return persisted == null || persisted.contains(language);
  }

  /**
   * Languages checked on the preferences page. A missing preference means every standalone language.
   */
  public static Set<SonarLintLanguage> effectiveEnabledLanguages() {
    var persisted = getPersistedEnabledLanguages();
    if (persisted == null) {
      return Set.copyOf(SonarLintUtils.getStandaloneEnabledLanguages());
    }
    var enabled = EnumSet.noneOf(SonarLintLanguage.class);
    enabled.addAll(persisted);
    enabled.retainAll(SonarLintUtils.getStandaloneEnabledLanguages());
    return Set.copyOf(enabled);
  }

  /**
   * Selection passed to the backend. {@code null} enables every supported language. An empty set disables every language.
   */
  @Nullable
  public static Set<Language> persistedEnabledRpcLanguages() {
    var persisted = getPersistedEnabledLanguages();
    return persisted == null ? null : toRpc(persisted);
  }

  /**
   * Stores the standalone languages in {@code checked}. Connected-only languages are dropped. When the selection
   * covers every standalone language the preference is removed, restoring the default.
   */
  public static void saveSelection(Set<SonarLintLanguage> checked) {
    var standalone = SonarLintUtils.getStandaloneEnabledLanguages();
    var stored = EnumSet.noneOf(SonarLintLanguage.class);
    stored.addAll(checked);
    stored.retainAll(standalone);
    if (stored.containsAll(standalone)) {
      storeEnabled(null);
      return;
    }
    storeEnabled(stored);
  }

  /** Adds languages to an explicit selection. Does nothing when the user has not customized enablement. */
  public static void enable(Collection<SonarLintLanguage> languages) {
    var current = getPersistedEnabledLanguages();
    if (current == null) {
      return;
    }
    var next = EnumSet.noneOf(SonarLintLanguage.class);
    next.addAll(current);
    next.addAll(languages);
    saveSelection(next);
  }

  public static boolean isDismissed(SonarLintLanguage language) {
    return dismissedLanguages().contains(language);
  }

  public static void dismiss(Collection<SonarLintLanguage> languages) {
    if (languages.isEmpty()) {
      return;
    }
    var dismissed = EnumSet.noneOf(SonarLintLanguage.class);
    dismissed.addAll(dismissedLanguages());
    dismissed.addAll(languages);
    var node = preferences();
    node.put(PREF_DISMISSED_LANGUAGE_SUGGESTIONS, join(dismissed));
    flush(node, PREF_DISMISSED_LANGUAGE_SUGGESTIONS);
  }

  private static Set<SonarLintLanguage> supportedLanguageSet() {
    var languages = EnumSet.noneOf(SonarLintLanguage.class);
    languages.addAll(SonarLintUtils.getStandaloneEnabledLanguages());
    languages.addAll(SonarLintUtils.getConnectedEnabledLanguages());
    return languages;
  }

  private static Set<SonarLintLanguage> dismissedLanguages() {
    return parse(preferences().get(PREF_DISMISSED_LANGUAGE_SUGGESTIONS, ""));
  }

  private static Set<SonarLintLanguage> parse(String raw) {
    var languages = EnumSet.noneOf(SonarLintLanguage.class);
    for (var token : raw.split(",")) {
      var name = token.trim();
      if (name.isEmpty()) {
        continue;
      }
      try {
        languages.add(SonarLintLanguage.valueOf(name));
      } catch (IllegalArgumentException e) {
        // A language removed from the IDE catalog, or a value written by a newer version.
      }
    }
    return languages;
  }

  private static void storeEnabled(@Nullable Set<SonarLintLanguage> languages) {
    var node = preferences();
    if (languages == null) {
      node.remove(PREF_ENABLED_LANGUAGES);
    } else if (languages.isEmpty()) {
      node.put(PREF_ENABLED_LANGUAGES, "");
    } else {
      node.put(PREF_ENABLED_LANGUAGES, join(languages));
    }
    flush(node, PREF_ENABLED_LANGUAGES);
  }

  private static String join(Collection<SonarLintLanguage> languages) {
    return languages.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
  }

  private static Set<Language> toRpc(Collection<SonarLintLanguage> languages) {
    var rpcLanguages = EnumSet.noneOf(Language.class);
    for (var language : languages) {
      try {
        rpcLanguages.add(Language.valueOf(language.name()));
      } catch (IllegalArgumentException e) {
        // Not part of the RPC catalog.
      }
    }
    return Set.copyOf(rpcLanguages);
  }

  /** Application scope: one selection for every workspace, not one per project. */
  private static IEclipsePreferences preferences() {
    return ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
  }

  private static void flush(IEclipsePreferences node, String key) {
    try {
      node.flush();
    } catch (BackingStoreException e) {
      SonarLintLogger.get().error("Could not save language enablement preference: " + key, e);
    }
  }
}
