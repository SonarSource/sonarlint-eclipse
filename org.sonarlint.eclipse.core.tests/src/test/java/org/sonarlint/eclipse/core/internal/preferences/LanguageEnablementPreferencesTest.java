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

import java.util.EnumSet;
import java.util.Set;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.osgi.service.prefs.BackingStoreException;
import org.sonarlint.eclipse.core.analysis.SonarLintLanguage;
import org.sonarlint.eclipse.core.internal.SonarLintCorePlugin;
import org.sonarlint.eclipse.core.internal.utils.SonarLintUtils;
import org.sonarlint.eclipse.tests.common.SonarTestCase;
import org.sonarsource.sonarlint.core.rpc.protocol.common.Language;

import static org.assertj.core.api.Assertions.assertThat;

public class LanguageEnablementPreferencesTest extends SonarTestCase {

  @Before
  public void clean() throws BackingStoreException {
    var node = preferences();
    node.remove(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES);
    node.remove(LanguageEnablementPreferences.PREF_DISMISSED_LANGUAGE_SUGGESTIONS);
    node.flush();
    customization().remove(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES);
  }

  @After
  public void removeCustomization() {
    // The default scope is shared by every test class of this runtime.
    customization().remove(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES);
  }

  @Test
  public void absent_preference_enables_only_the_default_languages() {
    var defaults = LanguageEnablementPreferences.defaultEnabledLanguages();

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNull();
    assertThat(defaults).contains(SonarLintLanguage.SECRETS)
      .isSubsetOf(SonarLintLanguage.SECRETS, SonarLintLanguage.JAVA, SonarLintLanguage.C, SonarLintLanguage.CPP);
    assertThat(LanguageEnablementPreferences.effectiveEnabledLanguages()).isEqualTo(defaults);
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.SECRETS)).isTrue();
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.PYTHON)).isFalse();
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.JSP)).isFalse();
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.KOTLIN)).isFalse();
    assertThat(LanguageEnablementPreferences.enabledRpcLanguages())
      .isNotNull()
      .contains(Language.SECRETS)
      .doesNotContain(Language.PYTHON, Language.JS, Language.JSP);
  }

  @Test
  public void default_adds_java_with_jdt_and_c_cpp_with_cdt_but_never_jsp() {
    var base = EnumSet.of(SonarLintLanguage.PYTHON, SonarLintLanguage.JS, SonarLintLanguage.TS, SonarLintLanguage.HTML,
      SonarLintLanguage.CSS, SonarLintLanguage.PHP, SonarLintLanguage.XML, SonarLintLanguage.SECRETS);
    var withJdt = EnumSet.copyOf(base);
    withJdt.addAll(Set.of(SonarLintLanguage.JAVA, SonarLintLanguage.JSP));
    var withCdt = EnumSet.copyOf(base);
    withCdt.addAll(Set.of(SonarLintLanguage.C, SonarLintLanguage.CPP));
    var withBoth = EnumSet.copyOf(withJdt);
    withBoth.addAll(withCdt);

    assertThat(LanguageEnablementPreferences.defaultEnabledLanguages(base)).containsExactly(SonarLintLanguage.SECRETS);
    assertThat(LanguageEnablementPreferences.defaultEnabledLanguages(withJdt))
      .containsExactlyInAnyOrder(SonarLintLanguage.SECRETS, SonarLintLanguage.JAVA);
    assertThat(LanguageEnablementPreferences.defaultEnabledLanguages(withCdt))
      .containsExactlyInAnyOrder(SonarLintLanguage.SECRETS, SonarLintLanguage.C, SonarLintLanguage.CPP);
    assertThat(LanguageEnablementPreferences.defaultEnabledLanguages(withBoth))
      .containsExactlyInAnyOrder(SonarLintLanguage.SECRETS, SonarLintLanguage.JAVA, SonarLintLanguage.C, SonarLintLanguage.CPP);
  }

  @Test
  public void default_follows_the_installed_configurators() {
    var standalone = SonarLintUtils.getStandaloneEnabledLanguages();

    assertThat(LanguageEnablementPreferences.defaultEnabledLanguages().contains(SonarLintLanguage.JAVA))
      .isEqualTo(standalone.contains(SonarLintLanguage.JAVA));
    assertThat(LanguageEnablementPreferences.defaultEnabledLanguages().contains(SonarLintLanguage.CPP))
      .isEqualTo(standalone.contains(SonarLintLanguage.CPP));
  }

  @Test
  public void a_plugin_customization_replaces_the_default() {
    customization().put(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES, "PYTHON,KOTLIN");

    assertThat(LanguageEnablementPreferences.defaultEnabledLanguages()).containsExactly(SonarLintLanguage.PYTHON);
    assertThat(LanguageEnablementPreferences.effectiveEnabledLanguages()).containsExactly(SonarLintLanguage.PYTHON);
    assertThat(LanguageEnablementPreferences.enabledRpcLanguages()).containsExactly(Language.PYTHON);

    LanguageEnablementPreferences.saveSelection(Set.of(SonarLintLanguage.PYTHON));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNull();
  }

  @Test
  public void empty_preference_disables_every_language() {
    LanguageEnablementPreferences.saveSelection(Set.of());

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isEmpty();
    assertThat(preferences().get(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES, null)).isEmpty();
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.PYTHON)).isFalse();
    assertThat(LanguageEnablementPreferences.enabledRpcLanguages()).isEmpty();
  }

  @Test
  public void connected_only_languages_are_not_stored() {
    LanguageEnablementPreferences.saveSelection(Set.of(SonarLintLanguage.PYTHON, SonarLintLanguage.KOTLIN));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).containsExactly(SonarLintLanguage.PYTHON);
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.KOTLIN)).isFalse();
  }

  @Test
  public void selection_is_stored_as_enum_names() {
    LanguageEnablementPreferences.saveSelection(Set.of(SonarLintLanguage.XML, SonarLintLanguage.PYTHON));

    assertThat(preferences().get(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES, null)).isEqualTo("PYTHON,XML");
    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages())
      .containsExactlyInAnyOrder(SonarLintLanguage.PYTHON, SonarLintLanguage.XML);
    assertThat(LanguageEnablementPreferences.enabledRpcLanguages())
      .containsExactlyInAnyOrder(Language.PYTHON, Language.XML);
  }

  @Test
  public void checking_the_default_languages_after_a_customization_keeps_them_stored() {
    LanguageEnablementPreferences.saveSelection(Set.of(SonarLintLanguage.PYTHON));
    LanguageEnablementPreferences.saveSelection(LanguageEnablementPreferences.defaultEnabledLanguages());

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages())
      .containsExactlyInAnyOrderElementsOf(LanguageEnablementPreferences.defaultEnabledLanguages());
  }

  @Test
  public void saving_the_default_languages_without_a_customization_stores_nothing() {
    LanguageEnablementPreferences.saveSelection(LanguageEnablementPreferences.defaultEnabledLanguages());

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNull();
    assertThat(preferences().get(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES, null)).isNull();
  }

  @Test
  public void checking_every_supported_language_is_stored_explicitly() {
    LanguageEnablementPreferences.saveSelection(SonarLintUtils.getStandaloneEnabledLanguages());

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages())
      .containsExactlyInAnyOrderElementsOf(SonarLintUtils.getStandaloneEnabledLanguages());
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.PYTHON)).isTrue();
  }

  @Test
  public void enable_starts_from_the_default_selection() {
    LanguageEnablementPreferences.enable(Set.of(SonarLintLanguage.PYTHON));

    var expected = EnumSet.of(SonarLintLanguage.PYTHON);
    expected.addAll(LanguageEnablementPreferences.defaultEnabledLanguages());
    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).containsExactlyInAnyOrderElementsOf(expected);
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.PYTHON)).isTrue();
  }

  @Test
  public void enable_unions_into_the_persisted_set() {
    LanguageEnablementPreferences.saveSelection(Set.of(SonarLintLanguage.PYTHON));

    LanguageEnablementPreferences.enable(Set.of(SonarLintLanguage.JS, SonarLintLanguage.TS));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages())
      .containsExactlyInAnyOrder(SonarLintLanguage.PYTHON, SonarLintLanguage.JS, SonarLintLanguage.TS);
  }

  @Test
  public void enable_keeps_the_selection_stored_when_it_matches_the_default() {
    var rest = EnumSet.noneOf(SonarLintLanguage.class);
    rest.addAll(LanguageEnablementPreferences.defaultEnabledLanguages());
    rest.remove(SonarLintLanguage.SECRETS);
    LanguageEnablementPreferences.saveSelection(rest);
    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNotNull();

    LanguageEnablementPreferences.enable(Set.of(SonarLintLanguage.SECRETS));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages())
      .containsExactlyInAnyOrderElementsOf(LanguageEnablementPreferences.defaultEnabledLanguages());
  }

  @Test
  public void unknown_names_are_ignored() {
    preferences().put(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES, "PYTHON,NOT_A_LANGUAGE");

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).containsExactly(SonarLintLanguage.PYTHON);
  }

  @Test
  public void dismissals_are_stored_by_enum_name() {
    assertThat(LanguageEnablementPreferences.isDismissed(SonarLintLanguage.PYTHON)).isFalse();

    LanguageEnablementPreferences.dismiss(Set.of(SonarLintLanguage.KOTLIN, SonarLintLanguage.PYTHON));

    assertThat(LanguageEnablementPreferences.isDismissed(SonarLintLanguage.PYTHON)).isTrue();
    assertThat(LanguageEnablementPreferences.isDismissed(SonarLintLanguage.KOTLIN)).isTrue();
    assertThat(LanguageEnablementPreferences.isDismissed(SonarLintLanguage.PHP)).isFalse();
    assertThat(preferences().get(LanguageEnablementPreferences.PREF_DISMISSED_LANGUAGE_SUGGESTIONS, null))
      .isEqualTo("KOTLIN,PYTHON");
  }

  @Test
  public void only_standalone_languages_that_are_neither_enabled_nor_dismissed_are_suggestible() {
    assertThat(LanguageEnablementPreferences.isSuggestible(SonarLintLanguage.PYTHON)).isTrue();
    assertThat(LanguageEnablementPreferences.isSuggestible(SonarLintLanguage.SECRETS)).isFalse();
    assertThat(LanguageEnablementPreferences.isSuggestible(SonarLintLanguage.KOTLIN)).isFalse();

    LanguageEnablementPreferences.dismiss(Set.of(SonarLintLanguage.PYTHON));

    assertThat(LanguageEnablementPreferences.isSuggestible(SonarLintLanguage.PYTHON)).isFalse();
  }

  private static org.eclipse.core.runtime.preferences.IEclipsePreferences preferences() {
    return ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
  }

  private static org.eclipse.core.runtime.preferences.IEclipsePreferences customization() {
    return DefaultScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
  }
}
