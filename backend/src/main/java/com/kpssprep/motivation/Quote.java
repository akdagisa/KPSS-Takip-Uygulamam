package com.kpssprep.motivation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "quote")
public class Quote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuoteCategory category;

    @Column(nullable = false, length = 600)
    private String text;

    @Column(nullable = false, length = 200)
    private String source;

    @Column(name = "is_builtin", nullable = false)
    private boolean builtin;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected Quote() {
        // JPA için
    }

    /** Kullanıcının eklediği söz (hazır sözler V4 migration'ı ile gelir). */
    public static Quote userQuote(Long userId, int sortOrder, QuoteCategory category, String text, String source) {
        Quote q = new Quote();
        q.userId = userId;
        q.sortOrder = sortOrder;
        q.category = category;
        q.text = text;
        q.source = source;
        q.builtin = false;
        return q;
    }

    /** Testler için: hazır söz oluşturur. */
    static Quote builtin(long id, int sortOrder, QuoteCategory category, String text) {
        Quote q = userQuote(1L, sortOrder, category, text, "kaynak");
        q.id = id;
        q.builtin = true;
        return q;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public int getSortOrder() { return sortOrder; }
    public QuoteCategory getCategory() { return category; }
    public String getText() { return text; }
    public String getSource() { return source; }
    public boolean isBuiltin() { return builtin; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
