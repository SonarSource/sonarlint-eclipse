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

import java.util.HashMap;
import java.util.List;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.junit.Before;
import org.junit.Test;
import org.osgi.service.prefs.BackingStoreException;
import org.sonarlint.eclipse.core.internal.SonarLintCorePlugin;
import org.sonarlint.eclipse.core.internal.resources.ExclusionItem;
import org.sonarlint.eclipse.core.internal.resources.ExclusionItem.Type;
import org.sonarlint.eclipse.core.internal.resources.SonarLintProperty;
import org.sonarlint.eclipse.tests.common.SonarTestCase;

import static java.util.Collections.emptyMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

public class SonarLintGlobalConfigurationTest extends SonarTestCase {

  private static final String OLD_JRE_KEY = "java17Path";

  @Before
  public void clean() throws BackingStoreException {
    ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).clear();
    InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).clear();
  }

  @Test
  public void should_serialize_file_exclusions() {
    var list = List.of(
      new ExclusionItem(Type.FILE, "file"),
      new ExclusionItem(Type.DIRECTORY, "dir"));

    var serialized = SonarLintGlobalConfiguration.serializeFileExclusions(list);
    var desList = SonarLintGlobalConfiguration.deserializeFileExclusions(serialized);

    assertThat(desList).isEqualTo(list);
  }

  @Test
  public void should_serialize_extra_properties() {
    var list = List.of(
      new SonarLintProperty("key1", "value1"),
      new SonarLintProperty("key2   ", "value2   "));

    var serialized = SonarLintGlobalConfiguration.serializeExtraProperties(list);
    var desList = SonarLintGlobalConfiguration.deserializeExtraProperties(serialized);

    assertThat(desList).isEqualTo(list);
  }

  // SLE-267
  @Test
  public void should_serialize_extra_properties_empty_value() {
    var list = List.of(
      new SonarLintProperty("key1", ""),
      new SonarLintProperty("key2", "value2"));

    var serialized = SonarLintGlobalConfiguration.serializeExtraProperties(list);
    var desList = SonarLintGlobalConfiguration.deserializeExtraProperties(serialized);

    assertThat(desList).isEqualTo(list);
  }

  @Test
  public void should_exclude_rule() {
    assertThat(SonarLintGlobalConfiguration.getExcludedRules()).isEmpty();

    var ruleKey1 = "squid:S123";
    SonarLintGlobalConfiguration.disableRule(ruleKey1);
    assertThat(SonarLintGlobalConfiguration.getExcludedRules()).containsOnly(ruleKey1);

    var ruleKey2 = "php:S456";
    SonarLintGlobalConfiguration.disableRule(ruleKey2);
    assertThat(SonarLintGlobalConfiguration.getExcludedRules()).containsExactlyInAnyOrder(ruleKey1, ruleKey2);
  }

  @Test
  public void testRulesConfigSerializationRoundTrip() {
    var rules = SonarLintGlobalConfiguration.readRulesConfig();
    assertThat(rules).isEmpty();

    var activeRule = new RuleConfig("active", true);
    var inactiveRule = new RuleConfig("inactive", false);
    var ruleWithParams = new RuleConfig("ruleWithParams", true);
    ruleWithParams.getParams().put("param1", "value1");
    ruleWithParams.getParams().put("param2", "value2");
    SonarLintGlobalConfiguration.saveRulesConfig(List.of(activeRule, inactiveRule, ruleWithParams));

    var configNode = ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
    assertThat(configNode.get(SonarLintGlobalConfiguration.PREF_RULES_CONFIG, "")).isEqualTo(
      "{\"active\":{\"level\":\"on\"},\"inactive\":{\"level\":\"off\"},\"ruleWithParams\":{\"level\":\"on\",\"parameters\":{\"param1\":\"value1\",\"param2\":\"value2\"}}}");

    rules = SonarLintGlobalConfiguration.readRulesConfig();
    var expectedParams = new HashMap<>();
    expectedParams.put("param1", "value1");
    expectedParams.put("param2", "value2");
    assertThat(rules)
      .extracting(RuleConfig::getKey, RuleConfig::isActive, RuleConfig::getParams)
      .containsOnly(
        tuple("active", true, emptyMap()),
        tuple("inactive", false, emptyMap()),
        tuple("ruleWithParams", true, expectedParams));

  }

  @Test
  public void migrate_old_key_from_workspace_scope() throws BackingStoreException {
    var workspaceNode = InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
    workspaceNode.put(OLD_JRE_KEY, "/path/to/jre");

    SonarLintGlobalConfiguration.migrateJrePathPreference();

    assertThat(workspaceNode.get(SonarLintGlobalConfiguration.PREF_JRE_PATH, null)).isEqualTo("/path/to/jre");
    assertThat(workspaceNode.get(OLD_JRE_KEY, null)).isNull();
  }

  @Test
  public void migrate_old_key_from_application_scope() throws BackingStoreException {
    var appNode = ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
    appNode.put(OLD_JRE_KEY, "/path/to/jre");

    SonarLintGlobalConfiguration.migrateJrePathPreference();

    assertThat(appNode.get(SonarLintGlobalConfiguration.PREF_JRE_PATH, null)).isEqualTo("/path/to/jre");
    assertThat(appNode.get(OLD_JRE_KEY, null)).isNull();
  }

  @Test
  public void do_not_migrate_when_old_key_is_absent() throws BackingStoreException {
    SonarLintGlobalConfiguration.migrateJrePathPreference();

    assertThat(InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).get(SonarLintGlobalConfiguration.PREF_JRE_PATH, null)).isNull();
    assertThat(ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).get(SonarLintGlobalConfiguration.PREF_JRE_PATH, null)).isNull();
  }

  @Test
  public void do_not_migrate_when_old_key_is_blank() throws BackingStoreException {
    var workspaceNode = InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
    workspaceNode.put(OLD_JRE_KEY, "   ");

    SonarLintGlobalConfiguration.migrateJrePathPreference();

    assertThat(workspaceNode.get(SonarLintGlobalConfiguration.PREF_JRE_PATH, null)).isNull();
  }

  @Test
  public void migrate_both_scopes_independently() throws BackingStoreException {
    var workspaceNode = InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
    var appNode = ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID);
    workspaceNode.put(OLD_JRE_KEY, "/workspace/jre");
    appNode.put(OLD_JRE_KEY, "/app/jre");

    SonarLintGlobalConfiguration.migrateJrePathPreference();

    assertThat(workspaceNode.get(SonarLintGlobalConfiguration.PREF_JRE_PATH, null)).isEqualTo("/workspace/jre");
    assertThat(workspaceNode.get(OLD_JRE_KEY, null)).isNull();
    assertThat(appNode.get(SonarLintGlobalConfiguration.PREF_JRE_PATH, null)).isEqualTo("/app/jre");
    assertThat(appNode.get(OLD_JRE_KEY, null)).isNull();
  }

  @Test
  public void hotspots_migration_message_is_not_dismissed_by_default() {
    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed("sonarlint.hotspots.migration.conn1.id")).isFalse();
  }

  @Test
  public void should_remember_dismissed_hotspots_migration_messages_per_id() {
    var firstId = "sonarlint.hotspots.migration.conn1.id";
    var secondId = "sonarlint.hotspots.migration.conn2.id";

    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(firstId);

    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(firstId)).isTrue();
    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(secondId)).isFalse();

    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(secondId);

    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(firstId)).isTrue();
    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(secondId)).isTrue();
  }

  @Test
  public void should_store_dismissed_hotspots_migration_messages_at_application_level() {
    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage("sonarlint.hotspots.migration.conn1.id");

    assertThat(ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).get(SonarLintGlobalConfiguration.PREF_DISMISSED_HOTSPOTS_MIGRATION_MESSAGES, null))
      .isEqualTo("[\"sonarlint.hotspots.migration.conn1.id\"]");
    assertThat(InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).get(SonarLintGlobalConfiguration.PREF_DISMISSED_HOTSPOTS_MIGRATION_MESSAGES, null)).isNull();
  }

  @Test
  public void should_remember_a_dismissed_hotspots_migration_message_for_a_connection_id_with_a_comma() {
    var commaId = "sonarlint.hotspots.migration.Prod, EU.id";
    var otherId = "sonarlint.hotspots.migration.other.id";

    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(commaId);
    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(commaId);

    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(commaId)).isTrue();
    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(otherId)).isFalse();
  }

  @Test
  public void should_not_store_a_hotspots_migration_message_dismissed_twice_again() {
    var id = "sonarlint.hotspots.migration.conn1.id";
    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(id);
    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(id);

    assertThat(ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).get(SonarLintGlobalConfiguration.PREF_DISMISSED_HOTSPOTS_MIGRATION_MESSAGES, null))
      .isEqualTo("[\"" + id + "\"]");
  }

  @Test
  public void should_ignore_a_workspace_level_value_for_dismissed_hotspots_migration_messages() {
    var id = "sonarlint.hotspots.migration.conn1.id";
    InstanceScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).put(SonarLintGlobalConfiguration.PREF_DISMISSED_HOTSPOTS_MIGRATION_MESSAGES, "[\"" + id + "\"]");

    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(id)).isFalse();
  }

  @Test
  public void should_show_hotspots_migration_messages_again_when_the_stored_value_is_corrupt() {
    var id = "sonarlint.hotspots.migration.conn1.id";
    ConfigurationScope.INSTANCE.getNode(SonarLintCorePlugin.UI_PLUGIN_ID).put(SonarLintGlobalConfiguration.PREF_DISMISSED_HOTSPOTS_MIGRATION_MESSAGES, "not json [");

    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(id)).isFalse();

    SonarLintGlobalConfiguration.dismissHotspotsMigrationMessage(id);

    assertThat(SonarLintGlobalConfiguration.isHotspotsMigrationMessageDismissed(id)).isTrue();
  }
}
