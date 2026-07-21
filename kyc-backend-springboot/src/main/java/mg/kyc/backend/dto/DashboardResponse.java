package mg.kyc.backend.dto;

/** Réponse de GET /api/dashboard. */
public class DashboardResponse {

    public static class Stats {
        public long total;
        public long actifs;
        public long revoques;
        public DernierEnrole dernier;
    }

    public static class DernierEnrole {
        public String prenom;
        public String nom;
        public String dateEnrolement;

        public DernierEnrole(String prenom, String nom, String dateEnrolement) {
            this.prenom = prenom;
            this.nom = nom;
            this.dateEnrolement = dateEnrolement;
        }
    }

    public static class Services {
        public boolean wallet;
        public boolean issuer;
        public boolean verifier;
    }

    public Stats stats;
    public Services services;
    public boolean issuerReady;
}
