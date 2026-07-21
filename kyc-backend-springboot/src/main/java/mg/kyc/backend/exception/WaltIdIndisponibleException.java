package mg.kyc.backend.exception;

/** Levée quand wallet-api / issuer-api / verifier-api (walt.id) est injoignable -> HTTP 502. */
public class WaltIdIndisponibleException extends RuntimeException {
    public WaltIdIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
