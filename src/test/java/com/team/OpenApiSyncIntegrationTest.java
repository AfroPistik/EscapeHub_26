package com.team;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.team.common.error.ErrorCode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
 * Ελέγχει επίσης ότι οι κωδικοί σφαλμάτων είναι ίδιοι με το ErrorCode, ότι κάθε $ref
 * δείχνει σε κάτι που υπάρχει και ότι το securitySchemes έχει μόνο πεδία ορισμού.
 */
class OpenApiSyncIntegrationTest extends IntegrationTestBase {

    /** Το servers.url του openapi.yaml τελειώνει σε /api, άρα τα paths του γράφονται χωρίς αυτό. */
    private static final String API_PREFIX = "/api";

    private static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch", "delete");

    /** Τα πεδία που επιτρέπει το OpenAPI 3.0 σε ένα security scheme. */
    private static final Set<String> SECURITY_SCHEME_FIELDS = Set.of(
            "type", "description", "name", "in", "scheme", "bearerFormat", "flows", "openIdConnectUrl");

    /**
     * Endpoints που υπάρχουν στον κώδικα αλλά, προσωρινά, όχι στο openapi.yaml (π.χ. "GET /sessions/{}/routes").
     * Άδεια μετά το #228. Αν μπει κάτι εδώ, σβήνεται μόλις τεκμηριωθεί· αλλιώς το test αποτυγχάνει.
     */
    private static final Set<String> KNOWN_UNDOCUMENTED = Set.of();

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyDocumentedEndpointExistsInTheCode() throws IOException {
        Set<String> missingInCode = new TreeSet<>(documentedEndpoints(loadOpenApi()));
        missingInCode.removeAll(codeEndpoints());

        assertTrue(missingInCode.isEmpty(),
                "In openapi.yaml but not in the code: " + missingInCode);
    }

    @Test
    void everyEndpointInTheCodeIsDocumented() throws IOException {
        Set<String> undocumented = new TreeSet<>(codeEndpoints());
        undocumented.removeAll(documentedEndpoints(loadOpenApi()));

        assertEquals(new TreeSet<>(KNOWN_UNDOCUMENTED), undocumented,
                "Endpoints in the code but not in openapi.yaml. A new endpoint must be documented; "
                        + "an endpoint documented since must be removed from KNOWN_UNDOCUMENTED.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void errorCodesAreExactlyTheErrorCodeEnum() throws IOException {
        Map<String, Object> components = (Map<String, Object>) loadOpenApi().get("components");
        Map<String, Object> schemas = (Map<String, Object>) components.get("schemas");
        Map<String, Object> errorResponse = (Map<String, Object>) schemas.get("ErrorResponse");
        Map<String, Object> properties = (Map<String, Object>) errorResponse.get("properties");
        Map<String, Object> code = (Map<String, Object>) properties.get("code");
        List<String> documented = (List<String>) code.get("enum");

        List<String> inCode = Arrays.stream(ErrorCode.values()).map(Enum::name).toList();

        // Ίδια λίστα με την ίδια σειρά: πιάνει και κωδικό που λείπει και διπλότυπο.
        assertEquals(inCode, documented,
                "The enum of ErrorResponse.code in openapi.yaml must list ErrorCode.values() once each, in order");
    }

    @Test
    void everyRefPointsToSomethingThatExists() throws IOException {
        Map<String, Object> root = loadOpenApi();
        List<String> refs = new ArrayList<>();
        collectRefs(root, refs);

        List<String> broken = refs.stream()
                .filter(ref -> !resolves(root, ref))
                .distinct()
                .toList();
        assertFalse(refs.isEmpty(), "No $ref found: the YAML was not read as expected");
        assertTrue(broken.isEmpty(), "$ref that point to nothing: " + broken);
    }

    @Test
    @SuppressWarnings("unchecked")
    void securitySchemesContainOnlySchemeFields() throws IOException {
        Map<String, Object> components = (Map<String, Object>) loadOpenApi().get("components");
        Map<String, Map<String, Object>> schemes =
                (Map<String, Map<String, Object>>) components.get("securitySchemes");

        schemes.forEach((name, scheme) -> {
            Set<String> unknown = new TreeSet<>(scheme.keySet());
            unknown.removeAll(SECURITY_SCHEME_FIELDS);
            assertTrue(unknown.isEmpty(),
                    "securitySchemes." + name + " has keys that belong elsewhere (wrong indentation?): " + unknown);
        });
    }

    /** Π.χ. "GET /teams/{}": μέθοδος, κενό, path χωρίς /api και με {} στη θέση κάθε μεταβλητής. */
    private Set<String> codeEndpoints() {
        Set<String> endpoints = new TreeSet<>();
        for (RequestMappingInfo info : handlerMapping.getHandlerMethods().keySet()) {
            for (String pattern : info.getPatternValues()) {
                if (!pattern.startsWith(API_PREFIX + "/")) {
                    continue; // π.χ. /error του Spring
                }
                Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
                // Ένα mapping χωρίς μέθοδο δέχεται τα πάντα και δεν θα ελεγχόταν: να δηλώνεται πάντα η μέθοδος.
                assertFalse(methods.isEmpty(), "Mapping without an HTTP method: " + pattern);
                for (RequestMethod method : methods) {
                    endpoints.add(method.name() + " " + normalize(pattern.substring(API_PREFIX.length())));
                }
            }
        }
        return endpoints;
    }

    private static Map<String, Object> loadOpenApi() throws IOException {
        String text = Files.readString(Path.of("docs", "openapi.yaml"), StandardCharsets.UTF_8);
        return new Yaml().load(text);
    }

    @SuppressWarnings("unchecked")
    private static Set<String> documentedEndpoints(Map<String, Object> root) {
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

    /** Μαζεύει κάθε τιμή "$ref" από όλο το έγγραφο. */
    private static void collectRefs(Object node, List<String> refs) {
        if (node instanceof Map<?, ?> map) {
            map.forEach((key, value) -> {
                if ("$ref".equals(key) && value instanceof String ref) {
                    refs.add(ref);
                } else {
                    collectRefs(value, refs);
                }
            });
        } else if (node instanceof List<?> list) {
            list.forEach(item -> collectRefs(item, refs));
        }
    }

    /** Ένα "#/components/schemas/X" ισχύει αν υπάρχει το components → schemas → X. */
    private static boolean resolves(Map<String, Object> root, String ref) {
        if (!ref.startsWith("#/")) {
            return false;
        }
        Object node = root;
        for (String part : ref.substring(2).split("/")) {
            if (!(node instanceof Map<?, ?> map) || !map.containsKey(part)) {
                return false;
            }
            node = map.get(part);
        }
        return true;
    }

    /** Το {id} και το {teamId} θεωρούνται ίδια θέση: μετράει το σχήμα του path, όχι το όνομα. */
    private static String normalize(String path) {
        return path.replaceAll("\\{[^}]+}", "{}");
    }
}
