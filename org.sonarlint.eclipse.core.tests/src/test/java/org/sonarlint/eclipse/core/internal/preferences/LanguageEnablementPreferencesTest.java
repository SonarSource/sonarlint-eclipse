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
  }

  @Test
  public void absent_preference_enables_every_supported_language() {
    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNull();
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.PYTHON)).isTrue();
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.KOTLIN)).isFalse();
    assertThat(LanguageEnablementPreferences.effectiveEnabledLanguages()).contains(SonarLintLanguage.PYTHON);
    assertThat(LanguageEnablementPreferences.effectiveEnabledLanguages()).doesNotContain(SonarLintLanguage.KOTLIN);
    assertThat(LanguageEnablementPreferences.persistedEnabledRpcLanguages()).isNull();
  }

  @Test
  public void empty_preference_disables_every_language() {
    LanguageEnablementPreferences.saveSelection(Set.of());

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isEmpty();
    assertThat(preferences().get(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES, null)).isEmpty();
    assertThat(LanguageEnablementPreferences.isEnabled(SonarLintLanguage.PYTHON)).isFalse();
    assertThat(LanguageEnablementPreferences.persistedEnabledRpcLanguages()).isEmpty();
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
    assertThat(LanguageEnablementPreferences.persistedEnabledRpcLanguages())
      .containsExactlyInAnyOrder(Language.PYTHON, Language.XML);
  }

  @Test
  public void checking_every_supported_language_clears_the_preference() {
    LanguageEnablementPreferences.saveSelection(Set.of(SonarLintLanguage.PYTHON));
    LanguageEnablementPreferences.saveSelection(Set.copyOf(LanguageEnablementPreferences.supportedLanguages()));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNull();
    assertThat(preferences().get(LanguageEnablementPreferences.PREF_ENABLED_LANGUAGES, null)).isNull();
  }

  @Test
  public void enable_unions_into_the_persisted_set() {
    LanguageEnablementPreferences.saveSelection(Set.of(SonarLintLanguage.PYTHON));

    LanguageEnablementPreferences.enable(Set.of(SonarLintLanguage.JS, SonarLintLanguage.TS));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages())
      .containsExactlyInAnyOrder(SonarLintLanguage.PYTHON, SonarLintLanguage.JS, SonarLintLanguage.TS);
  }

  @Test
  public void enable_is_a_no_op_when_the_user_has_not_customized() {
    LanguageEnablementPreferences.enable(Set.of(SonarLintLanguage.PYTHON));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNull();
  }

  @Test
  public void enable_restores_the_default_when_the_catalog_is_covered() {
    var standalone = SonarLintUtils.getStandaloneEnabledLanguages();
    var rest = EnumSet.copyOf(standalone);
    rest.remove(SonarLintLanguage.PYTHON);
    LanguageEnablementPreferences.saveSelection(rest);
    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNotNull();

    LanguageEnablementPreferences.enable(Set.of(SonarLintLanguage.PYTHON));

    assertThat(LanguageEnablementPreferences.getPersistedEnabledLanguages()).isNull();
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

  private static org.eclipse.core.runtime.preferences.IEclipsePreferences preferences() {
    return ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
  }
}
