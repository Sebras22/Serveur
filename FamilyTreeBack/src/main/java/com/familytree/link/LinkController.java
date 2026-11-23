package com.familytree.link;

import com.familytree.tree.Role;
import com.familytree.tree.TreeAccessService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/trees/{treeId}")
public class LinkController {

    public record LinkTypeRequest(LinkType linkType) {
    }

    private final TreeAccessService access;
    private final LinkService links;

    public LinkController(TreeAccessService access, LinkService links) {
        this.access = access;
        this.links = links;
    }

    @PostMapping("/parent-links")
    @ResponseStatus(HttpStatus.CREATED)
    public ParentChildDto addParentLink(@PathVariable Long treeId, @Valid @RequestBody ParentChildRequest req) {
        access.require(treeId, Role.EDITOR);
        return links.addParentChild(treeId, req);
    }

    @PutMapping("/parent-links/{id}")
    public ParentChildDto updateParentLink(@PathVariable Long treeId, @PathVariable Long id, @RequestBody LinkTypeRequest req) {
        access.require(treeId, Role.EDITOR);
        return links.updateParentChild(treeId, id, req.linkType());
    }

    @DeleteMapping("/parent-links/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteParentLink(@PathVariable Long treeId, @PathVariable Long id) {
        access.require(treeId, Role.EDITOR);
        links.deleteParentChild(treeId, id);
    }

    @PostMapping("/couples")
    @ResponseStatus(HttpStatus.CREATED)
    public CoupleDto addCouple(@PathVariable Long treeId, @Valid @RequestBody CoupleRequest req) {
        access.require(treeId, Role.EDITOR);
        return links.addCouple(treeId, req);
    }

    @PutMapping("/couples/{id}")
    public CoupleDto updateCouple(@PathVariable Long treeId, @PathVariable Long id, @Valid @RequestBody CoupleRequest req) {
        access.require(treeId, Role.EDITOR);
        return links.updateCouple(treeId, id, req);
    }

    @DeleteMapping("/couples/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCouple(@PathVariable Long treeId, @PathVariable Long id) {
        access.require(treeId, Role.EDITOR);
        links.deleteCouple(treeId, id);
    }

    @PostMapping("/relations")
    @ResponseStatus(HttpStatus.CREATED)
    public RelationDto addRelation(@PathVariable Long treeId, @Valid @RequestBody RelationRequest req) {
        access.require(treeId, Role.EDITOR);
        return links.addRelation(treeId, req);
    }

    @DeleteMapping("/relations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRelation(@PathVariable Long treeId, @PathVariable Long id) {
        access.require(treeId, Role.EDITOR);
        links.deleteRelation(treeId, id);
    }
}
