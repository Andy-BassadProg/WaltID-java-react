package mg.kyc.backend.dto;

/** Un élément de GET /api/registre. */
public class RegistreEntry {
    public String niu;
    public String nin;
    public String nom;
    public String prenom;
    public String credentialId;
    public String dateEnrolement;
    public String agentId;
    public String statut; // "ACTIF" | "REVOQUE"
}
