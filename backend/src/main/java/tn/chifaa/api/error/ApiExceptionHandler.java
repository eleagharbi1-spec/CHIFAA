package tn.chifaa.api.error;

import java.sql.SQLException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Traduit les erreurs en réponses RFC 9457 (application/problem+json).
 *
 * <p>Les règles sont aussi vérifiées par PostgreSQL : on traduit son code d'erreur
 * (SQLSTATE) en statut HTTP, sans jamais renvoyer la requête ni les valeurs reçues.</p>
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handle(ApiException e) {
        return ProblemDetail.forStatusAndDetail(e.status(), e.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class})
    public ProblemDetail handleValidation(Exception e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Données invalides");
    }

    @ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
    public ProblemDetail handleDenied(Exception e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Accès refusé pour ce rôle");
    }

    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail handleDatabase(DataAccessException e) {
        SQLException sql = findSqlException(e);
        String state = sql == null ? null : sql.getSQLState();
        if (state == null) {
            log.error("Erreur d'accès à la base", e);
            return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Base indisponible");
        }
        return switch (state) {
            // Droit refusé par la base, dont l'absence de consentement santé.
            case "42501" -> ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                    "Accès refusé : consentement absent ou droit insuffisant");
            case "23505" -> ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Cet élément existe déjà");
            case "23503" -> ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                    "Élément lié introuvable ou encore utilisé");
            case "23514", "23502", "22P02", "22001", "22007", "22008" ->
                    ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Valeur refusée par les règles du catalogue");
            // RAISE EXCEPTION des fonctions SQL : messages écrits par l'équipe, sans donnée personnelle.
            case "P0001" -> ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, firstLine(sql.getMessage()));
            default -> {
                log.error("Erreur SQL {}", state, e);
                yield ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne");
            }
        };
    }

    private static SQLException findSqlException(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql) {
                return sql;
            }
        }
        return null;
    }

    /** Message PostgreSQL sans le préfixe « ERROR: » ni les lignes de contexte. */
    private static String firstLine(String message) {
        if (message == null) {
            return "Requête refusée";
        }
        String line = message.lines().findFirst().orElse("Requête refusée");
        return line.replaceFirst("^(ERROR|ERREUR):\\s*", "");
    }
}
