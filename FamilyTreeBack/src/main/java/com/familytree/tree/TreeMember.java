package com.familytree.tree;

import jakarta.persistence.*;

@Entity
public class TreeMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    @Column(nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    private Long selfPersonId;

    protected TreeMember() {}

    public TreeMember(Long treeId, Long userId, Role role) {
        this.treeId = treeId;
        this.userId = userId;
        this.role = role;
    }

    public Long getId() { return id; }
    public Long getTreeId() { return treeId; }
    public Long getUserId() { return userId; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public Long getSelfPersonId() { return selfPersonId; }
    public void setSelfPersonId(Long selfPersonId) { this.selfPersonId = selfPersonId; }
}
