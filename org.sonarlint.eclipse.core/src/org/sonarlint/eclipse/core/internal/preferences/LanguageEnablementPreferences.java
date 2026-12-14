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
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.DefaultScope;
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
 * The preference is absent until the user changes it. Absence enables only the {@link #defaultEnabledLanguages() default
 * languages}, so the backend downloads just the analyzers this IDE needs out of the box. A selection equal to the default
 * is not stored while the user has never customized it, so it keeps following the default when JDT or CDT is installed or removed.
 * Once the user has chosen a selection it stays stored, even when it later equals the default.
 * Connected-only languages are not stored. An empty value means the user turned every standalone language off.
 * Values are {@link SonarLintLanguage} enum names.
 * Dismissed enablement suggestions are stored the same way and are not asked again.
 */
public final class LanguageEnablementPreferences {

  public static final String PREF_ENABLED_LANGUAGES = "enabledLanguages";
  public static final String PREF_DISMISSED_LANGUAGE_SUGGESTIONS = "dismissedLanguageSuggestions";

  /** Default candidates. Java, C and C++ are kept only when the JDT or CDT configurator provides them. JSP is not a default. */
  private static final Set<SonarLintLanguage> DEFAULT_LANGUAGE_CANDIDATES = EnumSet.of(SonarLintLanguage.SECRETS, SonarLintLanguage.JAVA,
    SonarLintLanguage.C, SonarLintLanguage.CPP);

  private LanguageEnablementPreferences() {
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
    return effectiveEnabledLanguages().contains(language);
  }

  /**
   * Languages enabled until the user customizes the selection: Secrets, plus Java when JDT is installed and C/C++ when
   * CDT is installed. Never every standalone language, so only the analyzers needed are downloaded.
   * A product or plugin customization of {@code org.sonarlint.eclipse.ui/enabledLanguages} replaces this default.
   */
  public static Set<SonarLintLanguage> defaultEnabledLanguages() {
    var standalone = SonarLintUtils.getStandaloneEnabledLanguages();
    var customized = DefaultScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).get(PREF_ENABLED_LANGUAGES, null);
    if (customized != null) {
      var languages = parse(customized);
      languages.retainAll(standalone);
      return Set.copyOf(languages);
    }
    return defaultEnabledLanguages(standalone);
  }

  /** Default for the given standalone catalog, ignoring any plugin customization. Public for tests in another bundle. */
  public static Set<SonarLintLanguage> defaultEnabledLanguages(Set<SonarLintLanguage> standaloneLanguages) {
    var defaults = EnumSet.copyOf(DEFAULT_LANGUAGE_CANDIDATES);
    defaults.retainAll(standaloneLanguages);
    return Set.copyOf(defaults);
  }

  /**
   * Languages checked on the preferences page. A missing preference means the {@link #defaultEnabledLanguages() default}.
   */
  public static Set<SonarLintLanguage> effectiveEnabledLanguages() {
    var persisted = getPersistedEnabledLanguages();
    if (persisted == null) {
      return defaultEnabledLanguages();
    }
    var enabled = EnumSet.noneOf(SonarLintLanguage.class);
    enabled.addAll(persisted);
    enabled.retainAll(SonarLintUtils.getStandaloneEnabledLanguages());
    return Set.copyOf(enabled);
  }

  /**
   * Selection passed to the backend. Always explicit: the backend enables every supported language for {@code null},
   * which is never what this IDE wants. An empty set disables every language.
   */
  public static Set<Language> enabledRpcLanguages() {
    return toRpc(effectiveEnabledLanguages());
  }

  /**
   * Stores the standalone languages in {@code checked}. Connected-only languages are dropped. Nothing is written when the
   * selection equals the current one, so an absent preference stays absent and keeps following the default. Otherwise the list
   * is stored, even when it equals the default, and never goes back to absent.
   */
  public static void saveSelection(Set<SonarLintLanguage> checked) {
    var standalone = SonarLintUtils.getStandaloneEnabledLanguages();
    var stored = EnumSet.noneOf(SonarLintLanguage.class);
    stored.addAll(checked);
    stored.retainAll(standalone);
    if (stored.equals(effectiveEnabledLanguages())) {
      return;
    }
    storeEnabled(stored);
  }

  /** Adds languages to the current selection, which is the default when the user has not customized it. */
  public static void enable(Collection<SonarLintLanguage> languages) {
    var next = EnumSet.noneOf(SonarLintLanguage.class);
    next.addAll(effectiveEnabledLanguages());
    next.addAll(languages);
    saveSelection(next);
  }

  /** Whether enabling the language can be suggested: standalone, not enabled yet, and not dismissed by the user. */
  public static boolean isSuggestible(SonarLintLanguage language) {
    return SonarLintUtils.getStandaloneEnabledLanguages().contains(language) && !isEnabled(language) && !isDismissed(language);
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

  private static void storeEnabled(Set<SonarLintLanguage> languages) {
    var node = preferences();
    if (languages.isEmpty()) {
      node.put(PREF_ENABLED_LANGUAGES, "");
    } else {
      node.put(PREF_ENABLED_LANGUAGES, join(languages));
    }
    flush(node, PREF_ENABLED_LANGUAGES);
  }

  private static String join(Collection<SonarLintLanguage> languages) {
    return languages.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
  }

  /** Converts to the RPC catalog. A language the backend does not know is left out. */
  public static Set<Language> toRpc(Collection<SonarLintLanguage> languages) {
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
