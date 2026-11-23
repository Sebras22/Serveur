package com.familytree.member;

import com.familytree.tree.Role;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class TreeInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    @Column(nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected TreeInvitation() {}

    public TreeInvitation(Long treeId, String email, Role role, String token, Instant expiresAt) {
        this.treeId = treeId;
        this.email = email;
        this.role = role;
        this.token = token;
        this.expiresAt = expiresAt;
    }

    public Long getId() { return id; }
    public Long getTreeId() { return treeId; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
    public String getToken() { return token; }
    public Instant getExpiresAt() { return expiresAt; }
}
