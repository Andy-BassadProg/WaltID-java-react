package mg.kyc.backend.controller;

import jakarta.validation.Valid;
import mg.kyc.backend.dto.RevocationRequest;
import mg.kyc.backend.dto.RevocationResponse;
import mg.kyc.backend.service.RevocationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** POST /api/revocations — voir frontend/.../api/revocation.js. */
@RestController
@RequestMapping("/api/revocations")
public class RevocationController {

    private final RevocationService revocationService;

    public RevocationController(RevocationService revocationService) {
        this.revocationService = revocationService;
    }

    @PostMapping
    public RevocationResponse revoquer(@Valid @RequestBody RevocationRequest req) {
        return revocationService.revoquer(req);
    }
}
