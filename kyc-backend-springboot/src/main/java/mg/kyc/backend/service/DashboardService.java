package mg.kyc.backend.service;

import mg.kyc.backend.config.WaltIdProperties;
import mg.kyc.backend.dto.DashboardResponse;
import mg.kyc.backend.model.Citoyen;
import mg.kyc.backend.repository.CitoyenRepository;
import mg.kyc.backend.repository.IssuerKeyStore;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

/** Portage de la route index() de app.py (Flask). */
@Service
public class DashboardService {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final CitoyenRepository citoyenRepository;
    private final IssuerKeyStore issuerKeyStore;
    private final WaltIdClient waltIdClient;
    private final WaltIdProperties props;

    public DashboardService(CitoyenRepository citoyenRepository, IssuerKeyStore issuerKeyStore,
                             WaltIdClient waltIdClient, WaltIdProperties props) {
        this.citoyenRepository = citoyenRepository;
        this.issuerKeyStore = issuerKeyStore;
        this.waltIdClient = waltIdClient;
        this.props = props;
    }

    public DashboardResponse construire() {
        DashboardResponse resp = new DashboardResponse();

        List<Citoyen> tous = citoyenRepository.tous();
        DashboardResponse.Stats stats = new DashboardResponse.Stats();
        stats.total = tous.size();
        stats.actifs = citoyenRepository.compterActifs();
        stats.revoques = citoyenRepository.compterRevoques();
        tous.stream()
                .max((a, b) -> a.getDateEnrolement().compareTo(b.getDateEnrolement()))
                .ifPresent(dernier -> stats.dernier = new DashboardResponse.DernierEnrole(
                        dernier.getPrenom(), dernier.getNom(), dernier.getDateEnrolement().format(FORMAT)));
        resp.stats = stats;

        DashboardResponse.Services services = new DashboardResponse.Services();
        if (props.isEnabled()) {
            services.wallet = waltIdClient.ping(props.getWalletBaseUrl());
            services.issuer = waltIdClient.ping(props.getIssuerBaseUrl());
            services.verifier = waltIdClient.ping(props.getVerifierBaseUrl());
        }
        resp.services = services;

        resp.issuerReady = !issuerKeyStore.tout().isEmpty();
        return resp;
    }
}
