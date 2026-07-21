package mg.kyc.backend.controller;

import jakarta.validation.Valid;
import mg.kyc.backend.dto.EnrolementRequest;
import mg.kyc.backend.dto.EnrolementResponse;
import mg.kyc.backend.exception.RessourceIntrouvableException;
import mg.kyc.backend.model.Citoyen;
import mg.kyc.backend.repository.CitoyenRepository;
import mg.kyc.backend.service.EnrolementService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** POST /api/enrolements + GET /api/enrolements/{niu}/carte — voir frontend/.../api/enrolement.js. */
@RestController
@RequestMapping("/api/enrolements")
public class EnrolementController {

    private final EnrolementService enrolementService;
    private final CitoyenRepository citoyenRepository;

    public EnrolementController(EnrolementService enrolementService, CitoyenRepository citoyenRepository) {
        this.enrolementService = enrolementService;
        this.citoyenRepository = citoyenRepository;
    }

    @PostMapping
    public ResponseEntity<EnrolementResponse> creer(@Valid @RequestBody EnrolementRequest req) {
        // agentId : à remplacer par l'identité de l'agent authentifié une fois
        // la sécurité (Spring Security / JWT agent) branchée — voir README.
        EnrolementResponse reponse = enrolementService.enroler(req, "agent-guichet-1");
        return ResponseEntity.status(HttpStatus.CREATED).body(reponse);
    }

    @GetMapping("/{niu}/carte")
    public ResponseEntity<byte[]> telechargerCarte(@PathVariable String niu) {
        Citoyen citoyen = citoyenRepository.parNiu(niu)
                .orElseThrow(() -> new RessourceIntrouvableException("Aucun credential pour le NIU " + niu));

        byte[] contenu = citoyen.getCarteJson().getBytes();
        String nomFichier = "carte_" + niu + ".json";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nomFichier).build().toString())
                .body(contenu);
    }
}
