package mg.kyc.backend.exception;

import jakarta.validation.ConstraintViolationException;
import mg.kyc.backend.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

/**
 * Centralise la traduction des exceptions métier en réponses HTTP, pour que
 * chaque contrôleur reste concentré sur son scénario "nominal" et que le
 * front reçoive toujours le format { message, erreurs } documenté dans
 * enrolement.js / revocation.js / verification.js.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBeanValidation(MethodArgumentNotValidException ex) {
        List<String> champs = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField())
                .toList();
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("Champs obligatoires manquants ou invalides", champs));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        return ResponseEntity.badRequest().body(new ErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(ValidationMetierException.class)
    public ResponseEntity<ErrorResponse> handleValidationMetier(ValidationMetierException ex) {
        return ResponseEntity.badRequest().body(new ErrorResponse(ex.getMessage(), ex.getErreurs()));
    }

    @ExceptionHandler(RessourceIntrouvableException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(RessourceIntrouvableException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(WaltIdIndisponibleException.class)
    public ResponseEntity<ErrorResponse> handleWaltIdDown(WaltIdIndisponibleException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(new ErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("Erreur interne : " + ex.getMessage()));
    }
}
