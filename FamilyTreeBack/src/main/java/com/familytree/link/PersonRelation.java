package com.familytree.link;

import jakarta.persistence.*;

@Entity
public class PersonRelation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    @Column(nullable = false)
    private Long personId;

    @Column(nullable = false)
    private Long relatedId;

    @Enumerated(EnumType.STRING)
    @Column(name = "relation_type", nullable = false)
    private RelationType type;

    private String note;

    protected PersonRelation() {}

    public PersonRelation(Long treeId, Long personId, Long relatedId, RelationType type, String note) {
        this.treeId = treeId;
        this.personId = personId;
        this.relatedId = relatedId;
        this.type = type;
        this.note = note;
    }

    public Long getId() { return id; }
    public Long getTreeId() { return treeId; }
    public Long getPersonId() { return personId; }
    public void setPersonId(Long personId) { this.personId = personId; }
    public Long getRelatedId() { return relatedId; }
    public void setRelatedId(Long relatedId) { this.relatedId = relatedId; }
    public RelationType getType() { return type; }
    public String getNote() { return note; }
}
