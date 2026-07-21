package mg.kyc.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import mg.kyc.backend.config.WaltIdProperties;
import mg.kyc.backend.dto.EnrolementRequest;
import mg.kyc.backend.dto.EnrolementResponse;
import mg.kyc.backend.exception.ValidationMetierException;
import mg.kyc.backend.model.Citoyen;
import mg.kyc.backend.repository.CitoyenRepository;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Portage de la fonction enrolement() de l'app.py Flask historique :
 * validation -> génération NIU -> hash photo/empreinte (simulés) ->
 * émission + réception du credential via walt.id -> écriture au registre.
 */
@Service
public class EnrolementService {

    private final CitoyenRepository citoyenRepository;
    private final WaltIdClient waltIdClient;
    private final WaltIdProperties waltIdProperties;
    private final SecureRandom random = new SecureRandom();
    private final ObjectMapper mapper = new ObjectMapper();

    public EnrolementService(CitoyenRepository citoyenRepository, WaltIdClient waltIdClient, WaltIdProperties waltIdProperties) {
        this.citoyenRepository = citoyenRepository;
        this.waltIdClient = waltIdClient;
        this.waltIdProperties = waltIdProperties;
    }

    public EnrolementResponse enroler(EnrolementRequest req, String agentId) {
        List<String> erreurs = new ArrayList<>();
        if (isBlank(req.getPrenom())) erreurs.add("prenom");
        if (isBlank(req.getNom())) erreurs.add("nom");
        if (isBlank(req.getNin())) erreurs.add("nin");
        if (isBlank(req.getDateNaissance())) erreurs.add("dateNaissance");
        if (req.getBiometrieConfirmee() == null || !req.getBiometrieConfirmee()) erreurs.add("biometrieConfirmee");
        if (!erreurs.isEmpty()) {
            throw new ValidationMetierException("Champs obligatoires manquants ou biométrie non confirmée", erreurs);
        }

        String niu = genererNiuUnique();
        String photoHash = hashSimule("photo:" + niu + ":" + System.nanoTime());
        String empreinteHash = hashSimule("empreinte:" + niu + ":" + random.nextLong());

        // credentialSubject envoyé à l'issuer walt.id — noms de champs alignés
        // avec ceux lus par verifier_offline_final.py (firstName, lastName, birthDate, city, cin, niu)
        Map<String, Object> credentialSubject = new LinkedHashMap<>();
        credentialSubject.put("firstName", req.getPrenom());
        credentialSubject.put("lastName", req.getNom());
        credentialSubject.put("birthDate", req.getDateNaissance());
        credentialSubject.put("city", req.getLieuNaissance());
        credentialSubject.put("cin", req.getNin());
        credentialSubject.put("niu", niu);
        credentialSubject.put("nationalite", req.getNationalite());
        credentialSubject.put("genre", req.getGenre());

        Map<String, String> credential;
        if (waltIdProperties.isEnabled()) {
            credential = waltIdClient.emettreCredential(credentialSubject);
        } else {
            // Mode dégradé : pas d'appel réseau, credential simulé (utile en démo sans docker walt.id)
            credential = Map.of("credentialId", "urn:uuid:sim-" + niu, "credentialJwt", "");
        }

        Citoyen citoyen = new Citoyen();
        citoyen.setNiu(niu);
        citoyen.setNin(req.getNin());
        citoyen.setNom(req.getNom());
        citoyen.setPrenom(req.getPrenom());
        citoyen.setDateNaissance(req.getDateNaissance());
        citoyen.setLieuNaissance(req.getLieuNaissance());
        citoyen.setNationalite(req.getNationalite());
        citoyen.setGenre(req.getGenre());
        citoyen.setPere(req.getPere());
        citoyen.setMere(req.getMere());
        citoyen.setProfession(req.getProfession());
        citoyen.setAdresse(req.getAdresse());
        citoyen.setDocument(req.getDocument());
        citoyen.setNumDocument(req.getNumDocument());
        citoyen.setPhotoHash(photoHash);
        citoyen.setEmpreinteHash(empreinteHash);
        citoyen.setCredentialId(credential.get("credentialId"));
        citoyen.setCredentialJwt(credential.get("credentialJwt"));
        citoyen.setDateEnrolement(LocalDateTime.now());
        citoyen.setAgentId(agentId);
        citoyen.setStatut(Citoyen.StatutCitoyen.ACTIF);

        Map<String, Object> citoyenJson = new LinkedHashMap<>(credentialSubject);
        citoyenJson.put("niu", niu);
        citoyenJson.put("photoHash", photoHash);
        citoyenJson.put("empreinteHash", empreinteHash);
        citoyenJson.put("pere", req.getPere());
        citoyenJson.put("mere", req.getMere());
        citoyenJson.put("profession", req.getProfession());
        citoyenJson.put("adresse", req.getAdresse());
        citoyenJson.put("document", req.getDocument());
        citoyenJson.put("numDocument", req.getNumDocument());

        // Le fichier téléchargeable embarque le JWT du credential : c'est ce
        // fichier que l'agent de vérification réutilisera hors-ligne
        // (POST /api/verifications, champ "fichier"), à l'image de
        // demo_citoyen.json consommé par verifier_offline_final.py.
        Map<String, Object> carte = new LinkedHashMap<>();
        carte.put("credential_jwt", credential.get("credentialJwt"));
        carte.put("credentialId", citoyen.getCredentialId());
        carte.put("citoyen", citoyenJson);
        try {
            citoyen.setCarteJson(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(carte));
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de sérialiser la carte du citoyen", e);
        }
        citoyenRepository.sauvegarderCitoyen(citoyen);

        String nomFichier = "carte_" + niu + ".json";
        return new EnrolementResponse(citoyenJson, citoyen.getCredentialId(), nomFichier);
    }

    private String genererNiuUnique() {
        String niu;
        do {
            String annee = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yy"));
            int suffixe = 100000 + random.nextInt(900000); // 6 chiffres
            niu = "MG" + annee + suffixe;
        } while (citoyenRepository.parNiu(niu).isPresent());
        return niu;
    }

    /** Hash SHA-256 simulant l'empreinte d'une donnée biométrique (aucune donnée brute n'est stockée). */
    private String hashSimule(String source) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(source.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
