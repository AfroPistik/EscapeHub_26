package com.team.mission.catalog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class MissionCatalogIntegrationTest extends IntegrationTestBase {

    private MockHttpSession loggedIn() throws Exception {
        registerUser("maria@example.com", "maria", "password123");
        return login("maria@example.com", "password123");
    }

    @Test
    void listReturnsMissionsWithMetadataOnly() throws Exception {
        mvc.perform(get("/api/missions").session(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'villa-diodati')].title").value("Villa Diodati"))
                .andExpect(jsonPath("$[0].answer").doesNotExist())
                .andExpect(jsonPath("$[0].paths").doesNotExist());
    }

    @Test
    void getByIdReturnsTheMission() throws Exception {
        mvc.perform(get("/api/missions/villa-diodati").session(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("villa-diodati"))
                .andExpect(jsonPath("$.title").value("Villa Diodati"));
    }

    @Test
    void unknownMissionGives404InCommonFormat() throws Exception {
        mvc.perform(get("/api/missions/does-not-exist").session(loggedIn()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void withoutLoginBothEndpointsGive401() throws Exception {
        mvc.perform(get("/api/missions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/missions/villa-diodati")).andExpect(status().isUnauthorized());
    }
}