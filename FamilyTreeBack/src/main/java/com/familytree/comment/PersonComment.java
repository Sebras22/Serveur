package com.familytree.comment;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class PersonComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    @Column(nullable = false)
    private Long personId;

    private Long authorId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected PersonComment() {}

    public PersonComment(Long treeId, Long personId, Long authorId, String content) {
        this.treeId = treeId;
        this.personId = personId;
        this.authorId = authorId;
        this.content = content;
    }

    public Long getId() { return id; }
    public Long getTreeId() { return treeId; }
    public Long getPersonId() { return personId; }
    public void setPersonId(Long personId) { this.personId = personId; }
    public Long getAuthorId() { return authorId; }
    public String getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
}
