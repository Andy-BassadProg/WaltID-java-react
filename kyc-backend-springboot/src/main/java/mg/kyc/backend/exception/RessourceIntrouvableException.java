package mg.kyc.backend.exception;

/** Levée quand un citoyen/credential n'existe pas -> HTTP 404. */
public class RessourceIntrouvableException extends RuntimeException {
    public RessourceIntrouvableException(String message) {
        super(message);
    }
}
