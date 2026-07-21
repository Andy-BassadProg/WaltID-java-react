package mg.kyc.backend.service;

import mg.kyc.backend.dto.RegistreEntry;
import mg.kyc.backend.model.Citoyen;
import mg.kyc.backend.repository.CitoyenRepository;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class RegistreService {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final CitoyenRepository citoyenRepository;

    public RegistreService(CitoyenRepository citoyenRepository) {
        this.citoyenRepository = citoyenRepository;
    }

    public List<RegistreEntry> lister(String q) {
        return citoyenRepository.rechercher(q).stream().map(this::versEntry).toList();
    }

    private RegistreEntry versEntry(Citoyen c) {
        RegistreEntry e = new RegistreEntry();
        e.niu = c.getNiu();
        e.nin = c.getNin();
        e.nom = c.getNom();
        e.prenom = c.getPrenom();
        e.credentialId = c.getCredentialId();
        e.dateEnrolement = c.getDateEnrolement() == null ? null : c.getDateEnrolement().format(FORMAT);
        e.agentId = c.getAgentId();
        e.statut = c.getStatut().name();
        return e;
    }
}
