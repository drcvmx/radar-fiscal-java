package com.radar.fiscal.shared.api;

import com.radar.fiscal.cfdi.application.CfdiAdmissionService;
import com.radar.fiscal.efos.application.EfosImportThrottledException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badRequest(IllegalArgumentException ex) {
        ProblemDetail detail=ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,ex.getMessage());
        detail.setTitle("Solicitud inválida"); return detail;
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    public ProblemDetail invalidRequest(Exception ex) {
        ProblemDetail detail=ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Revisa el JSON y los campos requeridos de la solicitud");
        detail.setTitle("Solicitud inválida"); return detail;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail uploadTooLarge(MaxUploadSizeExceededException ex) {
        ProblemDetail detail=ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE,"El archivo XML excede el límite de 5 MB");
        detail.setTitle("Archivo demasiado grande"); return detail;
    }

    @ExceptionHandler(EfosImportThrottledException.class)
    public ProblemDetail handleEfosImportThrottled(EfosImportThrottledException ex) {
        ProblemDetail detail = ProblemDetail.forStatus(HttpStatus.TOO_MANY_REQUESTS);
        detail.setTitle("Demasiadas solicitudes");
        detail.setDetail("Por favor espera hasta " + ex.getNextAllowedAt() + " para volver a intentar.");
        detail.setProperty("lastAttemptAt", ex.getLastAttemptAt());
        detail.setProperty("nextAllowedAt", ex.getNextAllowedAt());
        return detail;
    }

    @ExceptionHandler(CfdiAdmissionService.CfdiAdmissionRejectedException.class)
    public ProblemDetail handleCfdiAdmission(CfdiAdmissionService.CfdiAdmissionRejectedException ex) {
        HttpStatus status = ex.getStatus() == 503 ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.TOO_MANY_REQUESTS;
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        detail.setTitle(status == HttpStatus.SERVICE_UNAVAILABLE ? "Servicio SAT saturado" : "Límite CFDI alcanzado");
        return detail;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail serverError(Exception ex) {
        ProblemDetail detail=ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,"Error interno al procesar la solicitud");
        detail.setTitle("Error del servidor"); return detail;
    }
}
