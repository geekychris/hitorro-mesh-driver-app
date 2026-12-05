/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.mesh.driver.app.fleet;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** HITORRO-20: child JVM debuggers must never listen on all interfaces. */
class FleetJdwpBindingTest {

    @Test
    void jdwpArg_bindsLoopbackOnly() {
        var m = new FleetRegistry.FleetMember(
                "x", "x", 8080, 5005, "/health", List.of(), Map.of(), List.of());
        String arg = FleetRegistry.jdwpArg(m);
        assertThat(arg).doesNotContain("address=*:");
        assertThat(arg).contains("address=127.0.0.1:5005");
    }

    @Test
    void jdwpArgs_offUnlessExplicitlyEnabled() {
        var m = new FleetRegistry.FleetMember(
                "x", "x", 8080, 5005, "/health", List.of(), Map.of(), List.of());
        assertThat(FleetRegistry.jdwpArgs(m, false)).isEmpty();
        assertThat(FleetRegistry.jdwpArgs(m, true)).containsExactly(FleetRegistry.jdwpArg(m));
    }
}
