package mg.kyc.backend.dto;

/** Réponse de GET /api/citoyens/recherche. */
public class CitoyenRechercheResponse {
    public String niu;
    public String nin;
    public String nom;
    public String prenom;
    public String statut;
    public String dateRevocation;
}
