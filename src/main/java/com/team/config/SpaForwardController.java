package com.team.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Οι διαδρομές του React Router (BrowserRouter) δεν υπάρχουν ως αρχεία. Σε refresh ή άμεσο
 * άνοιγμα (π.χ. /sessions/5) προωθούνται στο index.html του χτισμένου frontend.
 * Οι διαδρομές πρέπει να ταιριάζουν με το frontend/src/App.jsx και το panels/registry.jsx.
 */
@Controller
class SpaForwardController {

    @GetMapping({"/login", "/register", "/teams", "/teams/**", "/sessions/**"})
    String forwardToIndex() {
        return "forward:/index.html";
    }
}