package com.kpssprep.curriculum;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kpssprep.common.NotFoundException;
import com.kpssprep.curriculum.CurriculumDtos.ApplyResult;
import com.kpssprep.curriculum.CurriculumDtos.Preview;
import com.kpssprep.curriculum.CurriculumDtos.SubjectPreview;
import com.kpssprep.curriculum.CurriculumTemplate.SubjectTemplate;
import com.kpssprep.curriculum.CurriculumTemplate.TopicTemplate;
import com.kpssprep.curriculum.SubjectMatcher.Existing;
import com.kpssprep.subject.SubjectDtos.SubjectRequest;
import com.kpssprep.subject.SubjectDtos.TopicRequest;
import com.kpssprep.subject.SubjectDtos.TopicResponse;
import com.kpssprep.subject.SubjectService;
import com.kpssprep.subject.TopicService;
import com.kpssprep.subject.TopicStatus;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Hazır konu şablonlarını (ör. KPSS Lisans GY-GK) kullanıcının derslerine ekler.
 *
 * <p>Kural: hiçbir şey silinmez ya da değiştirilmez. Yalnızca EKSİK konular eklenir; aynı adlı konu zaten
 * varsa atlanır. Bu yüzden işlem tekrar tekrar çalıştırılabilir (idempotent): ikinci seferde 0 konu eklenir.
 */
@Service
public class CurriculumService {

    /** Şablon id → classpath dosyası. Yeni sınav eklemek = yeni bir JSON + bu listeye bir satır. */
    private static final Map<String, String> TEMPLATES = Map.of(
            "kpss-lisans-gygk", "templates/kpss-lisans-gygk.json");

    private final SubjectService subjects;
    private final TopicService topics;
    private final ObjectMapper json;

    public CurriculumService(SubjectService subjects, TopicService topics, ObjectMapper json) {
        this.subjects = subjects;
        this.topics = topics;
        this.json = json;
    }

    CurriculumTemplate load(String id) {
        String path = TEMPLATES.get(id);
        if (path == null) {
            throw new NotFoundException("Konu şablonu bulunamadı: " + id);
        }
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return json.readValue(in, CurriculumTemplate.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Şablon okunamadı: " + path, e);
        }
    }

    @Transactional(readOnly = true)
    public Preview preview(String id) {
        CurriculumTemplate t = load(id);
        List<Existing> existing = existingSubjects();
        List<SubjectPreview> rows = new ArrayList<>();
        for (SubjectTemplate st : t.subjects()) {
            Optional<Existing> match = SubjectMatcher.match(st.aliases(), existing);
            Set<String> have = match.map(m -> topicKeys(m.id())).orElse(Set.of());
            List<String> missing = st.topics().stream().map(TopicTemplate::name)
                    .filter(n -> !have.contains(SubjectMatcher.topicKey(n))).toList();
            rows.add(new SubjectPreview(st.name(), st.questions(), match.map(Existing::id).orElse(null),
                    match.map(Existing::name).orElse(null), missing, st.topics().size() - missing.size()));
        }
        return new Preview(t.id(), t.title(), t.note(), t.checkedOn(), t.sources(), rows);
    }

    /** Tek transaction: bir konu eklenemezse hiçbiri eklenmez. */
    @Transactional
    public ApplyResult apply(String id, boolean createMissingSubjects) {
        CurriculumTemplate t = load(id);
        int created = 0, added = 0, skipped = 0;
        for (SubjectTemplate st : t.subjects()) {
            Optional<Existing> match = SubjectMatcher.match(st.aliases(), existingSubjects());
            long subjectId;
            if (match.isPresent()) {
                subjectId = match.get().id();
            } else if (createMissingSubjects) {
                subjectId = subjects.create(new SubjectRequest(st.name(), st.color(), null)).id();
                created++;
            } else {
                skipped += st.topics().size();
                continue;
            }
            Set<String> have = topicKeys(subjectId);
            int order = have.size();
            for (TopicTemplate tt : st.topics()) {
                if (have.contains(SubjectMatcher.topicKey(tt.name()))) {
                    skipped++;
                    continue;
                }
                topics.create(subjectId, new TopicRequest(tt.name(), TopicStatus.NOT_STARTED, tt.priority(),
                        null, null, null, null, null, order++));
                have.add(SubjectMatcher.topicKey(tt.name()));
                added++;
            }
        }
        return new ApplyResult(created, added, skipped);
    }

    private List<Existing> existingSubjects() {
        return subjects.list().stream().map(s -> new Existing(s.id(), s.name())).toList();
    }

    private Set<String> topicKeys(long subjectId) {
        return topics.list(subjectId, null).stream().map(TopicResponse::name).map(SubjectMatcher::topicKey)
                .collect(Collectors.toCollection(java.util.HashSet::new));
    }
}
