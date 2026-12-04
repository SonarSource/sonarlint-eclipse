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
package org.sonarlint.eclipse.ui.internal.preferences;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jdt.annotation.Nullable;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.sonarlint.eclipse.core.SonarLintLogger;
import org.sonarlint.eclipse.core.analysis.SonarLintLanguage;
import org.sonarlint.eclipse.core.internal.backend.SonarLintBackendService;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesEvents;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesModel;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesModel.Pending;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesModel.Row;
import org.sonarlint.eclipse.core.internal.preferences.EnabledLanguagesModel.Tone;
import org.sonarlint.eclipse.core.internal.preferences.LanguageEnablementPreferences;
import org.sonarlint.eclipse.core.internal.utils.SonarLintUtils;
import org.sonarlint.eclipse.ui.internal.SonarLintUiPlugin;
import org.sonarsource.sonarlint.core.rpc.protocol.backend.plugin.PluginStatusDto;
import org.sonarsource.sonarlint.core.rpc.protocol.common.Language;

/**
 * Global preference page listing the languages this IDE can analyze. The selection applies only in standalone mode
 * and is shared by every project. Languages that require Connected Mode stay visible and cannot be checked.
 */
public class LanguagesPreferencePage extends PreferencePage implements IWorkbenchPreferencePage, EnabledLanguagesEvents.Listener {

  public static final String ID = "org.sonarlint.eclipse.ui.preferences.LanguagesPreferencePage";

  private static final int ENABLED_COLUMN = 0;
  private static final int NAME_COLUMN = 1;
  private static final int STATUS_COLUMN = 2;
  private static final int CHIP_SIZE = 8;
  private static final int CHIP_GAP = 10;

  private EnabledLanguagesModel model;
  private Table table;
  private final Map<Language, Rectangle> retryBounds = new HashMap<>();
  private Color activeColor;
  private Color failedColor;
  private Color warningColor;
  private Color mutedColor;
  private Color linkColor;
  private boolean listenerRegistered;

  public LanguagesPreferencePage() {
    super("Enabled Languages");
  }

  @Override
  public void init(IWorkbench workbench) {
    setDescription(EnabledLanguagesModel.DISCLAIMER);
    setPreferenceStore(SonarLintUiPlugin.getDefault().getPreferenceStore());
    model = new EnabledLanguagesModel(standaloneLanguages(), savedSelection());
  }

  @Override
  protected Control createContents(Composite parent) {
    var body = new Composite(parent, SWT.NONE);
    var layout = new GridLayout();
    layout.marginWidth = 0;
    layout.marginHeight = 0;
    body.setLayout(layout);

    var hint = new Label(body, SWT.WRAP);
    hint.setText("Check a language to analyze it. The status changes after you apply the page. Retry downloads an analyzer again when installation failed.");
    var hintData = new GridData(SWT.FILL, SWT.CENTER, true, false);
    hintData.widthHint = 520;
    hint.setLayoutData(hintData);

    table = new Table(body, SWT.CHECK | SWT.BORDER | SWT.FULL_SELECTION | SWT.V_SCROLL);
    table.setHeaderVisible(true);
    table.setLinesVisible(false);
    var tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
    tableData.heightHint = 280;
    table.setLayoutData(tableData);
    column(table, "Enabled", 90);
    column(table, "Analysis Type", 220);
    column(table, "Status", 320);

    var display = table.getDisplay();
    activeColor = new Color(display, 34, 139, 34);
    failedColor = new Color(display, 180, 30, 30);
    warningColor = new Color(display, 153, 110, 0);
    mutedColor = display.getSystemColor(SWT.COLOR_DARK_GRAY);
    linkColor = new Color(display, 51, 102, 204);

    table.addListener(SWT.EraseItem, event -> {
      if (event.index == STATUS_COLUMN) {
        event.detail &= ~SWT.FOREGROUND;
      }
    });
    table.addListener(SWT.PaintItem, this::paintStatus);
    table.addListener(SWT.Selection, event -> {
      if (event.detail == SWT.CHECK) {
        onCheck((TableItem) event.item);
      }
    });
    table.addListener(SWT.MouseDown, event -> onRetryClick(event.x, event.y));
    table.addListener(SWT.MouseMove, event -> {
      var row = rowAt(event.x, event.y);
      var hand = row != null && row.retry() && retryHit(row.language(), event.x, event.y);
      table.setCursor(hand ? display.getSystemCursor(SWT.CURSOR_HAND) : null);
    });

    EnabledLanguagesEvents.addListener(this);
    listenerRegistered = true;
    loadStatuses();
    return body;
  }

  @Override
  public void onStatusesChanged(@Nullable String configScopeId, List<PluginStatusDto> statuses) {
    if (table == null || table.isDisposed()) {
      return;
    }
    model.applyUpdate(configScopeId, statuses);
    refreshTable();
  }

  @Override
  protected void performDefaults() {
    model.restoreDefaults();
    refreshTable();
    super.performDefaults();
  }

  @Override
  public boolean performOk() {
    var selected = EnumSet.noneOf(SonarLintLanguage.class);
    for (var language : model.selectedLanguages()) {
      var converted = SonarLintUtils.convert(language);
      if (converted != null) {
        selected.add(converted);
      }
    }
    var shown = model.statuses();
    LanguageEnablementPreferences.saveSelection(selected);
    SonarLintBackendService.get().applyEnabledLanguages();
    model = new EnabledLanguagesModel(standaloneLanguages(), savedSelection());
    model.show(shown);
    refreshTable();
    return super.performOk();
  }

  @Override
  public void dispose() {
    if (listenerRegistered) {
      EnabledLanguagesEvents.removeListener(this);
      listenerRegistered = false;
    }
    disposeColor(activeColor);
    disposeColor(failedColor);
    disposeColor(warningColor);
    disposeColor(linkColor);
    super.dispose();
  }

  private void loadStatuses() {
    var job = new Job("Load SonarQube language statuses") {
      @Override
      protected IStatus run(IProgressMonitor monitor) {
        try {
          var statuses = SonarLintBackendService.get().getStandalonePluginStatuses().join();
          var display = Display.getDefault();
          if (display != null && !display.isDisposed()) {
            display.asyncExec(() -> {
              if (table == null || table.isDisposed()) {
                return;
              }
              // A notification can arrive before this snapshot. Keep those rows, they are newer than the fetch.
              var alreadyShown = model.statuses();
              model.show(statuses);
              if (!alreadyShown.isEmpty()) {
                model.applyUpdate(null, alreadyShown);
              }
              refreshTable();
            });
          }
        } catch (Exception e) {
          SonarLintLogger.get().debug("Language statuses are not available yet", e);
        }
        return Status.OK_STATUS;
      }
    };
    job.setSystem(true);
    job.schedule();
  }

  private void refreshTable() {
    if (table == null || table.isDisposed()) {
      return;
    }
    table.setRedraw(false);
    table.removeAll();
    retryBounds.clear();
    for (var row : model.rows()) {
      var item = new TableItem(table, SWT.NONE);
      item.setData(row);
      item.setText(ENABLED_COLUMN, "");
      item.setText(NAME_COLUMN, row.name());
      item.setText(STATUS_COLUMN, statusText(row));
      item.setChecked(row.checked());
      item.setGrayed(!row.editable());
      if (row.connectedOnly()) {
        item.setForeground(mutedColor);
      }
    }
    table.setRedraw(true);
  }

  private void onCheck(TableItem item) {
    var row = (Row) item.getData();
    if (row == null || !model.toggle(row.language())) {
      item.setChecked(false);
      return;
    }
    var updated = model.row(row.language());
    if (updated != null) {
      item.setData(updated);
      item.setChecked(updated.checked());
      item.setText(STATUS_COLUMN, statusText(updated));
      table.redraw();
    }
  }

  private void onRetryClick(int x, int y) {
    var row = rowAt(x, y);
    if (row == null || !row.retry() || !retryHit(row.language(), x, y)) {
      return;
    }
    var language = row.language();
    var job = new Job("Retry SonarQube analyzer download") {
      @Override
      protected IStatus run(IProgressMonitor monitor) {
        SonarLintBackendService.get().retryLanguageDownload(language);
        return Status.OK_STATUS;
      }
    };
    job.setSystem(true);
    job.schedule();
  }

  private void paintStatus(Event event) {
    if (event.index != STATUS_COLUMN) {
      return;
    }
    var item = (TableItem) event.item;
    var row = (Row) item.getData();
    if (row == null) {
      return;
    }
    var gc = event.gc;
    var selected = false;
    for (var selection : table.getSelection()) {
      if (selection == item) {
        selected = true;
        break;
      }
    }
    var base = selected ? table.getDisplay().getSystemColor(SWT.COLOR_LIST_SELECTION_TEXT) : color(row.tone());
    var textY = event.y + Math.max(0, (event.height - gc.getFontMetrics().getHeight()) / 2);
    var x = event.x + 4;
    gc.setBackground(base);
    gc.fillOval(x, event.y + Math.max(0, (event.height - CHIP_SIZE) / 2), CHIP_SIZE, CHIP_SIZE);
    x += CHIP_SIZE + CHIP_GAP;
    gc.setForeground(base);
    gc.drawString(row.statusLabel(), x, textY, true);
    x += stringWidth(gc, row.statusLabel());
    if (row.pending() != null) {
      var suffix = " " + row.pending().suffix();
      gc.setForeground(selected ? base : pendingColor(row.pending()));
      gc.drawString(suffix, x, textY, true);
      x += stringWidth(gc, suffix);
    }
    retryBounds.remove(row.language());
    if (row.retry()) {
      x += 8;
      var retry = EnabledLanguagesModel.RETRY;
      gc.setForeground(selected ? base : linkColor);
      gc.drawString(retry, x, textY, true);
      retryBounds.put(row.language(), new Rectangle(x, event.y, stringWidth(gc, retry), event.height));
    }
  }

  @Nullable
  private Row rowAt(int x, int y) {
    var item = table.getItem(new Point(x, y));
    if (item == null) {
      return null;
    }
    var data = item.getData();
    return data instanceof Row ? (Row) data : null;
  }

  private boolean retryHit(Language language, int x, int y) {
    var bounds = retryBounds.get(language);
    return bounds != null && bounds.contains(x, y);
  }

  private Color color(Tone tone) {
    switch (tone) {
      case ACTIVE:
        return activeColor;
      case FAILED:
        return failedColor;
      case MUTED:
        return mutedColor;
      case FOREGROUND:
        return table.getDisplay().getSystemColor(SWT.COLOR_LIST_FOREGROUND);
      case WARNING:
      default:
        return warningColor;
    }
  }

  private Color pendingColor(Pending pending) {
    return pending == Pending.WILL_ENABLE ? activeColor : failedColor;
  }

  private static String statusText(Row row) {
    var text = row.statusLabel();
    if (row.pending() != null) {
      text = text + " " + row.pending().suffix();
    }
    if (row.retry()) {
      text = text + " " + EnabledLanguagesModel.RETRY;
    }
    return text;
  }

  private static int stringWidth(GC gc, String text) {
    return gc.stringExtent(text).x;
  }

  private static void column(Table table, String title, int width) {
    var column = new TableColumn(table, SWT.NONE);
    column.setText(title);
    column.setWidth(width);
  }

  private static Set<Language> standaloneLanguages() {
    var languages = EnumSet.noneOf(Language.class);
    for (var language : SonarLintUtils.getStandaloneEnabledLanguages()) {
      try {
        languages.add(Language.valueOf(language.name()));
      } catch (IllegalArgumentException e) {
        // Not part of the RPC catalog.
      }
    }
    return languages;
  }

  private static Set<Language> savedSelection() {
    var languages = EnumSet.noneOf(Language.class);
    for (var language : LanguageEnablementPreferences.effectiveEnabledLanguages()) {
      try {
        languages.add(Language.valueOf(language.name()));
      } catch (IllegalArgumentException e) {
        // Not part of the RPC catalog.
      }
    }
    return languages;
  }

  private static void disposeColor(@Nullable Color color) {
    if (color != null && !color.isDisposed()) {
      color.dispose();
    }
  }
}
