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
package org.sonarlint.eclipse.core.internal.backend;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

import static java.util.Collections.emptyList;
import static org.assertj.core.api.Assertions.assertThat;

public class HotspotsAvailabilityTest {

  private final HotspotsAvailability availability = new HotspotsAvailability();
  private final List<Boolean> changes = new ArrayList<>();
  private final HotspotsAvailability.Listener listener = changes::add;

  @Test
  public void the_workspace_is_available_until_its_projects_are_known() {
    assertThat(availability.isAvailable()).isTrue();
  }

  @Test
  public void no_open_project_at_startup_is_unavailable_and_listeners_are_told() {
    availability.addListener(listener);

    availability.initializeScopes(emptyList());

    assertThat(availability.isAvailable()).isFalse();
    assertThat(changes).containsExactly(false);
  }

  @Test
  public void it_stays_available_while_one_open_project_is_available() {
    availability.initializeScopes(List.of("a", "b"));
    availability.addListener(listener);

    availability.changeAvailability("a", false);
    assertThat(availability.isAvailable()).isTrue();
    availability.changeAvailability("b", false);

    assertThat(availability.isAvailable()).isFalse();
    assertThat(changes).containsExactly(false);
  }

  @Test
  public void an_available_project_makes_the_workspace_available_again() {
    availability.initializeScopes(List.of("a"));
    availability.changeAvailability("a", false);
    availability.addListener(listener);

    availability.changeAvailability("a", true);

    assertThat(availability.isAvailable()).isTrue();
    assertThat(changes).containsExactly(true);
  }

  @Test
  public void removing_the_last_available_project_is_unavailable() {
    availability.initializeScopes(List.of("a", "b"));
    availability.changeAvailability("b", false);
    availability.addListener(listener);

    availability.scopeRemoved("a");

    assertThat(availability.isAvailable()).isFalse();
    assertThat(changes).containsExactly(false);
  }

  @Test
  public void removing_the_last_project_is_unavailable() {
    availability.initializeScopes(List.of("a"));
    availability.addListener(listener);

    availability.scopeRemoved("a");

    assertThat(availability.isAvailable()).isFalse();
    assertThat(changes).containsExactly(false);
  }

  @Test
  public void a_late_notification_for_a_removed_project_is_ignored() {
    availability.initializeScopes(List.of("a", "b"));
    availability.changeAvailability("b", false);
    availability.scopeRemoved("a");
    availability.addListener(listener);

    availability.changeAvailability("a", true);

    assertThat(availability.isAvailable()).isFalse();
    assertThat(changes).isEmpty();
  }

  @Test
  public void a_reopened_project_is_available_again_whatever_it_was_told_before() {
    availability.initializeScopes(List.of("a"));
    availability.changeAvailability("a", false);
    availability.scopeRemoved("a");
    availability.addListener(listener);

    availability.scopesAdded(List.of("a"));

    assertThat(availability.isAvailable()).isTrue();
    assertThat(changes).containsExactly(true);
  }

  @Test
  public void initializing_keeps_a_project_opened_in_the_meantime() {
    availability.scopesAdded(List.of("b"));
    availability.addListener(listener);

    availability.initializeScopes(emptyList());

    assertThat(availability.isAvailable()).isTrue();
    assertThat(changes).isEmpty();
  }

  @Test
  public void nothing_changes_before_the_startup_scopes_are_initialized() {
    availability.addListener(listener);

    availability.scopesAdded(emptyList());
    availability.scopeRemoved("x");
    availability.changeAvailability("x", false);

    assertThat(availability.isAvailable()).isTrue();
    assertThat(changes).isEmpty();
  }

  @Test
  public void nothing_changes_after_a_reset_until_the_startup_scopes_are_initialized_again() {
    availability.initializeScopes(List.of("a"));
    availability.reset();
    availability.addListener(listener);

    availability.changeAvailability("a", false);
    availability.scopeRemoved("a");
    availability.scopesAdded(emptyList());

    assertThat(availability.isAvailable()).isTrue();
    assertThat(changes).isEmpty();
  }

  @Test
  public void a_project_told_unavailable_stays_so_when_it_is_reported_opened_again() {
    availability.initializeScopes(List.of("a"));
    availability.changeAvailability("a", false);
    availability.addListener(listener);

    availability.scopesAdded(List.of("a"));

    assertThat(availability.isAvailable()).isFalse();
    assertThat(changes).isEmpty();
  }

  @Test
  public void initializing_keeps_what_a_project_opened_in_the_meantime_was_told() {
    availability.scopesAdded(List.of("b"));
    availability.changeAvailability("b", false);
    availability.addListener(listener);

    availability.initializeScopes(List.of("b"));

    assertThat(availability.isAvailable()).isFalse();
    assertThat(changes).containsExactly(false);
  }

  @Test
  public void an_opened_project_is_available_until_told_otherwise() {
    availability.initializeScopes(List.of("a"));
    availability.changeAvailability("a", false);
    availability.addListener(listener);

    availability.scopesAdded(List.of("b"));

    assertThat(availability.isAvailable()).isTrue();
    assertThat(changes).containsExactly(true);
  }

  @Test
  public void listeners_are_told_about_flips_only() {
    availability.initializeScopes(List.of("a"));
    availability.addListener(listener);

    availability.changeAvailability("a", true);
    availability.changeAvailability("a", false);
    availability.changeAvailability("a", false);
    availability.scopeRemoved("a");

    assertThat(changes).containsExactly(false);
  }

  @Test
  public void a_removed_listener_is_not_told() {
    availability.initializeScopes(List.of("a"));
    availability.addListener(listener);
    availability.removeListener(listener);

    availability.changeAvailability("a", false);

    assertThat(changes).isEmpty();
  }

  @Test
  public void reset_is_available_again_without_telling_listeners() {
    availability.initializeScopes(emptyList());
    availability.addListener(listener);

    availability.reset();

    assertThat(availability.isAvailable()).isTrue();
    assertThat(changes).isEmpty();
  }
}
