/*
 * Copyright (c) 2006-2026 Chris Collins
 */
package com.hitorro.mesh.driver.app.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HITORRO-20: fleet, storage and schedule endpoints refuse unauthenticated callers. */
@SpringBootTest(properties = {
        "hitorro.mesh.driver.transport=inmemory",
        "hitorro.mesh.datasets.auto-register=false",
        "hitorro.fleet.health.enabled=false",
        "hitorro.mesh.runtime.reconcile.enabled=false",
        "hitorro.mesh.security.token=" + ApiAuthTest.TOKEN,
})
@AutoConfigureMockMvc
class ApiAuthTest {

    static final String TOKEN = "test-token-123";

    @DynamicPropertySource
    static void stateDirs(DynamicPropertyRegistry registry) throws IOException {
        Path home = Files.createTempDirectory("api-auth-test");
        registry.add("hitorro.mesh.schedule.home", () -> home.resolve("schedules").toString());
        registry.add("hitorro.pipelines.home", () -> home.resolve("pipelines").toString());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void fleetStartStopWithoutTokenIs401() throws Exception {
        mvc.perform(post("/mesh/fleet/services/fleet-retrieval/start")).andExpect(status().isUnauthorized());
        mvc.perform(post("/mesh/fleet/services/fleet-retrieval/stop")).andExpect(status().isUnauthorized());
        mvc.perform(get("/mesh/fleet/services")).andExpect(status().isUnauthorized());
    }

    @Test
    void storageLifecycleWithoutTokenIs401() throws Exception {
        mvc.perform(post("/mesh/storage/minio/start")).andExpect(status().isUnauthorized());
        mvc.perform(post("/mesh/storage/minio/stop")).andExpect(status().isUnauthorized());
        mvc.perform(get("/mesh/storage/minio")).andExpect(status().isUnauthorized());
    }

    @Test
    void scheduleSubmitWithoutTokenIs401() throws Exception {
        mvc.perform(post("/mesh/schedules").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/mesh/schedules")).andExpect(status().isUnauthorized());
        mvc.perform(put("/mesh/schedules/x/checkpoint").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongTokenIs401() throws Exception {
        mvc.perform(get("/mesh/fleet/services").header("Authorization", "Bearer nope"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/mesh/fleet/services").header("Authorization", basic("u", "nope")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void correctTokenIsAccepted() throws Exception {
        mvc.perform(get("/mesh/fleet/services").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk());
        mvc.perform(get("/mesh/fleet/services").header("Authorization", basic("anyone", TOKEN)))
                .andExpect(status().isOk());
    }

    @Test
    void healthStaysOpen() throws Exception {
        int health = mvc.perform(get("/actuator/health")).andReturn().getResponse().getStatus();
        org.assertj.core.api.Assertions.assertThat(health).isNotEqualTo(401);
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownPathWithTokenIs404() throws Exception {
        mvc.perform(get("/no/such/path").header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownPathWithoutTokenIs401() throws Exception {
        mvc.perform(get("/no/such/path")).andExpect(status().isUnauthorized())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().exists("WWW-Authenticate"));
        mvc.perform(get("/no/such/path").header("Authorization", "Bearer nope"))
                .andExpect(status().isUnauthorized());
    }

    private static String basic(String user, String pass) {
        return "Basic " + Base64.getEncoder().encodeToString((user + ":" + pass).getBytes());
    }
}
