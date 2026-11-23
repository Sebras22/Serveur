package com.familytree.gedcom;

import com.familytree.common.PartialDate;
import com.familytree.link.Couple;
import com.familytree.link.CoupleRepository;
import com.familytree.link.CoupleType;
import com.familytree.link.EndReason;
import com.familytree.link.LinkType;
import com.familytree.link.ParentChild;
import com.familytree.link.ParentChildRepository;
import com.familytree.link.PersonRelation;
import com.familytree.link.PersonRelationRepository;
import com.familytree.link.RelationType;
import com.familytree.person.BirthKind;
import com.familytree.person.Person;
import com.familytree.person.PersonRepository;
import com.familytree.person.Reliability;
import com.familytree.person.Sex;
import com.familytree.tree.FamilyTree;
import com.familytree.tree.FamilyTreeRepository;
import com.familytree.tree.Role;
import com.familytree.tree.TreeMember;
import com.familytree.tree.TreeMemberRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Service
public class GedcomService {

    private static final String[] MONTHS = {"JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"};
    private static final Pattern LINE = Pattern.compile("^\\s*(\\d+)\\s+(?:(@[^@]+@)\\s+)?(\\S+)(?:\\s(.*))?$");
    private static final Pattern YEAR = Pattern.compile("(\\d{3,4})");

    private final FamilyTreeRepository trees;
    private final TreeMemberRepository members;
    private final PersonRepository persons;
    private final ParentChildRepository parentLinks;
    private final CoupleRepository couples;
    private final PersonRelationRepository relations;

    public GedcomService(FamilyTreeRepository trees, TreeMemberRepository members, PersonRepository persons,
                         ParentChildRepository parentLinks, CoupleRepository couples, PersonRelationRepository relations) {
        this.trees = trees;
        this.members = members;
        this.persons = persons;
        this.parentLinks = parentLinks;
        this.couples = couples;
        this.relations = relations;
    }

    private static final class Node {
        final int level;
        final String xref;
        final String tag;
        String value;
        final List<Node> children = new ArrayList<>();

        Node(int level, String xref, String tag, String value) {
            this.level = level;
            this.xref = xref;
            this.tag = tag;
            this.value = value == null ? "" : value.trim();
        }

        Node child(String tag) {
            for (Node n : children) {
                if (n.tag.equals(tag)) {
                    return n;
                }
            }
            return null;
        }

        List<Node> all(String tag) {
            return children.stream().filter(n -> n.tag.equals(tag)).toList();
        }

        String text(String tag) {
            Node n = child(tag);
            return n == null ? null : n.value;
        }
    }

    @Transactional
    public ImportResult importFile(byte[] data, String treeName, Long userId) {
        List<Node> records = parse(decode(data));
        if (records.stream().noneMatch(n -> n.tag.equals("INDI"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fichier GEDCOM invalide : aucun individu trouvé");
        }
        FamilyTree tree = trees.save(new FamilyTree(treeName));
        members.save(new TreeMember(tree.getId(), userId, Role.OWNER));

        Map<String, String> sources = new HashMap<>();
        for (Node n : records) {
            if (n.tag.equals("SOUR") && n.xref != null && n.text("TITL") != null) {
                sources.put(n.xref, n.text("TITL"));
            }
        }

        Map<String, Person> byXref = new LinkedHashMap<>();
        Map<String, LinkType> pedigree = new HashMap<>();
        for (Node n : records) {
            if (n.tag.equals("INDI") && n.xref != null) {
                Person p = toPerson(n, tree.getId(), sources);
                byXref.put(n.xref, p);
                for (Node famc : n.all("FAMC")) {
                    pedigree.put(famc.value + ">" + n.xref, pedigreeType(famc.text("PEDI")));
                }
            }
        }
        persons.saveAll(byXref.values());

        for (Node n : records) {
            if (!n.tag.equals("INDI") || n.xref == null) {
                continue;
            }
            Person target = byXref.get(n.xref);
            for (Node asso : n.all("ASSO")) {
                Person other = byXref.get(asso.value);
                if (other != null && target != null && !other.getId().equals(target.getId())) {
                    relations.save(new PersonRelation(tree.getId(), other.getId(), target.getId(),
                            relationType(asso.text("RELA")), cut(trimToNull(asso.text("NOTE")), 255)));
                }
            }
        }

        int coupleCount = 0;
        int linkCount = 0;
        Set<String> seenLinks = new HashSet<>();
        for (Node fam : records) {
            if (!fam.tag.equals("FAM")) {
                continue;
            }
            Person husband = byXref.get(fam.text("HUSB"));
            Person wife = byXref.get(fam.text("WIFE"));
            if (husband != null && wife != null && !husband.getId().equals(wife.getId())) {
                Couple couple = new Couple(tree.getId(), husband.getId(), wife.getId());
                Node marr = fam.child("MARR");
                Node marc = fam.child("MARC");
                Node div = fam.child("DIV");
                Node sep = fam.child("_SEPARATION");
                if (marr != null) {
                    couple.setStart(parseDate(marr.text("DATE")));
                    couple.setStartPlace(trimToNull(marr.text("PLAC")));
                    String kind = marr.text("TYPE");
                    if (kind != null && kind.equalsIgnoreCase("PACS")) {
                        couple.setType(CoupleType.PACS);
                    } else if (kind != null && kind.toLowerCase().matches(".*(partnership|union libre|cohabit).*")) {
                        couple.setType(CoupleType.PARTNERSHIP);
                    }
                } else if (marc != null) {
                    couple.setType(CoupleType.PARTNERSHIP);
                    couple.setStart(parseDate(marc.text("DATE")));
                    couple.setStartPlace(trimToNull(marc.text("PLAC")));
                }
                if (div != null) {
                    couple.setEnd(parseDate(div.text("DATE")));
                    couple.setEndReason(EndReason.DIVORCE);
                } else if (sep != null) {
                    couple.setEnd(parseDate(sep.text("DATE")));
                    couple.setEndReason(EndReason.SEPARATION);
                }
                couples.save(couple);
                coupleCount++;
            }
            for (Node chil : fam.all("CHIL")) {
                Person child = byXref.get(chil.value);
                if (child == null) {
                    continue;
                }
                LinkType type = pedigree.getOrDefault(fam.xref + ">" + chil.value, LinkType.BIOLOGICAL);
                for (Person parent : Arrays.asList(husband, wife)) {
                    if (parent != null && !parent.getId().equals(child.getId())
                            && seenLinks.add(parent.getId() + ">" + child.getId())) {
                        parentLinks.save(new ParentChild(tree.getId(), parent.getId(), child.getId(), type));
                        linkCount++;
                    }
                }
            }
        }
        return new ImportResult(tree.getId(), byXref.size(), coupleCount, linkCount);
    }

    private Person toPerson(Node indi, Long treeId, Map<String, String> sources) {
        Person p = new Person();
        p.setTreeId(treeId);
        List<Node> names = indi.all("NAME");
        Node nameNode = names.isEmpty() ? null : names.get(0);
        String name = nameNode == null ? null : nameNode.value;
        String given = null;
        String surname = null;
        if (name != null) {
            int open = name.indexOf('/');
            int close = open >= 0 ? name.indexOf('/', open + 1) : -1;
            if (open >= 0 && close > open) {
                given = name.substring(0, open).trim();
                surname = name.substring(open + 1, close).trim();
            } else {
                given = name.trim();
            }
        }
        if (nameNode != null) {
            if (nameNode.text("GIVN") != null && !nameNode.text("GIVN").isBlank()) given = nameNode.text("GIVN");
            if (nameNode.text("SURN") != null && !nameNode.text("SURN").isBlank()) surname = nameNode.text("SURN");
            p.setNickname(cut(trimToNull(nameNode.text("NICK")), 120));
        }
        for (Node extra : names.stream().skip(1).toList()) {
            if ("birth".equalsIgnoreCase(extra.text("TYPE"))) {
                String birthName = surnameOf(extra);
                if (birthName != null) {
                    p.setBirthName(cut(birthName, 120));
                }
            }
        }
        if (p.getNickname() == null) {
            for (Node extra : names.stream().skip(1).toList()) {
                if ("aka".equalsIgnoreCase(extra.text("TYPE")) || "nickname".equalsIgnoreCase(extra.text("TYPE"))) {
                    p.setNickname(cut(trimToNull(extra.value.replace("/", " ").trim()), 120));
                }
            }
        }
        String[] givenParts = given == null ? new String[0] : given.trim().split("\\s+");
        p.setFirstName(givenParts.length == 0 || givenParts[0].isEmpty() ? "?" : cut(givenParts[0], 120));
        if (givenParts.length > 1) {
            p.setMiddleNames(cut(String.join(" ", Arrays.copyOfRange(givenParts, 1, givenParts.length)), 255));
        }
        p.setLastName(surname == null || surname.isBlank() ? "?" : cut(surname, 120));

        String sex = indi.text("SEX");
        p.setSex("M".equalsIgnoreCase(sex) ? Sex.MALE : "F".equalsIgnoreCase(sex) ? Sex.FEMALE : Sex.UNKNOWN);

        Node birt = indi.child("BIRT");
        if (birt != null) {
            p.setBirth(parseDate(birt.text("DATE")));
            p.setBirthPlace(cut(trimToNull(birt.text("PLAC")), 255));
        }
        Node deat = indi.child("DEAT");
        if (deat != null) {
            p.setDeath(parseDate(deat.text("DATE")));
            p.setDeathPlace(cut(trimToNull(deat.text("PLAC")), 255));
            p.setDeceased(true);
        }
        if (indi.child("BURI") != null) {
            p.setDeceased(true);
        }
        String birthKind = trimToNull(indi.text("_BIRTHKIND"));
        if (birthKind != null && birthKind.equalsIgnoreCase("STILLBORN")) {
            p.setBirthKind(BirthKind.STILLBORN);
            p.setDeceased(true);
        } else if (birthKind != null && birthKind.equalsIgnoreCase("MISCARRIAGE")) {
            p.setBirthKind(BirthKind.MISCARRIAGE);
            p.setDeceased(true);
        }
        p.setTwinGroup(cut(trimToNull(indi.text("_TWIN")), 40));
        Node sour = indi.child("SOUR");
        if (sour != null) {
            String text = sour.value.startsWith("@") ? sources.get(sour.value) : trimToNull(sour.value);
            String page = trimToNull(sour.text("PAGE"));
            if (text != null || page != null) {
                p.setSource(cut(String.join(" — ", Stream.of(text, page).filter(Objects::nonNull).toList()), 500));
            }
            String quay = trimToNull(sour.text("QUAY"));
            if (quay != null) {
                p.setSourceReliability(switch (quay) {
                    case "0", "1" -> Reliability.LOW;
                    case "2" -> Reliability.MEDIUM;
                    case "3" -> Reliability.HIGH;
                    default -> null;
                });
            }
        }
        p.setOccupation(cut(trimToNull(indi.text("OCCU")), 255));
        Node note = indi.child("NOTE");
        if (note != null) {
            p.setBiography(cut(trimToNull(joinContinuations(note)), 5000));
        }
        return p;
    }

    private static String surnameOf(Node name) {
        String surn = trimToNull(name.text("SURN"));
        if (surn != null) {
            return surn;
        }
        int open = name.value.indexOf('/');
        int close = open >= 0 ? name.value.indexOf('/', open + 1) : -1;
        return open >= 0 && close > open ? trimToNull(name.value.substring(open + 1, close)) : null;
    }

    private static RelationType relationType(String rela) {
        String text = rela == null ? "" : rela.toLowerCase();
        if (text.matches(".*(godparent|godfather|godmother|parrain|marraine).*")) {
            return RelationType.GODPARENT;
        }
        if (text.matches(".*(witness|t[ée]moin).*")) {
            return RelationType.WITNESS;
        }
        if (text.matches(".*(guardian|tuteur|tutrice).*")) {
            return RelationType.GUARDIAN;
        }
        return RelationType.OTHER;
    }

    private static String joinContinuations(Node note) {
        StringBuilder sb = new StringBuilder(note.value);
        for (Node n : note.children) {
            if (n.tag.equals("CONT")) {
                sb.append('\n').append(n.value);
            } else if (n.tag.equals("CONC")) {
                sb.append(n.value);
            }
        }
        return sb.toString();
    }

    private static LinkType pedigreeType(String pedi) {
        if (pedi == null) {
            return LinkType.BIOLOGICAL;
        }
        return switch (pedi.toLowerCase()) {
            case "adopted" -> LinkType.ADOPTIVE;
            case "foster" -> LinkType.FOSTER;
            case "step" -> LinkType.STEP;
            case "legal" -> LinkType.LEGAL;
            default -> LinkType.BIOLOGICAL;
        };
    }

    static PartialDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return PartialDate.empty();
        }
        String text = raw.trim().toUpperCase();
        boolean approx = text.startsWith("ABT") || text.startsWith("EST") || text.startsWith("CAL")
                || text.startsWith("BEF") || text.startsWith("AFT") || text.startsWith("BET") || text.startsWith("FROM")
                || text.startsWith("~");
        text = text.replaceFirst("^(ABT|EST|CAL|BEF|AFT|BET|FROM|~)\\.?\\s*", "");
        String[] tokens = text.split("[\\s,]+");
        Integer day = null;
        Integer month = null;
        Integer year = null;
        for (String token : tokens) {
            if (token.equals("AND") || token.equals("TO")) {
                break;
            }
            int m = monthIndex(token);
            if (m > 0 && month == null) {
                month = m;
            } else if (token.matches("\\d{1,2}") && day == null && year == null && month == null) {
                day = Integer.parseInt(token);
            } else {
                Matcher matcher = YEAR.matcher(token);
                if (matcher.find() && year == null) {
                    year = Integer.parseInt(matcher.group(1));
                }
            }
        }
        if (year == null) {
            return PartialDate.empty();
        }
        if (day != null && (day < 1 || day > 31)) day = null;
        if (month == null) day = null;
        return new PartialDate(year, month, day, approx);
    }

    private static int monthIndex(String token) {
        for (int i = 0; i < MONTHS.length; i++) {
            if (token.startsWith(MONTHS[i])) {
                return i + 1;
            }
        }
        return 0;
    }

    private static String decode(byte[] data) {
        int offset = data.length >= 3 && (data[0] & 0xFF) == 0xEF && (data[1] & 0xFF) == 0xBB && (data[2] & 0xFF) == 0xBF ? 3 : 0;
        String head = new String(data, offset, Math.min(data.length - offset, 2000), StandardCharsets.ISO_8859_1).toUpperCase();
        Charset charset = StandardCharsets.UTF_8;
        if (offset == 0 && (head.contains("CHAR ANSI") || head.contains("CHAR ISO") || head.contains("CHAR ASCII"))) {
            charset = Charset.forName("windows-1252");
        }
        return new String(data, offset, data.length - offset, charset);
    }

    private static List<Node> parse(String content) {
        List<Node> roots = new ArrayList<>();
        Deque<Node> stack = new ArrayDeque<>();
        for (String line : content.split("\\r\\n|\\r|\\n")) {
            Matcher m = LINE.matcher(line);
            if (!m.matches()) {
                continue;
            }
            int level = Integer.parseInt(m.group(1));
            Node node = new Node(level, m.group(2), m.group(3).toUpperCase(), m.group(4));
            while (!stack.isEmpty() && stack.peek().level >= level) {
                stack.pop();
            }
            if (stack.isEmpty()) {
                roots.add(node);
            } else {
                stack.peek().children.add(node);
            }
            stack.push(node);
        }
        return roots;
    }

    @Transactional(readOnly = true)
    public String export(FamilyTree tree) {
        List<Person> people = persons.findByTreeIdAndDeletedAtIsNull(tree.getId());
        Map<Long, Person> byId = new HashMap<>();
        people.forEach(p -> byId.put(p.getId(), p));
        List<ParentChild> links = parentLinks.findLive(tree.getId());
        List<Couple> unions = couples.findLive(tree.getId());
        Map<Long, List<PersonRelation>> relationsByTarget = new HashMap<>();
        for (PersonRelation r : relations.findLive(tree.getId())) {
            relationsByTarget.computeIfAbsent(r.getRelatedId(), k -> new ArrayList<>()).add(r);
        }

        Map<String, Family> families = new LinkedHashMap<>();
        for (Couple c : unions) {
            Family f = families.computeIfAbsent(key(c.getPerson1Id(), c.getPerson2Id()), k -> new Family());
            f.husband = c.getPerson1Id();
            f.wife = c.getPerson2Id();
            f.couple = c;
        }
        Map<Long, List<ParentChild>> byChild = new LinkedHashMap<>();
        for (ParentChild link : links) {
            byChild.computeIfAbsent(link.getChildId(), k -> new ArrayList<>()).add(link);
        }
        for (var entry : byChild.entrySet()) {
            Long child = entry.getKey();
            List<ParentChild> parents = new ArrayList<>(entry.getValue());
            parents.sort(Comparator.comparing(l -> byId.get(l.getParentId()).getSex() == Sex.FEMALE ? 1 : 0));
            Map<Long, LinkType> typeOf = new HashMap<>();
            parents.forEach(l -> typeOf.put(l.getParentId(), l.getLinkType()));

            Set<Long> covered = new HashSet<>();
            for (Couple c : unions) {
                if (typeOf.containsKey(c.getPerson1Id()) && typeOf.containsKey(c.getPerson2Id())) {
                    Family f = families.get(key(c.getPerson1Id(), c.getPerson2Id()));
                    f.children.add(child);
                    LinkType a = typeOf.get(c.getPerson1Id());
                    LinkType b = typeOf.get(c.getPerson2Id());
                    f.types.put(child, a != LinkType.BIOLOGICAL ? a : b);
                    covered.add(c.getPerson1Id());
                    covered.add(c.getPerson2Id());
                }
            }
            List<Long> rest = parents.stream().map(ParentChild::getParentId).filter(id -> !covered.contains(id)).toList();
            for (int i = 0; i < rest.size(); i += 2) {
                Long first = rest.get(i);
                Long second = i + 1 < rest.size() ? rest.get(i + 1) : null;
                Family f = families.computeIfAbsent(key(first, second), k -> new Family());
                if (f.husband == null && f.wife == null) {
                    f.husband = first;
                    f.wife = second;
                }
                f.children.add(child);
                f.types.put(child, typeOf.get(first));
            }
        }

        List<Family> orderedFamilies = families.values().stream()
                .sorted(Comparator.comparing(f -> f.types.values().stream().anyMatch(t -> t != LinkType.BIOLOGICAL) ? 1 : 0))
                .toList();

        Map<String, Family> famById = new HashMap<>();
        Map<Long, List<String>> asSpouse = new HashMap<>();
        Map<Long, List<String>> asChild = new HashMap<>();
        int n = 1;
        for (Family f : orderedFamilies) {
            String id = "@F" + n++ + "@";
            f.id = id;
            famById.put(id, f);
            for (Long spouse : Arrays.asList(f.husband, f.wife)) {
                if (spouse != null) asSpouse.computeIfAbsent(spouse, k -> new ArrayList<>()).add(id);
            }
            for (Long child : f.children) {
                asChild.computeIfAbsent(child, k -> new ArrayList<>()).add(id);
            }
        }

        StringBuilder out = new StringBuilder();
        out.append("0 HEAD\n1 SOUR FamilyTree\n1 GEDC\n2 VERS 5.5.1\n2 FORM LINEAGE-LINKED\n1 CHAR UTF-8\n");
        for (Person p : people) {
            out.append("0 @I").append(p.getId()).append("@ INDI\n");
            out.append("1 NAME ").append(p.getFirstName());
            if (p.getMiddleNames() != null) out.append(' ').append(p.getMiddleNames());
            out.append(" /").append(p.getLastName()).append("/\n");
            if (p.getBirthName() != null && !p.getBirthName().equals(p.getLastName())) {
                out.append("1 NAME ").append(p.getFirstName()).append(" /").append(p.getBirthName()).append("/\n2 TYPE birth\n");
            }
            if (p.getNickname() != null) out.append("1 NICK ").append(p.getNickname()).append('\n');
            if (p.getSex() != Sex.UNKNOWN) out.append("1 SEX ").append(p.getSex() == Sex.MALE ? "M" : "F").append('\n');
            event(out, "BIRT", p.getBirth(), p.getBirthPlace(), false);
            event(out, "DEAT", p.getDeath(), p.getDeathPlace(), p.isDeceased());
            if (p.getOccupation() != null) out.append("1 OCCU ").append(p.getOccupation()).append('\n');
            if (p.getBiography() != null) note(out, p.getBiography());
            if (p.getSource() != null) {
                out.append("1 SOUR ").append(p.getSource()).append('\n');
                if (p.getSourceReliability() != null) {
                    out.append("2 QUAY ").append(switch (p.getSourceReliability()) {
                        case LOW -> 1;
                        case MEDIUM -> 2;
                        case HIGH -> 3;
                    }).append('\n');
                }
            }
            if (p.getBirthKind() != BirthKind.LIVE) out.append("1 _BIRTHKIND ").append(p.getBirthKind()).append('\n');
            if (p.getTwinGroup() != null) out.append("1 _TWIN ").append(p.getTwinGroup()).append('\n');
            for (PersonRelation r : relationsByTarget.getOrDefault(p.getId(), List.of())) {
                out.append("1 ASSO @I").append(r.getPersonId()).append("@\n2 RELA ").append(switch (r.getType()) {
                    case GODPARENT -> "Godparent";
                    case WITNESS -> "Witness";
                    case GUARDIAN -> "Guardian";
                    case OTHER -> "Other";
                }).append('\n');
                if (r.getNote() != null) out.append("2 NOTE ").append(r.getNote()).append('\n');
            }
            for (String f : asSpouse.getOrDefault(p.getId(), List.of())) {
                out.append("1 FAMS ").append(f).append('\n');
            }
            for (String f : asChild.getOrDefault(p.getId(), List.of())) {
                out.append("1 FAMC ").append(f).append('\n');
                LinkType type = famById.get(f).types.get(p.getId());
                if (type == LinkType.ADOPTIVE) out.append("2 PEDI adopted\n");
                else if (type == LinkType.FOSTER) out.append("2 PEDI foster\n");
                else if (type == LinkType.STEP) out.append("2 PEDI step\n");
                else if (type == LinkType.LEGAL) out.append("2 PEDI legal\n");
            }
        }
        for (Family f : orderedFamilies) {
            out.append("0 ").append(f.id).append(" FAM\n");
            if (f.husband != null) out.append("1 HUSB @I").append(f.husband).append("@\n");
            if (f.wife != null) out.append("1 WIFE @I").append(f.wife).append("@\n");
            for (Long child : f.children) {
                out.append("1 CHIL @I").append(child).append("@\n");
            }
            if (f.couple != null) {
                if (f.couple.getType() == CoupleType.PARTNERSHIP) {
                    event(out, "MARC", f.couple.getStart(), f.couple.getStartPlace(), true);
                } else {
                    event(out, "MARR", f.couple.getStart(), f.couple.getStartPlace(), true);
                    if (f.couple.getType() == CoupleType.PACS) {
                        out.append("2 TYPE PACS\n");
                    }
                }
                if (f.couple.getEndReason() == EndReason.DIVORCE) {
                    event(out, "DIV", f.couple.getEnd(), null, true);
                } else if (f.couple.getEndReason() == EndReason.SEPARATION) {
                    event(out, "_SEPARATION", f.couple.getEnd(), null, true);
                }
            }
        }
        out.append("0 TRLR\n");
        return out.toString();
    }

    private static final class Family {
        String id;
        Long husband;
        Long wife;
        Couple couple;
        final List<Long> children = new ArrayList<>();
        final Map<Long, LinkType> types = new HashMap<>();
    }

    private static String key(Long a, Long b) {
        long x = a;
        long y = b == null ? -1 : b;
        return Math.min(x, y) + "-" + Math.max(x, y);
    }

    private static void event(StringBuilder out, String tag, PartialDate date, String place, boolean flag) {
        if (date.isEmpty() && place == null && !flag) {
            return;
        }
        out.append("1 ").append(tag).append(date.isEmpty() && place == null ? " Y" : "").append('\n');
        if (!date.isEmpty()) {
            out.append("2 DATE ").append(formatDate(date)).append('\n');
        }
        if (place != null) {
            out.append("2 PLAC ").append(place).append('\n');
        }
    }

    private static void note(StringBuilder out, String text) {
        String[] lines = text.split("\\r?\\n");
        out.append("1 NOTE ").append(lines[0]).append('\n');
        for (int i = 1; i < lines.length; i++) {
            out.append("2 CONT ").append(lines[i]).append('\n');
        }
    }

    static String formatDate(PartialDate d) {
        StringBuilder sb = new StringBuilder();
        if (d.isApproximate()) sb.append("ABT ");
        if (d.getDay() != null && d.getMonth() != null) sb.append(d.getDay()).append(' ');
        if (d.getMonth() != null) sb.append(MONTHS[d.getMonth() - 1]).append(' ');
        if (d.getYear() != null) sb.append(d.getYear());
        return sb.toString().trim();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
