package com.familytree.link;

import com.familytree.common.PartialDateDto;
import com.familytree.person.PersonRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LinkService {

    private final PersonRepository persons;
    private final ParentChildRepository parentLinks;
    private final CoupleRepository couples;
    private final PersonRelationRepository relations;

    public LinkService(PersonRepository persons, ParentChildRepository parentLinks, CoupleRepository couples,
                       PersonRelationRepository relations) {
        this.persons = persons;
        this.parentLinks = parentLinks;
        this.couples = couples;
        this.relations = relations;
    }

    @Transactional(readOnly = true)
    public TreeLinks links(Long treeId) {
        return new TreeLinks(
                parentLinks.findLive(treeId).stream().map(ParentChildDto::from).toList(),
                couples.findLive(treeId).stream().map(CoupleDto::from).toList(),
                relations.findLive(treeId).stream().map(RelationDto::from).toList());
    }

    @Transactional
    public ParentChildDto addParentChild(Long treeId, ParentChildRequest req) {
        if (req.parentId().equals(req.childId())) {
            throw bad("Une personne ne peut pas être son propre parent");
        }
        requireLive(treeId, req.parentId());
        requireLive(treeId, req.childId());
        if (parentLinks.findByParentIdAndChildId(req.parentId(), req.childId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce lien de parenté existe déjà");
        }
        LinkType type = req.linkType() == null ? LinkType.BIOLOGICAL : req.linkType();
        return ParentChildDto.from(parentLinks.save(new ParentChild(treeId, req.parentId(), req.childId(), type)));
    }

    @Transactional
    public ParentChildDto updateParentChild(Long treeId, Long id, LinkType type) {
        ParentChild link = parentLinks.findById(id).filter(l -> l.getTreeId().equals(treeId))
                .orElseThrow(() -> notFound());
        link.setLinkType(type == null ? LinkType.BIOLOGICAL : type);
        return ParentChildDto.from(link);
    }

    @Transactional
    public void deleteParentChild(Long treeId, Long id) {
        ParentChild link = parentLinks.findById(id).filter(l -> l.getTreeId().equals(treeId))
                .orElseThrow(() -> notFound());
        parentLinks.delete(link);
    }

    @Transactional
    public CoupleDto addCouple(Long treeId, CoupleRequest req) {
        if (req.person1Id().equals(req.person2Id())) {
            throw bad("Une union lie deux personnes différentes");
        }
        requireLive(treeId, req.person1Id());
        requireLive(treeId, req.person2Id());
        Couple couple = new Couple(treeId, req.person1Id(), req.person2Id());
        applyCouple(couple, req);
        return CoupleDto.from(couples.save(couple));
    }

    @Transactional
    public CoupleDto updateCouple(Long treeId, Long id, CoupleRequest req) {
        Couple couple = couples.findById(id).filter(c -> c.getTreeId().equals(treeId)).orElseThrow(() -> notFound());
        applyCouple(couple, req);
        return CoupleDto.from(couple);
    }

    @Transactional
    public void deleteCouple(Long treeId, Long id) {
        Couple couple = couples.findById(id).filter(c -> c.getTreeId().equals(treeId)).orElseThrow(() -> notFound());
        couples.delete(couple);
    }

    private void applyCouple(Couple couple, CoupleRequest req) {
        couple.setType(req.type() == null ? CoupleType.MARRIAGE : req.type());
        couple.setStart(PartialDateDto.toEntity(req.start()));
        couple.setStartPlace(blank(req.startPlace()));
        couple.setEnd(PartialDateDto.toEntity(req.end()));
        couple.setEndReason(req.endReason());
    }

    @Transactional
    public RelationDto addRelation(Long treeId, RelationRequest req) {
        if (req.personId().equals(req.relatedId())) {
            throw bad("Une relation lie deux personnes différentes");
        }
        requireLive(treeId, req.personId());
        requireLive(treeId, req.relatedId());
        return RelationDto.from(relations.save(
                new PersonRelation(treeId, req.personId(), req.relatedId(), req.type(), blank(req.note()))));
    }

    @Transactional
    public void deleteRelation(Long treeId, Long id) {
        PersonRelation relation = relations.findById(id).filter(r -> r.getTreeId().equals(treeId))
                .orElseThrow(() -> notFound());
        relations.delete(relation);
    }

    private void requireLive(Long treeId, Long personId) {
        persons.findByIdAndDeletedAtIsNull(personId).filter(p -> p.getTreeId().equals(treeId))
                .orElseThrow(() -> bad("Personne introuvable dans cet arbre : " + personId));
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    public static String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
