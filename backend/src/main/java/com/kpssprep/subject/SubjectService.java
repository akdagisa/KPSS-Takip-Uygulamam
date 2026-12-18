package com.kpssprep.subject;

import com.kpssprep.common.ConflictException;
import com.kpssprep.common.CurrentUserProvider;
import com.kpssprep.common.SqlValues;
import com.kpssprep.subject.SubjectDtos.SubjectRequest;
import com.kpssprep.subject.SubjectDtos.SubjectResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SubjectService {

    private static final String DEFAULT_COLOR = "#6366f1";

    private final SubjectRepository repository;
    private final SubjectLookup lookup;
    private final CurrentUserProvider currentUser;

    public SubjectService(SubjectRepository repository, SubjectLookup lookup, CurrentUserProvider currentUser) {
        this.repository = repository;
        this.lookup = lookup;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<SubjectResponse> list() {
        long userId = currentUser.userId();
        Map<Long, long[]> counts = new HashMap<>();
        for (Object[] row : repository.countTopicsBySubject(userId)) {
            counts.put(SqlValues.toLong(row[0]), new long[]{SqlValues.toLong(row[1]), SqlValues.toLong(row[2])});
        }
        return repository.findByUserIdOrderBySortOrderAscNameAsc(userId).stream()
                .map(s -> {
                    long[] c = counts.getOrDefault(s.getId(), new long[]{0, 0});
                    return toResponse(s, c[0], c[1]);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public SubjectResponse get(Long id) {
        return toResponse(lookup.requireSubject(id), 0, 0);
    }

    @Transactional
    public SubjectResponse create(SubjectRequest req) {
        long userId = currentUser.userId();
        String name = req.name().trim();
        if (repository.existsByUserIdAndNameIgnoreCase(userId, name)) {
            throw new ConflictException("Bu isimde bir ders zaten var.");
        }
        Subject s = new Subject();
        s.setUserId(userId);
        apply(s, req, name);
        return toResponse(repository.save(s), 0, 0);
    }

    @Transactional
    public SubjectResponse update(Long id, SubjectRequest req) {
        Subject s = lookup.requireSubject(id);
        String name = req.name().trim();
        if (repository.existsByUserIdAndNameIgnoreCaseAndIdNot(currentUser.userId(), name, id)) {
            throw new ConflictException("Bu isimde bir ders zaten var.");
        }
        apply(s, req, name);
        return toResponse(s, 0, 0);
    }

    /**
     * Ders silinince konuları ve planlı görevleri de silinir (CASCADE); çalışma oturumları
     * silinmez, sadece ders bağlantısı kalkar (toplam çalışma süren kaybolmasın diye).
     * Deneme sonuçlarında kullanılan ders silinemez (RESTRICT) -> 409.
     */
    @Transactional
    public void delete(Long id) {
        Subject s = lookup.requireSubject(id);
        repository.delete(s);
        repository.flush(); // FK hatası burada, anlamlı şekilde yakalanabilecek noktada oluşsun
    }

    private static void apply(Subject s, SubjectRequest req, String trimmedName) {
        s.setName(trimmedName);
        s.setColor(req.color() != null ? req.color() : (s.getColor() != null ? s.getColor() : DEFAULT_COLOR));
        if (req.sortOrder() != null) s.setSortOrder(req.sortOrder());
    }

    private static SubjectResponse toResponse(Subject s, long topicCount, long completed) {
        return new SubjectResponse(s.getId(), s.getName(), s.getColor(), s.getSortOrder(), topicCount, completed);
    }
}
