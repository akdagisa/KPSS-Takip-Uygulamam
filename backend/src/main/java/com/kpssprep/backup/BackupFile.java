package com.kpssprep.backup;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Yedek dosyasının biçimi (sürümlü). Kayıtlar arası bağlantılar ORİJİNAL id'lerle tutulur;
 * geri yüklemede yeni id'lere eşlenir (eski id'ler veritabanına yazılmaz).
 *
 * Biçim değişirse FORMAT_VERSION artırılır ve içe aktarma eski sürümleri dönüştürür/reddeder.
 *
 * Sürüm 2 (V4): günün sözleri ({@code quotes}) ve tür ayarı ({@code Settings.quoteCategories}) eklendi.
 * Sürüm 1 dosyalarında bu alanlar yoktur (null gelir); geri yüklemede mevcut sözlere dokunulmaz.
 */
public record BackupFile(
        String app,
        int formatVersion,
        Instant exportedAt,
        String schemaVersion,
        Settings settings,
        List<Subject> subjects,
        List<Topic> topics,
        List<TopicReview> topicReviews,
        List<Task> tasks,
        List<Session> sessions,
        List<ExamType> examTypes,
        List<MockExam> mockExams,
        List<CalendarEvent> calendarEvents,
        List<Milestone> milestones,
        List<Quote> quotes
) {
    public static final String APP = "kpss-prep";
    public static final int FORMAT_VERSION = 2;
    public static final int OLDEST_SUPPORTED_VERSION = 1;

    public record Settings(int targetExamYear, int weeklyGoalMinutes, String timezone, String quoteCategories) {}

    public record Subject(long id, String name, String color, int sortOrder) {}

    public record Topic(long id, long subjectId, String name, String status, String priority, Integer estimatedMinutes,
                        Integer learningLevel, LocalDate lastReviewedOn, LocalDate nextReviewOn, String notes,
                        int sortOrder, int reviewStage, Instant completedAt) {}

    public record TopicReview(long topicId, LocalDate reviewedOn, int quality, int stageAfter, LocalDate nextReviewOn, String notes) {}

    public record Task(long id, Long subjectId, Long topicId, LocalDate taskDate, LocalTime startTime, LocalTime endTime,
                       int plannedMinutes, String studyType, String status, Long carriedFromTaskId, String notes) {}

    public record Session(Long subjectId, Long topicId, Long taskId, Instant startedAt, Instant endedAt, int breakMinutes,
                          String studyType, String status, String source, Integer questionsSolved, Integer correctCount,
                          Integer wrongCount, Integer blankCount, Integer selfRating, String notes, UUID clientRequestId) {}

    public record ExamType(long id, String name, BigDecimal wrongsPerCorrect, String description) {}

    public record ExamResult(long subjectId, int correctCount, int wrongCount, int blankCount) {}

    public record MockExam(long id, long examTypeId, String name, LocalDate examDate, BigDecimal wrongsPerCorrect,
                           String evaluation, List<ExamResult> results, List<Long> weakTopicIds) {}

    public record CalendarEvent(String title, String category, LocalDate startDate, LocalDate endDate, LocalTime startTime,
                                String description, boolean official, String sourceUrl, LocalDate publishedOn,
                                String verificationStatus, LocalDate verifiedOn) {}

    public record Milestone(String title, LocalDate targetDate, String description, LocalDate completedOn) {}

    public record Quote(int sortOrder, String category, String text, String source, boolean builtin, boolean active) {}
}
