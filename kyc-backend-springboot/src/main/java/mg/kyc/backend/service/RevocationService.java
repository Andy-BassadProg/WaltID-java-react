package mg.kyc.backend.service;

import mg.kyc.backend.dto.CitoyenRechercheResponse;
import mg.kyc.backend.dto.RevocationRequest;
import mg.kyc.backend.dto.RevocationResponse;
import mg.kyc.backend.exception.RessourceIntrouvableException;
import mg.kyc.backend.model.Citoyen;
import mg.kyc.backend.repository.CitoyenRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Portage de la route revocation() de app.py : recherche d'un citoyen par
 * NIU/NIN, puis passage de son statut à REVOQUE. Dans une intégration
 * complète, cette opération ajouterait aussi l'identifiant du credential à
 * la liste de révocation walt.id (state/revocation_list.json côté Python) —
 * voir le README, section "Aller plus loin", pour brancher cet appel.
 */
@Service
public class RevocationService {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final CitoyenRepository citoyenRepository;

    public RevocationService(CitoyenRepository citoyenRepository) {
        this.citoyenRepository = citoyenRepository;
    }

    public CitoyenRechercheResponse rechercher(String q) {
        Citoyen c = citoyenRepository.parNiuOuNin(q)
                .orElseThrow(() -> new RessourceIntrouvableException("Aucun citoyen ne correspond à \"" + q + "\""));

        CitoyenRechercheResponse r = new CitoyenRechercheResponse();
        r.niu = c.getNiu();
        r.nin = c.getNin();
        r.nom = c.getNom();
        r.prenom = c.getPrenom();
        r.statut = c.getStatut().name();
        r.dateRevocation = c.getDateRevocation() == null ? null : c.getDateRevocation().format(FORMAT);
        return r;
    }

    public RevocationResponse revoquer(RevocationRequest req) {
        Citoyen c = citoyenRepository.parNiu(req.getNiu())
                .orElseThrow(() -> new RessourceIntrouvableException("Aucun citoyen avec le NIU " + req.getNiu()));

        c.setStatut(Citoyen.StatutCitoyen.REVOQUE);
        c.setDateRevocation(LocalDateTime.now());
        c.setMotifRevocation(req.getMotif());
        citoyenRepository.sauvegarderCitoyen(c);

        return new RevocationResponse(c.getNiu(), c.getStatut().name(), c.getDateRevocation().format(FORMAT));
    }
}
