package com.charles.calendrierfoyer.web;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Traduit toute erreur en reponse JSON {"error": "message lisible"} avec un code HTTP
 * adapte, et la journalise avec la requete concernee (methode, chemin, parametres).
 * Les erreurs attendues (4xx) sont loguees en WARN sans pile ; les pannes (base
 * injoignable, erreur inattendue) en ERROR avec la pile. Aucune trace n'est renvoyee
 * au client.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    static final String DATABASE_UNAVAILABLE =
            "La base de donnees est momentanement indisponible. Reessaie dans un instant.";
    static final String UNEXPECTED = "Erreur interne inattendue. Reessaie dans un instant.";

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(EntityNotFoundException ex, HttpServletRequest request) {
        return expected(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(
            IllegalArgumentException ex, HttpServletRequest request) {
        return expected(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    /** Champ manquant ou invalide dans le corps (@Valid) : on liste les champs en cause. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleInvalidBody(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        String fields = ex.getBindingResult().getFieldErrors().stream()
                .map(ApiExceptionHandler::describe)
                .sorted()
                .collect(Collectors.joining(", "));
        String message = fields.isEmpty() ? "Saisie invalide." : "Saisie invalide : " + fields + ".";
        return expected(HttpStatus.BAD_REQUEST, message, request);
    }

    /** JSON mal forme, date illisible, valeur d'enumeration inconnue... */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleUnreadableBody(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.warn(
                "Corps illisible pour {} : {}",
                describe(request),
                ex.getMostSpecificCause().getMessage());
        return body(HttpStatus.BAD_REQUEST, "Requete illisible : donnees mal formees ou valeur inconnue.");
    }

    /** Ex: /api/events/abc ou ?from=pas-une-date. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return expected(
                HttpStatus.BAD_REQUEST, "Parametre '" + ex.getName() + "' invalide : " + ex.getValue(), request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, String>> handleMissingParameter(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        return expected(HttpStatus.BAD_REQUEST, "Parametre '" + ex.getParameterName() + "' manquant.", request);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, String>> handleMissingPart(
            MissingServletRequestPartException ex, HttpServletRequest request) {
        return expected(HttpStatus.BAD_REQUEST, "Fichier '" + ex.getRequestPartName() + "' manquant.", request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleTooLarge(
            MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return expected(HttpStatus.PAYLOAD_TOO_LARGE, "Fichier trop lourd.", request);
    }

    /**
     * Contrainte de la base violee malgre les verifications du service (ex: deux
     * personnes enregistrees en meme temps avec la meme couleur).
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleConflict(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn(
                "Contrainte de la base violee pour {} : {}",
                describe(request),
                ex.getMostSpecificCause().getMessage());
        return body(
                HttpStatus.CONFLICT,
                "Enregistrement refuse : il entre en conflit avec une donnee existante. Recharge la page et reessaie.");
    }

    /** Base injoignable, pool de connexions epuise, requete trop longue : 503 plutot qu'une 500 generique. */
    @ExceptionHandler({
        CannotCreateTransactionException.class,
        DataAccessResourceFailureException.class,
        TransientDataAccessException.class,
        QueryTimeoutException.class
    })
    public ResponseEntity<Map<String, String>> handleDatabaseUnavailable(Exception ex, HttpServletRequest request) {
        log.error("Base de donnees indisponible pendant {}", describe(request), ex);
        return body(HttpStatus.SERVICE_UNAVAILABLE, DATABASE_UNAVAILABLE);
    }

    /**
     * Tout le reste. Les exceptions de Spring MVC qui portent deja leur code (route
     * inconnue 404, methode non supportee 405, type de contenu 415...) le gardent ;
     * les autres deviennent une 500 au message generique, la pile restant dans les logs.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex, HttpServletRequest request) {
        if (ex instanceof ErrorResponse errorResponse
                && errorResponse.getStatusCode().is4xxClientError()) {
            HttpStatusCode status = errorResponse.getStatusCode();
            String detail = status.value() == HttpStatus.NOT_FOUND.value()
                    ? "Adresse inconnue : " + request.getRequestURI()
                    : errorResponse.getBody().getDetail();
            return expected(status, detail != null ? detail : "Requete invalide.", request);
        }
        log.error("Erreur inattendue pendant {}", describe(request), ex);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED);
    }

    private static ResponseEntity<Map<String, String>> expected(
            HttpStatusCode status, String message, HttpServletRequest request) {
        log.warn("{} {} : {}", status.value(), describe(request), message);
        return body(status, message);
    }

    private static ResponseEntity<Map<String, String>> body(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message == null ? "Requete invalide." : message));
    }

    private static String describe(FieldError error) {
        return error.getField() + " (" + error.getDefaultMessage() + ")";
    }

    /** "GET /api/events?from=2026-03-01&to=2026-03-31" */
    static String describe(HttpServletRequest request) {
        String query = request.getQueryString();
        return request.getMethod() + " " + request.getRequestURI() + (query == null ? "" : "?" + query);
    }
}
