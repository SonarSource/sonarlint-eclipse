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

import static org.assertj.core.api.Assertions.assertThat;

public class HotspotsAvailabilityTest {

  private final HotspotsAvailability availability = new HotspotsAvailability();
  private final List<String> changes = new ArrayList<>();
  private final HotspotsAvailability.Listener listener = (configScopeId, available) -> changes.add(configScopeId + "=" + available);

  @Test
  public void a_scope_not_told_about_is_available() {
    assertThat(availability.isAvailable("scope")).isTrue();
  }

  @Test
  public void a_scope_told_unavailable_is_unavailable_and_the_others_stay_available() {
    availability.changeAvailability("unbound", false);

    assertThat(availability.isAvailable("unbound")).isFalse();
    assertThat(availability.isAvailable("other")).isTrue();
  }

  @Test
  public void a_scope_told_available_again_is_available() {
    availability.changeAvailability("scope", false);
    availability.changeAvailability("scope", true);

    assertThat(availability.isAvailable("scope")).isTrue();
  }

  @Test
  public void listeners_are_told_about_each_flip_only() {
    availability.addListener(listener);

    availability.changeAvailability("scope", true);
    availability.changeAvailability("scope", false);
    availability.changeAvailability("scope", false);
    availability.changeAvailability("other", false);
    availability.changeAvailability("scope", true);
    availability.changeAvailability("scope", true);

    assertThat(changes).containsExactly("scope=false", "other=false", "scope=true");
  }

  @Test
  public void a_removed_listener_is_not_told() {
    availability.addListener(listener);
    availability.removeListener(listener);

    availability.changeAvailability("scope", false);

    assertThat(changes).isEmpty();
    assertThat(availability.isAvailable("scope")).isFalse();
  }
}
