package com.kpssprep.common;

import com.kpssprep.subject.SubjectController;
import com.kpssprep.subject.SubjectService;
import com.kpssprep.subject.TopicService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regresyon testi: spring.mvc.problemdetails.enabled=true iken Spring Boot'un kendi handler'ı
 * doğrulama hatalarını bizden önce yakalıyordu ve alan bazlı "errors" kayboluyordu.
 * Docker gerektirmez; sadece web katmanını gerçek yapılandırmayla ayağa kaldırır.
 */
@WebMvcTest(SubjectController.class)
@AutoConfigureMockMvc(addFilters = false) // giriş kontrolü burada konu dışı (bkz. AuthIntegrationTest)
class ValidationErrorResponseTest {

    @Autowired MockMvc mvc;
    @MockitoBean SubjectService subjects;
    @MockitoBean TopicService topics;

    @Test
    void validationErrorsContainFieldMessages() throws Exception {
        mvc.perform(post("/api/subjects").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"color\":\"kırmızı\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Doğrulama hatası"))
                .andExpect(jsonPath("$.errors.name").value("Ders adı boş olamaz"))
                .andExpect(jsonPath("$.errors.color").exists());
    }

    @Test
    void malformedJsonIsReadable400() throws Exception {
        mvc.perform(post("/api/subjects").contentType(MediaType.APPLICATION_JSON).content("{bozuk"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Hatalı istek"));
    }
}
