package com.team;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

/**
 * E13 (#228): το docs/openapi.yaml πρέπει να περιγράφει ακριβώς τα endpoints του κώδικα.
 * Τα endpoints του κώδικα τα δίνει το ίδιο το Spring (RequestMappingHandlerMapping),
 * οπότε ένα νέο endpoint χωρίς τεκμηρίωση κάνει το test να αποτύχει.
 */
class OpenApiSyncIntegrationTest extends IntegrationTestBase {

    /** Το servers.url του openapi.yaml τελειώνει σε /api, άρα τα paths του γράφονται χωρίς αυτό. */
    private static final String API_PREFIX = "/api";

    private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch", "delete");

    /**
     * Endpoints του Squad 2 που υπάρχουν στον κώδικα αλλά δεν έχουν μπει ακόμα στο openapi.yaml (#228).
     * Όταν τεκμηριωθεί ένα, σβήνεται από εδώ· αλλιώς το test αποτυγχάνει.
     */

    private static final Set<String> KNOWN_UNDOCUMENTED = Set.of(
            "GET /sessions/{}/routes",
            "GET /sessions/{}/final-stage",
            "GET /sessions/{}/final-archive",
            "GET /sessions/{}/lookup",
            "GET /sessions/{}/journal",
            "POST /sessions/{}/journal");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyDocumentedEndpointExistsInTheCode() throws IOException {
        Set<String> missingInCode = new TreeSet<>(documentedEndpoints());
        missingInCode.removeAll(codeEndpoints());

        assertTrue(missingInCode.isEmpty(),
                "In openapi.yaml but not in the code: " + missingInCode);
    }

    @Test
    void everyEndpointInTheCodeIsDocumented() throws IOException {
        Set<String> undocumented = new TreeSet<>(codeEndpoints());
        undocumented.removeAll(documentedEndpoints());

        assertEquals(new TreeSet<>(KNOWN_UNDOCUMENTED), undocumented,
                "Endpoints in the code but not in openapi.yaml. A new endpoint must be documented; "
                        + "an endpoint documented since must be removed from KNOWN_UNDOCUMENTED.");
    }

    /** Π.χ. "GET /teams/{}": μέθοδος, κενό, path χωρίς /api και με {} στη θέση κάθε μεταβλητής. */
    private Set<String> codeEndpoints() {
        Set<String> endpoints = new TreeSet<>();
        for (RequestMappingInfo info : handlerMapping.getHandlerMethods().keySet()) {
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith(API_PREFIX + "/")) {
                    continue; // π.χ. /error του Spring
                }
                for (RequestMethod method : info.getMethodsCondition().getMethods()) {
                    endpoints.add(method.name() + " " + normalize(pattern.substring(API_PREFIX.length())));
                }
            }
        }
        return endpoints;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> documentedEndpoints() throws IOException {
        String text = Files.readString(Path.of("docs", "openapi.yaml"), StandardCharsets.UTF_8);
        Map<String, Object> root = new Yaml().load(text);
        Map<String, Map<String, Object>> paths = (Map<String, Map<String, Object>>) root.get("paths");

        Set<String> endpoints = new TreeSet<>();
        paths.forEach((path, operations) -> {
            for (String key : operations.keySet()) {
                if (HTTP_METHODS.contains(key)) {
                    endpoints.add(key.toUpperCase(Locale.ROOT) + " " + normalize(path));
                }
            }
        });
        return endpoints;
    }

    /** Το {id} και το {teamId} θεωρούνται ίδια θέση: μετράει το σχήμα του path, όχι το όνομα. */
    private static String normalize(String path) {
        return path.replaceAll("\\{[^}]+}", "{}");
    }
}
