package com.kpssprep.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tüm hataları RFC 7807 ProblemDetail formatında döndürür.
 * Controller'lar try/catch yazmaz; hata -> HTTP durum eşlemesi tek yerde yapılır.
 *
 * HIGHEST_PRECEDENCE: spring.mvc.problemdetails.enabled=true, Spring Boot'un kendi ProblemDetailsExceptionHandler'ını
 * da kaydeder. Sıra belirtilmezse doğrulama hatalarını o yakalar ve alan bazlı "errors" kaybolur.
 * Bizim handler'ımız önce denenir; yakalamadığımız framework hataları yine Spring Boot'unkine düşer.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** DB constraint adı -> kullanıcıya gösterilecek anlamlı mesaj. */
    private static final Map<String, String> CONSTRAINT_MESSAGES = Map.ofEntries(
            Map.entry("ux_subject_user_name", "Bu isimde bir ders zaten var."),
            Map.entry("ux_topic_subject_name", "Bu derste aynı isimde bir konu zaten var."),
            Map.entry("ex_session_no_overlap", "Bu zaman aralığı başka bir çalışma oturumuyla çakışıyor."),
            Map.entry("ux_session_one_running", "Zaten çalışan bir kronometre var."),
            Map.entry("study_session_client_request_id_key", "Bu oturum zaten kaydedildi."),
            Map.entry("ux_exam_type_user_name", "Bu isimde bir sınav türü zaten var."),
            Map.entry("mock_exam_exam_type_id_fkey", "Bu sınav türü kayıtlı denemelerde kullanılıyor."),
            Map.entry("mock_exam_result_subject_id_fkey",
                    "Bu ders deneme sonuçlarında kullanılıyor. Önce ilgili denemeleri silin veya düzenleyin."),
            Map.entry("ux_result_exam_subject", "Bir denemede aynı ders iki kez girilemez."),
            Map.entry("ck_event_verified_needs_source", "\"Doğrulandı\" olarak işaretlemek için resmî kaynak bağlantısı gerekli."),
            Map.entry("ck_event_source_url", "Kaynak bağlantısı http:// veya https:// ile başlamalı."),
            Map.entry("ck_event_range", "Bitiş tarihi başlangıç tarihinden önce olamaz.")
    );

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail handleNotFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Kayıt bulunamadı", ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail handleConflict(ConflictException ex) {
        return problem(HttpStatus.CONFLICT, "Çakışma", ex.getMessage());
    }

    @ExceptionHandler(BusinessRuleException.class)
    ProblemDetail handleBusinessRule(BusinessRuleException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Geçersiz işlem", ex.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    ProblemDetail handleForbidden(ForbiddenException ex) {
        return problem(HttpStatus.FORBIDDEN, "Yetki yok", ex.getMessage());
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    ProblemDetail handleUnavailable(ServiceUnavailableException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "Servis kullanılamıyor", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        ProblemDetail pd = problem(HttpStatus.BAD_REQUEST, "Doğrulama hatası", "Bazı alanlar geçersiz.");
        pd.setProperty("errors", errors);
        return pd;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail handleBadInput(Exception ex) {
        return problem(HttpStatus.BAD_REQUEST, "Hatalı istek", "İstek gövdesi veya parametre biçimi hatalı.");
    }

    /**
     * Servis katmanı kontrollerini aşan durumlar (ör. iki eşzamanlı istek) DB kısıtlarına takılır.
     * Bunları 500 yerine anlamlı bir 409'a çeviriyoruz.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleIntegrity(DataIntegrityViolationException ex) {
        String raw = String.valueOf(ex.getMostSpecificCause().getMessage());
        for (Map.Entry<String, String> e : CONSTRAINT_MESSAGES.entrySet()) {
            if (raw.contains(e.getKey())) {
                return problem(HttpStatus.CONFLICT, "Veri bütünlüğü", e.getValue());
            }
        }
        log.warn("Eşlenmemiş veri bütünlüğü hatası: {}", raw);
        return problem(HttpStatus.CONFLICT, "Veri bütünlüğü", "Kayıt veri bütünlüğü kurallarını ihlal ediyor.");
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setTitle(title);
        return pd;
    }
}
