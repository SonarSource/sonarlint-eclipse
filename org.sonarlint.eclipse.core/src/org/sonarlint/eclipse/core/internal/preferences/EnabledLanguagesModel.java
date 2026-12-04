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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.eclipse.jdt.annotation.Nullable;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.ArtifactSourceDto;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.PluginStateDto;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.PluginStatusDto;
import org.sonarsource.sonarlint.core.rpc.protocol.common.Language;

/**
 * Row state for the Enabled Languages preference page.
 * <p>
 * The saved selection is captured when the model is created and is not affected by checkbox changes, so the row order
 * stays put until the page is opened again. A checkbox change is shown as a pending suffix until the page is saved.
 */
public final class EnabledLanguagesModel {

  public static final String DISCLAIMER = "These settings apply only in standalone mode, when not connected to SonarQube Server or Cloud.";
  public static final String CONNECTED_ONLY_STATUS = "Only with Cloud or Server";
  public static final String INSTALLING = "Installing...";
  public static final String WILL_ENABLE = "(will be enabled)";
  public static final String WILL_DISABLE = "(will be disabled)";
  public static final String RETRY = "Retry";

  public enum Tone {
    ACTIVE,
    FAILED,
    WARNING,
    FOREGROUND,
    MUTED
  }

  public enum Pending {
    WILL_ENABLE(EnabledLanguagesModel.WILL_ENABLE),
    WILL_DISABLE(EnabledLanguagesModel.WILL_DISABLE);

    private final String suffix;

    Pending(String suffix) {
      this.suffix = suffix;
    }

    public String suffix() {
      return suffix;
    }
  }

  public static final class Row {
    private final Language language;
    private final String name;
    private final boolean checked;
    private final boolean editable;
    private final boolean connectedOnly;
    private final String statusLabel;
    private final Tone tone;
    @Nullable
    private final Pending pending;
    private final boolean retry;

    Row(Language language, String name, boolean checked, boolean editable, boolean connectedOnly, String statusLabel, Tone tone,
      @Nullable Pending pending, boolean retry) {
      this.language = language;
      this.name = name;
      this.checked = checked;
      this.editable = editable;
      this.connectedOnly = connectedOnly;
      this.statusLabel = statusLabel;
      this.tone = tone;
      this.pending = pending;
      this.retry = retry;
    }

    public Language language() {
      return language;
    }

    public String name() {
      return name;
    }

    public boolean checked() {
      return checked;
    }

    public boolean editable() {
      return editable;
    }

    public boolean connectedOnly() {
      return connectedOnly;
    }

    public String statusLabel() {
      return statusLabel;
    }

    public Tone tone() {
      return tone;
    }

    @Nullable
    public Pending pending() {
      return pending;
    }

    public boolean retry() {
      return retry;
    }
  }

  private final Set<Language> standaloneLanguages;
  private final Set<Language> selectedAtBuild;
  private final Map<Language, Boolean> checked = new HashMap<>();
  private List<PluginStatusDto> visible = List.of();

  public EnabledLanguagesModel(Set<Language> standaloneLanguages, Set<Language> savedSelection) {
    this.standaloneLanguages = Set.copyOf(standaloneLanguages);
    var saved = EnumSet.noneOf(Language.class);
    for (var language : savedSelection) {
      if (this.standaloneLanguages.contains(language)) {
        saved.add(language);
        checked.put(language, Boolean.TRUE);
      }
    }
    this.selectedAtBuild = Set.copyOf(saved);
  }

  public void show(List<PluginStatusDto> statuses) {
    visible = sort(filterVisible(statuses));
  }

  public List<PluginStatusDto> statuses() {
    return visible;
  }

  /**
   * Replaces rows present in {@code updates}. A notification for a bound scope is ignored, so a connected-mode snapshot
   * cannot replace the standalone statuses.
   */
  public void applyUpdate(@Nullable String configScopeId, List<PluginStatusDto> updates) {
    if (configScopeId != null && !configScopeId.isEmpty()) {
      return;
    }
    show(merge(visible, updates));
  }

  public boolean toggle(Language language) {
    var row = row(language);
    if (row == null || !row.editable()) {
      return false;
    }
    checked.put(language, Boolean.valueOf(!row.checked()));
    return true;
  }

  public void restoreDefaults() {
    checked.clear();
    for (var language : standaloneLanguages) {
      checked.put(language, Boolean.TRUE);
    }
  }

  public Set<Language> selectedLanguages() {
    var selected = EnumSet.noneOf(Language.class);
    checked.forEach((language, enabled) -> {
      if (enabled.booleanValue() && standaloneLanguages.contains(language)) {
        selected.add(language);
      }
    });
    return Set.copyOf(selected);
  }

  public boolean isModified() {
    return !selectedLanguages().equals(selectedAtBuild);
  }

  public List<Row> rows() {
    var rows = new ArrayList<Row>(visible.size());
    for (var status : visible) {
      rows.add(toRow(status));
    }
    return List.copyOf(rows);
  }

  @Nullable
  public Row row(Language language) {
    for (var row : rows()) {
      if (row.language() == language) {
        return row;
      }
    }
    return null;
  }

  private Row toRow(PluginStatusDto status) {
    var language = status.getLanguage();
    var connectedOnly = isConnectedOnly(status);
    var displayed = displayedState(status);
    var editable = language != null && !connectedOnly && status.getState() != PluginStateDto.PREMIUM && status.getState() != PluginStateDto.UNSUPPORTED;
    return new Row(language, nameOf(status), isChecked(status), editable, connectedOnly, statusLabel(status, connectedOnly, displayed), tone(connectedOnly, displayed),
      pending(status), retry(status, connectedOnly, displayed));
  }

  private boolean isChecked(PluginStatusDto status) {
    var language = status.getLanguage();
    if (language == null || isConnectedOnly(status)) {
      return false;
    }
    return Boolean.TRUE.equals(checked.get(language));
  }

  @Nullable
  private Pending pending(PluginStatusDto status) {
    var language = status.getLanguage();
    if (language == null || isConnectedOnly(status)) {
      return null;
    }
    var enabled = isChecked(status);
    var saved = selectedAtBuild.contains(language);
    if (enabled && !saved) {
      return Pending.WILL_ENABLE;
    }
    if (!enabled && saved) {
      return Pending.WILL_DISABLE;
    }
    return null;
  }

  private PluginStateDto displayedState(PluginStatusDto status) {
    var language = status.getLanguage();
    if (language != null && !selectedAtBuild.contains(language) && status.getState() != PluginStateDto.PREMIUM && status.getState() != PluginStateDto.UNSUPPORTED) {
      return PluginStateDto.DISABLED;
    }
    return status.getState();
  }

  private static String statusLabel(PluginStatusDto status, boolean connectedOnly, PluginStateDto displayed) {
    if (connectedOnly) {
      return CONNECTED_ONLY_STATUS;
    }
    if (displayed == PluginStateDto.DOWNLOADING) {
      return INSTALLING;
    }
    return displayed.getLabel();
  }

  private static Tone tone(boolean connectedOnly, PluginStateDto displayed) {
    if (connectedOnly) {
      return Tone.MUTED;
    }
    if (displayed == PluginStateDto.ACTIVE) {
      return Tone.ACTIVE;
    }
    if (displayed == PluginStateDto.FAILED) {
      return Tone.FAILED;
    }
    if (displayed == PluginStateDto.DISABLED) {
      return Tone.FOREGROUND;
    }
    return Tone.WARNING;
  }

  private static boolean retry(PluginStatusDto status, boolean connectedOnly, PluginStateDto displayed) {
    return !connectedOnly && displayed == PluginStateDto.FAILED && status.getSource() == ArtifactSourceDto.ON_DEMAND;
  }

  private boolean isConnectedOnly(PluginStatusDto status) {
    var language = status.getLanguage();
    return language != null && !standaloneLanguages.contains(language);
  }

  private List<PluginStatusDto> filterVisible(List<PluginStatusDto> statuses) {
    var kept = new ArrayList<PluginStatusDto>();
    for (var status : statuses) {
      if (shouldShow(status)) {
        kept.add(status);
      }
    }
    return kept;
  }

  private boolean shouldShow(PluginStatusDto status) {
    var language = status.getLanguage();
    if (language == null || status.getState() == PluginStateDto.UNSUPPORTED) {
      return false;
    }
    if (!standaloneLanguages.contains(language)) {
      return true;
    }
    return status.getState() != PluginStateDto.PREMIUM;
  }

  private List<PluginStatusDto> sort(List<PluginStatusDto> statuses) {
    var sorted = new ArrayList<>(statuses);
    sorted.sort(Comparator.comparing(this::isConnectedOnly)
      .thenComparing(status -> {
        var language = status.getLanguage();
        return language == null || !selectedAtBuild.contains(language);
      })
      .thenComparing(status -> nameOf(status), String.CASE_INSENSITIVE_ORDER));
    return List.copyOf(sorted);
  }

  private static List<PluginStatusDto> merge(List<PluginStatusDto> current, List<PluginStatusDto> updates) {
    if (current.isEmpty()) {
      return List.copyOf(updates);
    }
    var updatesByLanguage = new HashMap<Language, PluginStatusDto>();
    for (var update : updates) {
      if (update.getLanguage() != null) {
        updatesByLanguage.put(update.getLanguage(), update);
      }
    }
    var merged = new ArrayList<PluginStatusDto>();
    var shown = EnumSet.noneOf(Language.class);
    for (var row : current) {
      var language = row.getLanguage();
      if (language != null && updatesByLanguage.containsKey(language)) {
        merged.add(updatesByLanguage.get(language));
        shown.add(language);
      } else {
        merged.add(row);
        if (language != null) {
          shown.add(language);
        }
      }
    }
    for (var update : updates) {
      var language = update.getLanguage();
      if (language != null && !shown.contains(language)) {
        merged.add(update);
      }
    }
    return List.copyOf(merged);
  }

  private static String nameOf(PluginStatusDto status) {
    if (status.getPluginName() != null && !status.getPluginName().isEmpty()) {
      return status.getPluginName();
    }
    return status.getLanguage() == null ? "" : status.getLanguage().name();
  }
}
