package mg.kyc.backend.dto;

import java.util.Map;

/** Réponse de POST /api/enrolements — { citoyen, credentialId, fichier }. */
public class EnrolementResponse {

    private Map<String, Object> citoyen;
    private String credentialId;
    private String fichier;

    public EnrolementResponse(Map<String, Object> citoyen, String credentialId, String fichier) {
        this.citoyen = citoyen;
        this.credentialId = credentialId;
        this.fichier = fichier;
    }

    public Map<String, Object> getCitoyen() { return citoyen; }
    public String getCredentialId() { return credentialId; }
    public String getFichier() { return fichier; }
}
