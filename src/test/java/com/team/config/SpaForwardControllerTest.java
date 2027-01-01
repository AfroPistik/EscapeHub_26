package com.team.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SpaForwardControllerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SpaForwardController()).build();

    @Test
    void clientSideRoutesAreForwardedToIndexHtml() throws Exception {
        for (String path : List.of("/login", "/register", "/teams", "/teams/join", "/teams/7", "/sessions/5")) {
            mvc.perform(get(path)).andExpect(forwardedUrl("/index.html"));
        }
    }
}