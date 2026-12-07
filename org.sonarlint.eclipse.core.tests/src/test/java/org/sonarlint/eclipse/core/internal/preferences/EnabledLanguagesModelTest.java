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
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.Test;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesModel.Pending;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesModel.Row;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesModel.Tone;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.ArtifactSourceDto;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.PluginStateDto;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.PluginStatusDto;
import org.sonarsource.sonarlint.core.rpc.protocol.common.Language;

import static org.assertj.core.api.Assertions.assertThat;

public class EnabledLanguagesModelTest {

  private static final Set<Language> STANDALONE = EnumSet.of(Language.C, Language.CPP, Language.JAVA, Language.PYTHON, Language.SECRETS, Language.XML);
  private static final Set<Language> DEFAULTS = EnumSet.of(Language.C, Language.CPP, Language.JAVA, Language.SECRETS);
  private static final String BOUND_SCOPE = "bound-scope";

  @Test
  public void disclaimer_matches_the_standalone_scope() {
    assertThat(EnabledLanguagesModel.DISCLAIMER)
      .isEqualTo("These settings apply only in standalone mode, when not connected to SonarQube Server or Cloud.");
  }

  @Test
  public void selected_languages_stay_first_and_a_toggle_does_not_reorder_them() {
    var model = model(EnumSet.of(Language.CPP, Language.SECRETS, Language.XML));
    model.show(List.of(
      status(Language.PYTHON, "Python", PluginStateDto.DISABLED, ArtifactSourceDto.EMBEDDED),
      status(Language.XML, "XML", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.SECRETS, "Secrets", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.C, "C", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.CPP, "C++", PluginStateDto.DOWNLOADING, ArtifactSourceDto.ON_DEMAND)));

    assertThat(names(model)).containsExactly("C++", "Secrets", "XML", "C", "Python");
    assertThat(model.row(Language.CPP).statusLabel()).isEqualTo("Installing...");
    assertThat(model.row(Language.CPP).tone()).isEqualTo(Tone.WARNING);
    assertThat(model.row(Language.PYTHON).statusLabel()).isEqualTo("Disabled");
    assertThat(model.row(Language.PYTHON).tone()).isEqualTo(Tone.FOREGROUND);

    assertThat(model.toggle(Language.SECRETS)).isTrue();
    assertThat(model.toggle(Language.PYTHON)).isTrue();

    assertThat(names(model)).containsExactly("C++", "Secrets", "XML", "C", "Python");
    assertThat(model.row(Language.SECRETS).checked()).isFalse();
    assertThat(model.row(Language.SECRETS).pending()).isEqualTo(Pending.WILL_DISABLE);
    assertThat(model.row(Language.PYTHON).checked()).isTrue();
    assertThat(model.row(Language.PYTHON).pending()).isEqualTo(Pending.WILL_ENABLE);
    assertThat(model.row(Language.PYTHON).statusLabel()).isEqualTo("Disabled");
    assertThat(model.selectedLanguages()).containsExactlyInAnyOrder(Language.CPP, Language.XML, Language.PYTHON);
    assertThat(model.isModified()).isTrue();
  }

  @Test
  public void connected_only_languages_stay_at_the_bottom_and_cannot_be_checked() {
    var model = model(EnumSet.of(Language.SECRETS));
    model.show(List.of(
      status(Language.SHELL, "Shell", PluginStateDto.DISABLED, null),
      status(Language.PYTHON, "Python", PluginStateDto.DISABLED, ArtifactSourceDto.EMBEDDED),
      status(Language.AZUREPIPELINES, "Azure Pipelines", PluginStateDto.PREMIUM, null),
      status(Language.SECRETS, "Secrets", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.C, "C", PluginStateDto.DISABLED, ArtifactSourceDto.EMBEDDED)));

    assertThat(names(model)).containsExactly("Secrets", "C", "Python", "Azure Pipelines", "Shell");
    var shell = model.row(Language.SHELL);
    assertThat(shell.connectedOnly()).isTrue();
    assertThat(shell.checked()).isFalse();
    assertThat(shell.editable()).isFalse();
    assertThat(shell.statusLabel()).isEqualTo("Only with Cloud or Server");
    assertThat(shell.tone()).isEqualTo(Tone.MUTED);
    assertThat(model.toggle(Language.SHELL)).isFalse();
    assertThat(model.row(Language.SHELL).checked()).isFalse();
  }

  @Test
  public void only_a_saved_failed_on_demand_analyzer_offers_retry() {
    var model = model(EnumSet.of(Language.CPP, Language.SECRETS));
    model.show(List.of(
      status(Language.CPP, "C++", PluginStateDto.FAILED, ArtifactSourceDto.ON_DEMAND),
      status(Language.SECRETS, "Secrets", PluginStateDto.FAILED, ArtifactSourceDto.EMBEDDED),
      status(Language.PYTHON, "Python", PluginStateDto.FAILED, ArtifactSourceDto.ON_DEMAND)));

    assertThat(model.row(Language.CPP).retry()).isTrue();
    assertThat(model.row(Language.CPP).tone()).isEqualTo(Tone.FAILED);
    assertThat(model.row(Language.SECRETS).retry()).isFalse();
    assertThat(model.row(Language.PYTHON).retry()).isFalse();
    assertThat(model.row(Language.PYTHON).statusLabel()).isEqualTo("Disabled");
  }

  @Test
  public void retry_is_offered_only_while_the_failed_language_stays_checked() {
    var model = model(EnumSet.of(Language.CPP));
    model.show(List.of(status(Language.CPP, "C++", PluginStateDto.FAILED, ArtifactSourceDto.ON_DEMAND)));

    assertThat(model.row(Language.CPP).retry()).isTrue();

    assertThat(model.toggle(Language.CPP)).isTrue();
    assertThat(model.row(Language.CPP).checked()).isFalse();
    assertThat(model.row(Language.CPP).pending()).isEqualTo(Pending.WILL_DISABLE);
    assertThat(model.row(Language.CPP).retry()).isFalse();

    assertThat(model.toggle(Language.CPP)).isTrue();
    assertThat(model.row(Language.CPP).checked()).isTrue();
    assertThat(model.row(Language.CPP).retry()).isTrue();
  }

  @Test
  public void unsupported_and_standalone_premium_rows_are_hidden() {
    var model = model(EnumSet.of(Language.PYTHON));
    model.show(List.of(
      status(Language.PYTHON, "Python", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.JAVA, "Java", PluginStateDto.PREMIUM, null),
      status(Language.GO, "Go", PluginStateDto.UNSUPPORTED, null),
      new PluginStatusDto(null, "Unknown", PluginStateDto.ACTIVE, null, null, null, null)));

    assertThat(names(model)).containsExactly("Python");
  }

  @Test
  public void a_bound_scope_update_does_not_replace_standalone_statuses() {
    var model = model(EnumSet.of(Language.PYTHON));
    model.show(List.of(status(Language.PYTHON, "Python", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED)));

    model.applyUpdate(BOUND_SCOPE, List.of(status(Language.PYTHON, "Python", PluginStateDto.FAILED, ArtifactSourceDto.ON_DEMAND)));

    assertThat(model.row(Language.PYTHON).statusLabel()).isEqualTo("Active");
    assertThat(model.row(Language.PYTHON).tone()).isEqualTo(Tone.ACTIVE);
  }

  @Test
  public void an_unbound_project_update_refreshes_the_standalone_statuses() {
    var model = model(EnumSet.of(Language.PYTHON));
    model.show(List.of(status(Language.PYTHON, "Python", PluginStateDto.DOWNLOADING, ArtifactSourceDto.ON_DEMAND)));

    model.applyUpdate("unbound-scope", List.of(status(Language.PYTHON, "Python", PluginStateDto.ACTIVE, ArtifactSourceDto.ON_DEMAND)));

    assertThat(model.row(Language.PYTHON).statusLabel()).isEqualTo("Active");
  }

  @Test
  public void a_scope_of_no_project_is_treated_as_standalone_by_default() {
    var model = new EnabledLanguagesModel(STANDALONE, DEFAULTS, EnumSet.of(Language.PYTHON));
    model.show(List.of(status(Language.PYTHON, "Python", PluginStateDto.DOWNLOADING, ArtifactSourceDto.ON_DEMAND)));

    model.applyUpdate("file:///no/such/project", List.of(status(Language.PYTHON, "Python", PluginStateDto.ACTIVE, ArtifactSourceDto.ON_DEMAND)));

    assertThat(model.row(Language.PYTHON).statusLabel()).isEqualTo("Active");
  }

  @Test
  public void a_standalone_update_refreshes_the_status_without_moving_the_row() {
    var model = model(EnumSet.of(Language.CPP, Language.PYTHON));
    model.show(List.of(
      status(Language.PYTHON, "Python", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.CPP, "C++", PluginStateDto.DOWNLOADING, ArtifactSourceDto.ON_DEMAND)));
    model.toggle(Language.PYTHON);

    model.applyUpdate(null, List.of(status(Language.CPP, "C++", PluginStateDto.ACTIVE, ArtifactSourceDto.ON_DEMAND)));

    assertThat(names(model)).containsExactly("C++", "Python");
    assertThat(model.row(Language.CPP).statusLabel()).isEqualTo("Active");
    assertThat(model.row(Language.PYTHON).pending()).isEqualTo(Pending.WILL_DISABLE);
  }

  @Test
  public void restore_defaults_checks_only_the_default_languages() {
    var model = model(EnumSet.of(Language.PYTHON, Language.SECRETS));
    model.show(List.of(
      status(Language.SECRETS, "Secrets", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.PYTHON, "Python", PluginStateDto.ACTIVE, ArtifactSourceDto.EMBEDDED),
      status(Language.JAVA, "Java", PluginStateDto.DISABLED, ArtifactSourceDto.EMBEDDED)));

    model.restoreDefaults();

    assertThat(model.row(Language.SECRETS).checked()).isTrue();
    assertThat(model.row(Language.SECRETS).pending()).isNull();
    assertThat(model.row(Language.JAVA).checked()).isTrue();
    assertThat(model.row(Language.JAVA).pending()).isEqualTo(Pending.WILL_ENABLE);
    assertThat(model.row(Language.PYTHON).checked()).isFalse();
    assertThat(model.row(Language.PYTHON).pending()).isEqualTo(Pending.WILL_DISABLE);
    assertThat(model.selectedLanguages()).containsExactlyInAnyOrderElementsOf(DEFAULTS);
  }

  @Test
  public void restore_defaults_ignores_default_languages_this_ide_cannot_analyze() {
    var model = new EnabledLanguagesModel(EnumSet.of(Language.PYTHON, Language.SECRETS), DEFAULTS, EnumSet.of(Language.PYTHON),
      BOUND_SCOPE::equals);

    model.restoreDefaults();

    assertThat(model.selectedLanguages()).containsExactly(Language.SECRETS);
  }

  private static EnabledLanguagesModel model(Set<Language> saved) {
    return new EnabledLanguagesModel(STANDALONE, DEFAULTS, saved, BOUND_SCOPE::equals);
  }

  private static List<String> names(EnabledLanguagesModel model) {
    return model.rows().stream().map(Row::name).collect(Collectors.toList());
  }

  private static PluginStatusDto status(Language language, String name, PluginStateDto state, ArtifactSourceDto source) {
    return new PluginStatusDto(language, name, state, source, null, null, null);
  }
}
