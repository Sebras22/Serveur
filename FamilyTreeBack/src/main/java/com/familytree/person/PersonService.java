package com.familytree.person;

import com.familytree.comment.PersonComment;
import com.familytree.comment.PersonCommentRepository;
import com.familytree.common.PartialDateDto;
import com.familytree.history.HistoryService;
import com.familytree.link.Couple;
import com.familytree.link.CoupleRepository;
import com.familytree.link.CoupleRequest;
import com.familytree.link.CoupleType;
import com.familytree.link.LinkService;
import com.familytree.link.LinkType;
import com.familytree.link.ParentChild;
import com.familytree.link.ParentChildRepository;
import com.familytree.link.ParentChildRequest;
import com.familytree.link.PersonRelation;
import com.familytree.link.PersonRelationRepository;
import com.familytree.share.Privacy;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.*;

import static com.familytree.link.LinkService.blank;

@Service
public class PersonService {

    private final PersonRepository persons;
    private final ParentChildRepository parentLinks;
    private final CoupleRepository couples;
    private final PersonRelationRepository relations;
    private final PersonCommentRepository comments;
    private final LinkService linkService;
    private final HistoryService history;

    public PersonService(PersonRepository persons, ParentChildRepository parentLinks, CoupleRepository couples,
                         PersonRelationRepository relations, PersonCommentRepository comments,
                         LinkService linkService, HistoryService history) {
        this.persons = persons;
        this.parentLinks = parentLinks;
        this.couples = couples;
        this.relations = relations;
        this.comments = comments;
        this.linkService = linkService;
        this.history = history;
    }

    @Transactional(readOnly = true)
    public Page<PersonResponse> list(Long treeId, Pageable pageable, boolean mask) {
        Page<Person> page = persons.findByTreeIdAndDeletedAtIsNull(treeId, pageable);
        Set<Long> floating = floatingIds(page.getContent());
        return page.map(p -> toResponse(p, floating.contains(p.getId()), mask));
    }

    @Transactional(readOnly = true)
    public List<PersonResponse> listAll(Long treeId, boolean mask) {
        return toResponses(persons.findByTreeIdAndDeletedAtIsNull(treeId), mask);
    }

    @Transactional(readOnly = true)
    public List<PersonResponse> search(Long treeId, String query, int limit) {
        String q = "%" + query.trim().toLowerCase() + "%";
        return toResponses(persons.search(treeId, q, PageRequest.of(0, Math.min(Math.max(limit, 1), 100))), false);
    }

    @Transactional(readOnly = true)
    public List<PersonResponse> trash(Long treeId) {
        return toResponses(persons.findByTreeIdAndDeletedAtIsNotNull(treeId), false);
    }

    public PersonResponse toResponse(Person p, boolean floating, boolean mask) {
        boolean living = Privacy.isLiving(p);
        return mask && living ? PersonResponse.masked(p, floating) : PersonResponse.from(p, living, floating);
    }

    public List<PersonResponse> toResponses(List<Person> list, boolean mask) {
        Set<Long> floating = floatingIds(list);
        return list.stream().map(p -> toResponse(p, floating.contains(p.getId()), mask)).toList();
    }

    public Set<Long> floatingIds(Collection<Person> list) {
        List<Long> ids = list.stream().map(Person::getId).toList();
        if (ids.isEmpty()) {
            return Set.of();
        }
        Set<Long> floating = new HashSet<>(parentLinks.childrenWithDeletedParent(ids));
        floating.removeAll(parentLinks.childrenWithLiveParent(ids));
        return floating;
    }

    @Transactional
    public PersonResponse create(Long treeId, PersonRequest req, Long userId) {
        Person person = new Person();
        person.setTreeId(treeId);
        apply(person, req);
        person = persons.save(person);
        if (req.relateTo() != null) {
            relate(treeId, person, req.relateTo());
        }
        PersonResponse response = toResponse(person, false, false);
        history.log(treeId, userId, "PERSON", person.getId(), "CREATE", label(person), null);
        return response;
    }

    @Transactional
    public List<PersonResponse> createBulk(Long treeId, List<PersonRequest> requests, Long userId) {
        List<PersonResponse> created = new ArrayList<>();
        for (PersonRequest req : requests) {
            created.add(create(treeId, req, userId));
        }
        return created;
    }

    @Transactional
    public PersonResponse update(Person person, PersonRequest req, Long userId) {
        PersonResponse before = toResponse(person, false, false);
        apply(person, req);
        history.log(person.getTreeId(), userId, "PERSON", person.getId(), "UPDATE", label(person), before);
        return toResponse(persons.save(person), floatingIds(List.of(person)).contains(person.getId()), false);
    }

    @Transactional
    public void softDelete(Person person, Long userId) {
        PersonResponse before = toResponse(person, false, false);
        person.setDeletedAt(Instant.now());
        persons.save(person);
        history.log(person.getTreeId(), userId, "PERSON", person.getId(), "DELETE", label(person), before);
    }

    @Transactional
    public void softDeleteAll(Long treeId, List<Long> ids, Long userId) {
        for (Person person : persons.findByTreeIdAndIdInAndDeletedAtIsNull(treeId, ids)) {
            softDelete(person, userId);
        }
    }

    @Transactional
    public PersonResponse restore(Person person, Long userId) {
        person.setDeletedAt(null);
        persons.save(person);
        history.log(person.getTreeId(), userId, "PERSON", person.getId(), "RESTORE", label(person), null);
        return toResponse(person, floatingIds(List.of(person)).contains(person.getId()), false);
    }

    @Transactional
    public void purge(Person person, Long userId) {
        if (person.getDeletedAt() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La personne doit d'abord être supprimée");
        }
        history.log(person.getTreeId(), userId, "PERSON", person.getId(), "PURGE", label(person), null);
        persons.delete(person);
    }

    @Transactional
    public void emptyTrash(Long treeId, Long userId) {
        for (Person person : persons.findByTreeIdAndDeletedAtIsNotNull(treeId)) {
            purge(person, userId);
        }
    }

    @Transactional(readOnly = true)
    public List<DuplicateGroup> duplicates(Long treeId) {
        Map<String, List<Person>> byName = new LinkedHashMap<>();
        for (Person p : persons.findByTreeIdAndDeletedAtIsNull(treeId)) {
            String key = normalize(p.getFirstName()) + "|" + normalize(p.getLastName());
            byName.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
        }
        List<DuplicateGroup> groups = new ArrayList<>();
        for (List<Person> same : byName.values()) {
            if (same.size() < 2) {
                continue;
            }
            List<List<Person>> clusters = new ArrayList<>();
            for (Person p : same) {
                List<Person> home = null;
                for (List<Person> cluster : clusters) {
                    if (cluster.stream().allMatch(o -> compatible(o, p))) {
                        home = cluster;
                        break;
                    }
                }
                if (home == null) {
                    home = new ArrayList<>();
                    clusters.add(home);
                }
                home.add(p);
            }
            for (List<Person> cluster : clusters) {
                if (cluster.size() > 1) {
                    groups.add(new DuplicateGroup(cluster.stream().map(Person::getId).toList(), "SAME_NAME"));
                }
            }
        }
        return groups;
    }

    @Transactional
    public PersonResponse merge(Person keep, Person remove, Long userId) {
        if (keep.getId().equals(remove.getId()) || !keep.getTreeId().equals(remove.getTreeId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fusion impossible");
        }
        Long keepId = keep.getId();
        Long removeId = remove.getId();

        for (ParentChild link : parentLinks.findByChildId(removeId)) {
            if (link.getParentId().equals(keepId) || parentLinks.findByParentIdAndChildId(link.getParentId(), keepId).isPresent()) {
                parentLinks.delete(link);
            } else {
                link.setChildId(keepId);
            }
        }
        for (ParentChild link : parentLinks.findByParentId(removeId)) {
            if (link.getChildId().equals(keepId) || parentLinks.findByParentIdAndChildId(keepId, link.getChildId()).isPresent()) {
                parentLinks.delete(link);
            } else {
                link.setParentId(keepId);
            }
        }
        for (Couple couple : couples.findByPerson(removeId)) {
            Long other = couple.getPerson1Id().equals(removeId) ? couple.getPerson2Id() : couple.getPerson1Id();
            if (other.equals(keepId)) {
                couples.delete(couple);
            } else if (couple.getPerson1Id().equals(removeId)) {
                couple.setPerson1Id(keepId);
            } else {
                couple.setPerson2Id(keepId);
            }
        }
        for (PersonRelation relation : relations.findByPerson(removeId)) {
            Long other = relation.getPersonId().equals(removeId) ? relation.getRelatedId() : relation.getPersonId();
            if (other.equals(keepId)) {
                relations.delete(relation);
            } else if (relation.getPersonId().equals(removeId)) {
                relation.setPersonId(keepId);
            } else {
                relation.setRelatedId(keepId);
            }
        }
        for (PersonComment comment : comments.findByPersonIdOrderByCreatedAtAsc(removeId)) {
            comment.setPersonId(keepId);
        }

        fillGaps(keep, remove);
        remove.setDeletedAt(Instant.now());
        PersonResponse removed = toResponse(remove, false, false);
        persons.save(remove);
        history.log(keep.getTreeId(), userId, "PERSON", keepId, "MERGE", label(keep), removed);
        return toResponse(persons.save(keep), false, false);
    }

    private void fillGaps(Person keep, Person remove) {
        if (keep.getMiddleNames() == null) keep.setMiddleNames(remove.getMiddleNames());
        if (keep.getBirthName() == null) keep.setBirthName(remove.getBirthName());
        if (keep.getNickname() == null) keep.setNickname(remove.getNickname());
        if (keep.getBirth().isEmpty()) keep.setBirth(remove.getBirth());
        if (keep.getBirthPlace() == null) keep.setBirthPlace(remove.getBirthPlace());
        if (keep.getDeath().isEmpty()) keep.setDeath(remove.getDeath());
        if (keep.getDeathPlace() == null) keep.setDeathPlace(remove.getDeathPlace());
        if (remove.isDeceased()) keep.setDeceased(true);
        if (keep.getOccupation() == null) keep.setOccupation(remove.getOccupation());
        if (keep.getBiography() == null) keep.setBiography(remove.getBiography());
        if (keep.getSource() == null) keep.setSource(remove.getSource());
        if (keep.getSourceReliability() == null) keep.setSourceReliability(remove.getSourceReliability());
    }

    private static boolean compatible(Person a, Person b) {
        Integer ya = a.getBirth().getYear();
        Integer yb = b.getBirth().getYear();
        return ya == null || yb == null || Math.abs(ya - yb) <= 1;
    }

    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value.trim().toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private void relate(Long treeId, Person person, RelateTo relateTo) {
        LinkType type = relateTo.linkType() == null ? LinkType.BIOLOGICAL : relateTo.linkType();
        switch (relateTo.kind().toUpperCase()) {
            case "PARENT" -> linkService.addParentChild(treeId, new ParentChildRequest(person.getId(), relateTo.personId(), type));
            case "CHILD" -> linkService.addParentChild(treeId, new ParentChildRequest(relateTo.personId(), person.getId(), type));
            case "SPOUSE" -> linkService.addCouple(treeId,
                    new CoupleRequest(relateTo.personId(), person.getId(), CoupleType.MARRIAGE, null, null, null, null));
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Type de rattachement inconnu");
        }
    }

    private void apply(Person p, PersonRequest r) {
        p.setFirstName(r.firstName().trim());
        p.setMiddleNames(blank(r.middleNames()));
        p.setLastName(r.lastName().trim());
        p.setBirthName(blank(r.birthName()));
        p.setNickname(blank(r.nickname()));
        p.setSex(r.sex());
        p.setBirth(PartialDateDto.toEntity(r.birth()));
        p.setBirthPlace(blank(r.birthPlace()));
        p.setDeath(PartialDateDto.toEntity(r.death()));
        p.setDeathPlace(blank(r.deathPlace()));
        BirthKind kind = r.birthKind() == null ? BirthKind.LIVE : r.birthKind();
        p.setBirthKind(kind);
        p.setDeceased(r.deceased() || !p.getDeath().isEmpty() || kind != BirthKind.LIVE);
        p.setTwinGroup(blank(r.twinGroup()));
        p.setOccupation(blank(r.occupation()));
        p.setBiography(blank(r.biography()));
        p.setSource(blank(r.source()));
        p.setSourceReliability(r.sourceReliability());
    }

    private static String label(Person p) {
        return (p.getFirstName() + " " + p.getLastName()).trim();
    }
}
