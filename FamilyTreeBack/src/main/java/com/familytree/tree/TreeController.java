package com.familytree.tree;

import com.familytree.auth.CurrentUser;
import com.familytree.gedcom.GedcomService;
import com.familytree.gedcom.ImportResult;
import com.familytree.history.HistoryDto;
import com.familytree.history.HistoryService;
import com.familytree.link.LinkService;
import com.familytree.link.TreeLinks;
import com.familytree.person.BulkPersonsRequest;
import com.familytree.person.DuplicateGroup;
import com.familytree.person.IdsRequest;
import com.familytree.person.PersonRequest;
import com.familytree.person.PersonResponse;
import com.familytree.person.PersonService;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/trees")
public class TreeController {

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages, boolean last) {
        static <T> PageResponse<T> from(Page<T> p) {
            return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages(), p.isLast());
        }
    }

    private final TreeService trees;
    private final TreeAccessService access;
    private final PersonService persons;
    private final LinkService links;
    private final HistoryService history;
    private final GedcomService gedcom;

    public TreeController(TreeService trees, TreeAccessService access, PersonService persons, LinkService links,
                          HistoryService history, GedcomService gedcom) {
        this.trees = trees;
        this.access = access;
        this.persons = persons;
        this.links = links;
        this.history = history;
        this.gedcom = gedcom;
    }

    @GetMapping
    public List<TreeResponse> list() {
        return trees.listFor(CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TreeResponse create(@Valid @RequestBody TreeRequest req) {
        return trees.create(req.name(), CurrentUser.id());
    }

    @PutMapping("/{id}")
    public TreeResponse rename(@PathVariable Long id, @Valid @RequestBody TreeRequest req) {
        access.require(id, Role.OWNER);
        return trees.rename(id, req.name(), CurrentUser.id());
    }

    public record SelfRequest(Long personId) {
    }

    @PutMapping("/{id}/me")
    public TreeResponse setSelf(@PathVariable Long id, @RequestBody SelfRequest req) {
        access.require(id, Role.VIEWER);
        return trees.setSelf(id, CurrentUser.id(), req.personId());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        access.require(id, Role.OWNER);
        trees.delete(id);
    }

    @GetMapping("/{id}/persons")
    public PageResponse<PersonResponse> persons(@PathVariable Long id,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "500") int size) {
        access.require(id, Role.VIEWER);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 1000),
                Sort.by("lastName", "firstName", "id"));
        return PageResponse.from(persons.list(id, pageable, false));
    }

    @PostMapping("/{id}/persons")
    @ResponseStatus(HttpStatus.CREATED)
    public PersonResponse createPerson(@PathVariable Long id, @Valid @RequestBody PersonRequest req) {
        access.require(id, Role.EDITOR);
        return persons.create(id, req, CurrentUser.id());
    }

    @PostMapping("/{id}/persons/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public List<PersonResponse> createBulk(@PathVariable Long id, @Valid @RequestBody BulkPersonsRequest req) {
        access.require(id, Role.EDITOR);
        return persons.createBulk(id, req.persons(), CurrentUser.id());
    }

    @PostMapping("/{id}/persons/bulk-delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBulk(@PathVariable Long id, @Valid @RequestBody IdsRequest req) {
        access.require(id, Role.EDITOR);
        persons.softDeleteAll(id, req.ids(), CurrentUser.id());
    }

    @GetMapping("/{id}/persons/search")
    public List<PersonResponse> search(@PathVariable Long id, @RequestParam String q,
                                       @RequestParam(defaultValue = "20") int limit) {
        access.require(id, Role.VIEWER);
        if (q.isBlank()) {
            return List.of();
        }
        return persons.search(id, q, limit);
    }

    @GetMapping("/{id}/links")
    public TreeLinks links(@PathVariable Long id) {
        access.require(id, Role.VIEWER);
        return links.links(id);
    }

    @GetMapping("/{id}/duplicates")
    public List<DuplicateGroup> duplicates(@PathVariable Long id) {
        access.require(id, Role.EDITOR);
        return persons.duplicates(id);
    }

    @GetMapping("/{id}/trash")
    public List<PersonResponse> trash(@PathVariable Long id) {
        access.require(id, Role.EDITOR);
        return persons.trash(id);
    }

    @DeleteMapping("/{id}/trash")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void emptyTrash(@PathVariable Long id) {
        access.require(id, Role.OWNER);
        persons.emptyTrash(id, CurrentUser.id());
    }

    @GetMapping("/{id}/history")
    public List<HistoryDto> history(@PathVariable Long id, @RequestParam(defaultValue = "100") int limit) {
        access.require(id, Role.EDITOR);
        return history.list(id, limit);
    }

    @GetMapping("/{id}/gedcom")
    public ResponseEntity<byte[]> exportGedcom(@PathVariable Long id) {
        access.require(id, Role.VIEWER);
        FamilyTree tree = trees.get(id);
        String filename = tree.getName().replaceAll("[^\\p{L}\\p{N}_-]+", "_") + ".ged";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .body(gedcom.export(tree).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImportResult importGedcom(@RequestPart("file") MultipartFile file, @RequestParam(required = false) String name) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fichier vide");
        }
        String treeName = name != null && !name.isBlank() ? name.trim()
                : String.valueOf(file.getOriginalFilename()).replaceAll("(?i)\\.ged$", "");
        try {
            return gedcom.importFile(file.getBytes(), treeName.isBlank() ? "Import GEDCOM" : treeName, CurrentUser.id());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lecture du fichier impossible");
        }
    }
}
