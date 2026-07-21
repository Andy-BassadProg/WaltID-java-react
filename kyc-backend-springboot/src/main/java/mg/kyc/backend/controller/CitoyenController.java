package mg.kyc.backend.controller;

import mg.kyc.backend.dto.CitoyenRechercheResponse;
import mg.kyc.backend.service.RevocationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/citoyens/recherche?q=... — voir frontend/.../api/revocation.js. */
@RestController
@RequestMapping("/api/citoyens")
public class CitoyenController {

    private final RevocationService revocationService;

    public CitoyenController(RevocationService revocationService) {
        this.revocationService = revocationService;
    }

    @GetMapping("/recherche")
    public CitoyenRechercheResponse rechercher(@RequestParam String q) {
        return revocationService.rechercher(q);
    }
}
