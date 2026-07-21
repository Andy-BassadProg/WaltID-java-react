package mg.kyc.backend.exception;

import java.util.List;

/** Levée quand la validation métier (au-delà de @Valid) échoue -> HTTP 400. */
public class ValidationMetierException extends RuntimeException {
    private final List<String> erreurs;

    public ValidationMetierException(String message, List<String> erreurs) {
        super(message);
        this.erreurs = erreurs;
    }

    public List<String> getErreurs() { return erreurs; }
}
