package mg.kyc.backend.dto;

import java.util.List;

/** Corps d'erreur générique : { "message": string, "erreurs": string[] }. */
public class ErrorResponse {

    private String message;
    private List<String> erreurs;

    public ErrorResponse(String message) {
        this.message = message;
    }

    public ErrorResponse(String message, List<String> erreurs) {
        this.message = message;
        this.erreurs = erreurs;
    }

    public String getMessage() { return message; }
    public List<String> getErreurs() { return erreurs; }
}
