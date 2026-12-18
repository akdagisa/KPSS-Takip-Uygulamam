package com.kpssprep.curriculum;

import java.util.List;

public final class CurriculumDtos {

    private CurriculumDtos() {
    }

    public record SubjectPreview(String templateName, String questions, Long matchedSubjectId, String matchedSubjectName,
                                 List<String> newTopics, int alreadyExisting) {}

    public record Preview(String id, String title, String note, String checkedOn, List<String> sources,
                          List<SubjectPreview> subjects) {}

    /** createMissingSubjects: eşleşmeyen dersler (ör. Geometri) yeni ders olarak açılsın mı? */
    public record ApplyRequest(boolean createMissingSubjects) {}

    public record ApplyResult(int createdSubjects, int addedTopics, int skippedTopics) {}
}
