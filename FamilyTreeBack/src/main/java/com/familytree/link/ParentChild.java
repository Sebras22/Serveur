package com.familytree.link;

import jakarta.persistence.*;

@Entity
public class ParentChild {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long treeId;

    @Column(nullable = false)
    private Long parentId;

    @Column(nullable = false)
    private Long childId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LinkType linkType = LinkType.BIOLOGICAL;

    protected ParentChild() {}

    public ParentChild(Long treeId, Long parentId, Long childId, LinkType linkType) {
        this.treeId = treeId;
        this.parentId = parentId;
        this.childId = childId;
        this.linkType = linkType;
    }

    public Long getId() { return id; }
    public Long getTreeId() { return treeId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Long getChildId() { return childId; }
    public void setChildId(Long childId) { this.childId = childId; }
    public LinkType getLinkType() { return linkType; }
    public void setLinkType(LinkType linkType) { this.linkType = linkType; }
}
