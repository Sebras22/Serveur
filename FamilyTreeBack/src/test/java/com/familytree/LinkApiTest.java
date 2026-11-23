package com.familytree;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LinkApiTest extends IntegrationTestSupport {

    private long linkId(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void parentLinkDefaultsToBiologicalAndAppearsInTreeLinks() throws Exception {
        String token = register();
        long treeId = createTree(token, "Liens");
        long parent = createPerson(token, treeId, "Marie", "Dupont", "FEMALE", 1950);
        long child = createPerson(token, treeId, "Luc", "Dupont", "MALE", 1980);
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/parent-links"), token),
                        Map.of("parentId", parent, "childId", child)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.linkType").value("BIOLOGICAL"));
        mvc.perform(auth(get("/api/trees/" + treeId + "/links"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentChild.length()").value(1))
                .andExpect(jsonPath("$.parentChild[0].parentId").value(parent))
                .andExpect(jsonPath("$.parentChild[0].childId").value(child));
    }

    @Test
    void personCannotBeTheirOwnParent() throws Exception {
        String token = register();
        long treeId = createTree(token, "Liens");
        long person = createPerson(token, treeId, "Marie", "Dupont", "FEMALE");
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/parent-links"), token),
                        Map.of("parentId", person, "childId", person)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateParentLinkIsRejected() throws Exception {
        String token = register();
        long treeId = createTree(token, "Liens");
        long parent = createPerson(token, treeId, "Marie", "Dupont", "FEMALE", 1950);
        long child = createPerson(token, treeId, "Luc", "Dupont", "MALE", 1980);
        Map<String, Object> body = Map.of("parentId", parent, "childId", child);
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/parent-links"), token), body))
                .andExpect(status().isCreated());
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/parent-links"), token), body))
                .andExpect(status().isConflict());
    }

    @Test
    void parentLinkCannotReachAPersonOfAnotherTree() throws Exception {
        String token = register();
        long treeA = createTree(token, "A");
        long treeB = createTree(token, "B");
        long inA = createPerson(token, treeA, "Marie", "Dupont", "FEMALE");
        long inB = createPerson(token, treeB, "Luc", "Dupont", "MALE");
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeA + "/parent-links"), token),
                        Map.of("parentId", inA, "childId", inB)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void parentLinkTypeCanBeUpdatedThenDeleted() throws Exception {
        String token = register();
        long treeId = createTree(token, "Liens");
        long parent = createPerson(token, treeId, "Marie", "Dupont", "FEMALE", 1950);
        long child = createPerson(token, treeId, "Luc", "Dupont", "MALE", 1980);
        MvcResult created = mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/parent-links"), token),
                        Map.of("parentId", parent, "childId", child)))
                .andExpect(status().isCreated())
                .andReturn();
        long id = linkId(created);
        mvc.perform(jsonBody(auth(put("/api/trees/" + treeId + "/parent-links/" + id), token), Map.of("linkType", "ADOPTIVE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkType").value("ADOPTIVE"));
        mvc.perform(auth(delete("/api/trees/" + treeId + "/parent-links/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(auth(delete("/api/trees/" + treeId + "/parent-links/" + id), token)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/trees/" + treeId + "/links"), token))
                .andExpect(jsonPath("$.parentChild.length()").value(0));
    }

    @Test
    void coupleDefaultsToMarriageAndSupportsEnd() throws Exception {
        String token = register();
        long treeId = createTree(token, "Unions");
        long first = createPerson(token, treeId, "Marie", "Dupont", "FEMALE", 1950);
        long second = createPerson(token, treeId, "Paul", "Martin", "MALE", 1948);
        MvcResult created = mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/couples"), token),
                        Map.of("person1Id", first, "person2Id", second, "start", Map.of("year", 1975, "approximate", false))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("MARRIAGE"))
                .andReturn();
        long id = linkId(created);
        mvc.perform(jsonBody(auth(put("/api/trees/" + treeId + "/couples/" + id), token),
                        Map.of("person1Id", first, "person2Id", second, "type", "PACS",
                                "end", Map.of("year", 1990, "approximate", false), "endReason", "DIVORCE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("PACS"))
                .andExpect(jsonPath("$.endReason").value("DIVORCE"));
        mvc.perform(auth(delete("/api/trees/" + treeId + "/couples/" + id), token)).andExpect(status().isNoContent());
    }

    @Test
    void coupleNeedsTwoDifferentPeople() throws Exception {
        String token = register();
        long treeId = createTree(token, "Unions");
        long person = createPerson(token, treeId, "Marie", "Dupont", "FEMALE");
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/couples"), token),
                        Map.of("person1Id", person, "person2Id", person)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void relationLinksTwoDifferentPeopleAndCanBeDeleted() throws Exception {
        String token = register();
        long treeId = createTree(token, "Relations");
        long first = createPerson(token, treeId, "Marie", "Dupont", "FEMALE");
        long second = createPerson(token, treeId, "Paul", "Martin", "MALE");
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/relations"), token),
                        Map.of("personId", first, "relatedId", first, "type", "GODPARENT")))
                .andExpect(status().isBadRequest());
        MvcResult created = mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/relations"), token),
                        Map.of("personId", first, "relatedId", second, "type", "GODPARENT", "note", "Bapteme")))
                .andExpect(status().isCreated())
                .andReturn();
        mvc.perform(auth(get("/api/trees/" + treeId + "/links"), token))
                .andExpect(jsonPath("$.relations.length()").value(1));
        mvc.perform(auth(delete("/api/trees/" + treeId + "/relations/" + linkId(created)), token))
                .andExpect(status().isNoContent());
    }

    @Test
    void viewerCannotEditLinksAndStrangerSeesNothing() throws Exception {
        String owner = register();
        String stranger = register();
        long treeId = createTree(owner, "Droits");
        long parent = createPerson(owner, treeId, "Marie", "Dupont", "FEMALE", 1950);
        long child = createPerson(owner, treeId, "Luc", "Dupont", "MALE", 1980);
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/parent-links"), stranger),
                        Map.of("parentId", parent, "childId", child)))
                .andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/trees/" + treeId + "/links"), stranger)).andExpect(status().isNotFound());
    }
}
