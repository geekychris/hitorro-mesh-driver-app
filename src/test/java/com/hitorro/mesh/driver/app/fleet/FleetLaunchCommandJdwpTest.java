/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.mesh.driver.app.fleet;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** HITORRO-20: the copy-paste launch command must not enable a JDWP debugger unless explicitly opted in. */
class FleetLaunchCommandJdwpTest {

    @Test
    void localLaunchCommand_hasNoJdwpByDefault() {
        var m = new FleetRegistry.FleetMember(
                "x", "x", 8080, 5005, "/health", List.of(), Map.of(), List.of());
        assertThat(FleetRegistry.localLaunchCommand(m)).doesNotContain("jdwp");
    }
}
