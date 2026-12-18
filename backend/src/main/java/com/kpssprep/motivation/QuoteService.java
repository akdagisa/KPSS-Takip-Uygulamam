package com.kpssprep.motivation;

import com.kpssprep.common.BusinessRuleException;
import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.NotFoundException;
import com.kpssprep.motivation.QuoteDtos.CreateQuoteRequest;
import com.kpssprep.motivation.QuoteDtos.DailyQuoteResponse;
import com.kpssprep.motivation.QuoteDtos.QuoteResponse;
import com.kpssprep.settings.SettingsService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class QuoteService {

    private final QuoteRepository repository;
    private final CurrentUserProvider currentUser;
    private final SettingsService settings;
    private final NamedParameterJdbcTemplate jdbc;

    public QuoteService(QuoteRepository repository, CurrentUserProvider currentUser, SettingsService settings,
                        NamedParameterJdbcTemplate jdbc) {
        this.repository = repository;
        this.currentUser = currentUser;
        this.settings = settings;
        this.jdbc = jdbc;
    }

    /** Bugünün sözü. "Bugün" kullanıcının saat dilimine göre hesaplanır (Ayarlar → saat dilimi). */
    @Transactional(readOnly = true)
    public DailyQuoteResponse today() {
        LocalDate today = settings.today();
        var quote = DailyQuotePicker.pick(
                repository.findByUserIdOrderBySortOrderAscIdAsc(currentUser.userId()), enabledCategories(), today);
        return new DailyQuoteResponse(today, quote.map(QuoteResponse::from).orElse(null));
    }

    @Transactional(readOnly = true)
    public List<QuoteResponse> list() {
        return repository.findByUserIdOrderBySortOrderAscIdAsc(currentUser.userId()).stream()
                .map(QuoteResponse::from).toList();
    }

    @Transactional
    public QuoteResponse create(CreateQuoteRequest req) {
        Long userId = currentUser.userId();
        String text = req.text().strip();
        if (repository.existsByUserIdAndText(userId, text)) {
            throw new ConflictException("Bu söz zaten listede var.");
        }
        Quote q = Quote.userQuote(userId, repository.maxSortOrder(userId) + 1, req.category(), text, req.source().strip());
        return QuoteResponse.from(repository.save(q));
    }

    @Transactional
    public QuoteResponse setActive(Long id, boolean active) {
        Quote q = find(id);
        q.setActive(active);
        return QuoteResponse.from(q);
    }

    /** Hazır sözler silinmez (bir sonraki kurulumda yine gelirlerdi); yalnızca kapatılır. */
    @Transactional
    public void delete(Long id) {
        Quote q = find(id);
        if (q.isBuiltin()) {
            throw new BusinessRuleException("Hazır sözler silinemez; istemiyorsan kapatabilirsin.");
        }
        repository.delete(q);
    }

    // ------------------------------------------------------------ tür ayarı (user_settings.quote_categories)

    @Transactional(readOnly = true)
    public Set<QuoteCategory> enabledCategories() {
        String csv = jdbc.queryForObject("select quote_categories from user_settings where user_id = :u",
                new MapSqlParameterSource("u", currentUser.userId()), String.class);
        return parse(csv);
    }

    @Transactional
    public Set<QuoteCategory> updateCategories(Set<QuoteCategory> categories) {
        jdbc.update("update user_settings set quote_categories = :c, updated_at = now() where user_id = :u",
                new MapSqlParameterSource("u", currentUser.userId()).addValue("c", format(categories)));
        return enabledCategories();
    }

    /** "AYET,SOZ" → {AYET, SOZ}. Tanınmayan değerler (eski/bozuk veri) sessizce atlanır. */
    static Set<QuoteCategory> parse(String csv) {
        Set<QuoteCategory> result = EnumSet.noneOf(QuoteCategory.class);
        if (csv == null || csv.isBlank()) {
            return result;
        }
        Arrays.stream(csv.split(",")).map(String::strip).forEach(name -> {
            try {
                result.add(QuoteCategory.valueOf(name));
            } catch (IllegalArgumentException ignored) {
                // bilinmeyen tür: yok say
            }
        });
        return result;
    }

    /** Sıra sabit (enum sırası): aynı küme hep aynı metne dönüşür. */
    static String format(Set<QuoteCategory> categories) {
        return categories.stream().sorted().map(Enum::name).collect(Collectors.joining(","));
    }

    private Quote find(Long id) {
        return repository.findByIdAndUserId(id, currentUser.userId())
                .orElseThrow(() -> NotFoundException.of("Söz", id));
    }
}
