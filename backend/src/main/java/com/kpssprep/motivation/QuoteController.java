package com.kpssprep.motivation;

import com.kpssprep.motivation.QuoteDtos.ActiveRequest;
import com.kpssprep.motivation.QuoteDtos.CategoriesDto;
import com.kpssprep.motivation.QuoteDtos.CreateQuoteRequest;
import com.kpssprep.motivation.QuoteDtos.DailyQuoteResponse;
import com.kpssprep.motivation.QuoteDtos.QuoteResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/quotes")
public class QuoteController {

    private final QuoteService service;

    public QuoteController(QuoteService service) {
        this.service = service;
    }

    @GetMapping("/today")
    public DailyQuoteResponse today() {
        return service.today();
    }

    @GetMapping
    public List<QuoteResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public QuoteResponse create(@Valid @RequestBody CreateQuoteRequest request) {
        return service.create(request);
    }

    @PatchMapping("/{id}")
    public QuoteResponse setActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest request) {
        return service.setActive(id, request.active());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/categories")
    public CategoriesDto categories() {
        return new CategoriesDto(service.enabledCategories());
    }

    @PutMapping("/categories")
    public CategoriesDto updateCategories(@Valid @RequestBody CategoriesDto request) {
        return new CategoriesDto(service.updateCategories(request.categories()));
    }
}
