package mg.kyc.backend.dto;

public class VerificationResponse {

    public boolean valide;
    public Sujet sujet;
    public String id;
    public String erreur;

    public static class Sujet {
        public String firstName;
        public String lastName;
        public String birthDate;
        public String city;
        public String cin;
        public String niu;
    }

    public static VerificationResponse ok(Sujet sujet, String id) {
        VerificationResponse r = new VerificationResponse();
        r.valide = true;
        r.sujet = sujet;
        r.id = id;
        return r;
    }

    public static VerificationResponse echec(String erreur) {
        VerificationResponse r = new VerificationResponse();
        r.valide = false;
        r.erreur = erreur;
        return r;
    }
}
