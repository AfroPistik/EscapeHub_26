
package com.team.puzzle;

import com.team.common.error.ValidationException;
import com.team.external.ExternalQuery;
import com.team.external.ExternalQueryType;
import com.team.external.ExternalResult;
import com.team.external.ExternalSourceRegistry;
import com.team.mission.session.SessionAccessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * E6-S2 T2: αναζήτηση του παίκτη σε εξωτερική πηγή (Wikidata, Open Library) για να λύσει
 * έναν γρίφο external-lookup. Μόνο τα μέλη της ομάδας της session έχουν πρόσβαση.
 * Η απάντηση του γρίφου δεν ελέγχεται εδώ· υποβάλλεται στο {@code /api/sessions/{id}/answers}.
 */


@RestController
@RequestMapping("/api/sessions/{id}/lookup")
class LookupController {

    static final int MAX_TERM_LENGTH = 200;
  

    private final SessionAccessService sessionAccessService;
    private final ExternalSourceRegistry sources;

    LookupController(SessionAccessService sessionAccessService, ExternalSourceRegistry sources) {
        this.sessionAccessService = sessionAccessService;
        this.sources = sources;
    }

    @GetMapping
    LookupResponse lookup(@PathVariable("id") long sessionId,
                          @RequestParam("source") String source,
                          @RequestParam("type") ExternalQueryType type,
                          @RequestParam("term") String term) {
        sessionAccessService.requireMemberAccess(sessionId); // 404 / 403
        String cleanTerm = term == null ? "" : term.strip();
        if (cleanTerm.isEmpty()) {
            throw new ValidationException("Parameter 'term' must not be blank");
        }
        if (cleanTerm.length() > MAX_TERM_LENGTH) {
            throw new ValidationException("Parameter 'term' must be at most " + MAX_TERM_LENGTH + " characters");
        }
        ExternalResult result = sources.get(source).lookup(new ExternalQuery(type, cleanTerm));
        return LookupResponse.from(result);
    }
}
