package com.familytree.tree;

import com.familytree.share.ShareMode;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class FamilyTree {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShareMode shareMode = ShareMode.NONE;

    @Column(unique = true)
    private String shareToken;

    private String sharePasswordHash;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected FamilyTree() {}

    public FamilyTree(String name) {
        this.name = name;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ShareMode getShareMode() { return shareMode; }
    public void setShareMode(ShareMode shareMode) { this.shareMode = shareMode; }
    public String getShareToken() { return shareToken; }
    public void setShareToken(String shareToken) { this.shareToken = shareToken; }
    public String getSharePasswordHash() { return sharePasswordHash; }
    public void setSharePasswordHash(String sharePasswordHash) { this.sharePasswordHash = sharePasswordHash; }
}
