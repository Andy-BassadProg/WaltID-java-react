package mg.kyc.backend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mg.kyc.backend.dto.VerificationResponse;
import mg.kyc.backend.service.VerificationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * POST /api/verifications (multipart/form-data) — voir
 * frontend/.../api/verification.js. Accepte soit un champ "fichier" (le
 * .json téléchargé à l'enrôlement, contenant credential_jwt), soit un champ
 * "jwt" (jeton collé directement). Vérification 100% locale : voir
 * VerificationService (portage de verifier_offline_final.py).
 */
@RestController
@RequestMapping("/api/verifications")
public class VerificationController {

    private final VerificationService verificationService;
    private final ObjectMapper mapper = new ObjectMapper();

    public VerificationController(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @PostMapping(consumes = "multipart/form-data")
    public VerificationResponse verifier(
            @RequestParam(value = "fichier", required = false) MultipartFile fichier,
            @RequestParam(value = "jwt", required = false) String jwt) throws IOException {

        String jeton = jwt;
        if ((jeton == null || jeton.isBlank()) && fichier != null && !fichier.isEmpty()) {
            String contenu = new String(fichier.getBytes(), StandardCharsets.UTF_8);
            try {
                JsonNode node = mapper.readTree(contenu);
                jeton = node.has("credential_jwt") ? node.get("credential_jwt").asText()
                        : node.has("document") ? node.get("document").asText()
                        : contenu; // au cas où le fichier ne contient que le JWT brut
            } catch (Exception e) {
                jeton = contenu.trim(); // fichier = JWT brut, non enveloppé en JSON
            }
        }

        return verificationService.verifier(jeton);
    }
}
