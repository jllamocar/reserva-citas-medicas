package com.mitocode.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

//Extiende ResponseEntityExceptionHandler para que los errores propios de Spring MVC
//(JSON mal formado, 405, 415, 404 de recurso, tipo de parametro invalido, etc.) conserven su status 4xx
@RestControllerAdvice
public class ResponseExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<CustomErrorTemplate> handleDefaultExceptions(Exception ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
    }

    @ExceptionHandler(ModelNotFoundException.class)
    public ResponseEntity<CustomErrorTemplate> handleModelNotFoundException(ModelNotFoundException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    //Se tipa como RuntimeException porque se registra para ArithmeticException y NumberFormatException
    @ExceptionHandler({ArithmeticException.class, NumberFormatException.class})
    public ResponseEntity<CustomErrorTemplate> handleArithmeticException(RuntimeException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    //Violaciones de integridad (FK, unique, not null) -> 409 sin exponer el SQL original
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<CustomErrorTemplate> handleDataIntegrityViolationException(DataIntegrityViolationException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), "DATA INTEGRITY VIOLATION", request.getDescription(false));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @ExceptionHandler(InvalidPhotoException.class)
    public ResponseEntity<CustomErrorTemplate> handleInvalidPhotoException(InvalidPhotoException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(error);
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    public ResponseEntity<CustomErrorTemplate> handleInvalidDateRangeException(InvalidDateRangeException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    //El fallo es de Supabase, no del cliente: 502 sin exponer la respuesta original
    @ExceptionHandler(PhotoUploadException.class)
    public ResponseEntity<CustomErrorTemplate> handlePhotoUploadException(PhotoUploadException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
    }

    //Falta ANTHROPIC_API_KEY: el asistente no esta disponible, no es un error del cliente
    @ExceptionHandler(MedibotUnavailableException.class)
    public ResponseEntity<CustomErrorTemplate> handleMedibotUnavailableException(MedibotUnavailableException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(error);
    }

    //El fallo es de la API de Claude, no del cliente: 502 sin exponer la respuesta original
    @ExceptionHandler(MedibotException.class)
    public ResponseEntity<CustomErrorTemplate> handleMedibotException(MedibotException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), ex.getMessage(), request.getDescription(false));
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
    }

    //Multipart mal formado (por ejemplo sin boundary) -> 400; sin este handler caeria en el 500 generico
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<CustomErrorTemplate> handleMultipartException(MultipartException ex, WebRequest request){
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), "INVALID MULTIPART REQUEST", request.getDescription(false));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    //Se sobrescribe para responder el 413 con CustomErrorTemplate: lo lanzan Tomcat (limites multipart) y MedicServiceImpl
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), "FILE SIZE EXCEEDS THE ALLOWED LIMIT", request.getDescription(false));
        return ResponseEntity.status(status).body(error);
    }

    //Se sobrescribe el handler de ResponseEntityExceptionHandler (no se usa @ExceptionHandler para evitar ambiguedad)
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(","));

        CustomErrorTemplate error = new CustomErrorTemplate(LocalDateTime.now(), msg, request.getDescription(false));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }
}
