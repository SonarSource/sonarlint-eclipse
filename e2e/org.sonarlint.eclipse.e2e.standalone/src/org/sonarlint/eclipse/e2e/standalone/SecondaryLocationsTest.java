/*
 * SonarLint for Eclipse E2E tests
 * Copyright (C) 2009-2025 SonarSource Sàrl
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
package org.sonarlint.eclipse.e2e.standalone;

import org.eclipse.reddeer.eclipse.core.resources.Project;
import org.eclipse.reddeer.eclipse.ui.perspectives.JavaPerspective;
import org.eclipse.reddeer.workbench.impl.editor.Marker;
import org.eclipse.reddeer.workbench.impl.editor.TextEditor;
import org.junit.Before;
import org.junit.Test;
import org.sonarlint.eclipse.e2e.shared.AbstractSonarLintTest;
import org.sonarlint.eclipse.e2e.shared.reddeer.views.IssueLocationsView;
import org.sonarlint.eclipse.e2e.shared.reddeer.views.OnTheFlyView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

public class SecondaryLocationsTest extends AbstractSonarLintTest {

  private static OnTheFlyView onTheFlyView;
  private static IssueLocationsView locationsView;
  private static Project rootProject;

  @Before
  public void importProject() {
    new JavaPerspective().open();
    locationsView = new IssueLocationsView();
    locationsView.open();
    onTheFlyView = new OnTheFlyView();
    onTheFlyView.open();
    rootProject = importExistingProjectIntoWorkspace("java/java-multiple-flows", "java-multiple-flows");
  }

  @Test
  public void shouldShowIssueWithSingleLocation() {
    openAndAnalyzeFile("SimpleIssue.java");

    waitForSonarLintMarkers(onTheFlyView,
      tuple("Complete the task associated to this TODO comment.", "SimpleIssue.java", "few seconds ago"));
    onTheFlyView.selectItem(0);

    var flowItems = locationsView.getTree().getItems();
    assertThat(flowItems).hasSize(1);

    var locationRoot = flowItems.get(0);
    assertThat(locationRoot.getText()).isEqualTo("No additional locations associated with this issue");
    locationRoot.select();
    // SLE-479 No exception should be thrown
  }

  @Test
  public void shouldNotReportSymbolicExecutionIssuesInStandaloneMode() {
    var editor = openAndAnalyzeFile("SingleFlow.java");

    // java:S2589 comes from the Java Symbolic Execution analyzer, which is only available in Connected Mode
    waitForMarkersContaining(editor, tuple("Replace this use of System.out by a logger.", 8));
    assertThat(editor.getMarkers())
      .filteredOn(marker -> "org.sonarlint.eclipse.onTheFlyIssueAnnotationType".equals(marker.getType()))
      .extracting(Marker::getText)
      .noneMatch(text -> text.contains("always evaluates to"));
  }

  @Test
  public void shouldShowHighlightsOnly() {
    openAndAnalyzeFile("HighlightOnly.java");

    var issueTitle = "Remove these useless parentheses.";
    waitForSonarLintMarkers(onTheFlyView,
      tuple(issueTitle + " [+1 location]", "HighlightOnly.java", "few seconds ago"));
    onTheFlyView.selectItem(0);

    var allItems = locationsView.getTree().getItems();
    assertThat(allItems).hasSize(1);

    var locationRoot = allItems.get(0);
    assertThat(locationRoot.getText()).isEqualTo(issueTitle);
    assertThat(locationRoot.getItems()).isEmpty();
  }

  @Test
  public void shouldShowFlattenedFlows() {
    var cognitiveComplexityEditor = openAndAnalyzeFile("CognitiveComplexity.java");

    var issueTitle = "Refactor this method to reduce its Cognitive Complexity from 24 to the 15 allowed.";
    waitForSonarLintMarkers(onTheFlyView,
      tuple(issueTitle + " [+15 locations]", "CognitiveComplexity.java", "few seconds ago"));
    onTheFlyView.selectItem(0);

    var allItems = locationsView.getTree().getItems();
    assertThat(allItems).hasSize(1);

    var locationRoot = allItems.get(0);
    assertThat(locationRoot.getText()).isEqualTo(issueTitle);
    var allNodes = locationRoot.getItems();
    assertThat(allNodes).hasSize(15);

    allNodes.get(0).doubleClick();
    assertThat(cognitiveComplexityEditor.getSelectedText()).isEqualTo("if");
    assertThat(cognitiveComplexityEditor.getCursorPosition()).extracting(p -> p.x, p -> p.y).containsExactly(18, 4);

    allNodes.get(14).doubleClick();
    assertThat(cognitiveComplexityEditor.getSelectedText()).isEqualTo("else");
    assertThat(cognitiveComplexityEditor.getCursorPosition()).extracting(p -> p.x, p -> p.y).containsExactly(45, 8);
  }

  private TextEditor openAndAnalyzeFile(String fileName) {
    openFileAndWaitForAnalysisCompletion(rootProject.getResource("src", "hello", fileName));
    return new TextEditor();
  }
}
