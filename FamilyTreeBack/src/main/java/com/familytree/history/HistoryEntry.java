package com.familytree.history;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class HistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    private Long userId;

    @Column(nullable = false)
    private String entityType;

    private Long entityId;

    @Column(nullable = false)
    private String action;

    private String label;

    @Column(columnDefinition = "TEXT")
    private String snapshot;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected HistoryEntry() {}

    public HistoryEntry(Long treeId, Long userId, String entityType, Long entityId, String action, String label, String snapshot) {
        this.treeId = treeId;
        this.userId = userId;
        this.entityType = entityType;
        this.entityId = entityId;
        this.action = action;
        this.label = label;
        this.snapshot = snapshot;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void anonymize() { this.userId = null; }
    public String getEntityType() { return entityType; }
    public Long getEntityId() { return entityId; }
    public String getAction() { return action; }
    public String getLabel() { return label; }
    public String getSnapshot() { return snapshot; }
    public Instant getCreatedAt() { return createdAt; }
}
