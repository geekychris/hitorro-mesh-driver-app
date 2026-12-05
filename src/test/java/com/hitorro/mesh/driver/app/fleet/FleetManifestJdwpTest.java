/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.mesh.driver.app.fleet;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** HITORRO-20: generated deployment manifests must not enable or expose a debug agent. */
class FleetManifestJdwpTest {

    private static final FleetRegistry.FleetMember M = new FleetRegistry.FleetMember(
            "x", "x", 8080, 5005, "/health", List.of(), Map.of(), List.of());

    @Test
    void k8sManifestHasNoJdwp() {
        assertThat(FleetRegistry.k8sManifest(M)).doesNotContain("jdwp").doesNotContain("5005");
    }

    @Test
    void orionManifestHasNoJdwp() {
        assertThat(FleetRegistry.orionManifest(M)).doesNotContain("jdwp").doesNotContain("5005");
    }
}
