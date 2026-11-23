package com.familytree;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TrashApiTest extends IntegrationTestSupport {

    @Test
    void deletedPersonMovesToTrashAndLeavesTheTree() throws Exception {
        String token = register();
        long treeId = createTree(token, "Corbeille");
        long person = createPerson(token, treeId, "Jeanne", "Martin", "FEMALE");
        createPerson(token, treeId, "Paul", "Martin", "MALE");
        mvc.perform(auth(delete("/api/persons/" + person), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trees/" + treeId + "/persons"), token))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(auth(get("/api/trees/" + treeId + "/trash"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(person));
        mvc.perform(auth(get("/api/persons/" + person), token)).andExpect(status().isNotFound());
    }

    @Test
    void restoredPersonComesBack() throws Exception {
        String token = register();
        long treeId = createTree(token, "Corbeille");
        long person = createPerson(token, treeId, "Jeanne", "Martin", "FEMALE");
        mvc.perform(auth(delete("/api/persons/" + person), token)).andExpect(status().isNoContent());
        mvc.perform(auth(post("/api/persons/" + person + "/restore"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jeanne"));
        mvc.perform(auth(get("/api/trees/" + treeId + "/trash"), token))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(auth(get("/api/persons/" + person), token)).andExpect(status().isOk());
    }

    @Test
    void purgeRequiresThePersonToBeInTheTrashFirst() throws Exception {
        String token = register();
        long treeId = createTree(token, "Corbeille");
        long person = createPerson(token, treeId, "Jeanne", "Martin", "FEMALE");
        mvc.perform(auth(delete("/api/persons/" + person + "/purge"), token)).andExpect(status().isConflict());
        mvc.perform(auth(delete("/api/persons/" + person), token)).andExpect(status().isNoContent());
        mvc.perform(auth(delete("/api/persons/" + person + "/purge"), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trees/" + treeId + "/trash"), token))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(auth(post("/api/persons/" + person + "/restore"), token)).andExpect(status().isNotFound());
    }

    @Test
    void emptyingTheTrashRemovesEverythingInIt() throws Exception {
        String token = register();
        long treeId = createTree(token, "Corbeille");
        long first = createPerson(token, treeId, "Jeanne", "Martin", "FEMALE");
        long second = createPerson(token, treeId, "Paul", "Martin", "MALE");
        long kept = createPerson(token, treeId, "Luc", "Martin", "MALE");
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/persons/bulk-delete"), token),
                        Map.of("ids", new long[] {first, second})))
                .andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trees/" + treeId + "/trash"), token))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(auth(delete("/api/trees/" + treeId + "/trash"), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trees/" + treeId + "/trash"), token))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(auth(get("/api/persons/" + kept), token)).andExpect(status().isOk());
    }

    @Test
    void childOfADeletedParentBecomesFloating() throws Exception {
        String token = register();
        long treeId = createTree(token, "Flottant");
        long parent = createPerson(token, treeId, "Marie", "Dupont", "FEMALE", 1950);
        long child = createPerson(token, treeId, "Luc", "Dupont", "MALE", 1980);
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/parent-links"), token),
                        Map.of("parentId", parent, "childId", child)))
                .andExpect(status().isCreated());
        mvc.perform(auth(get("/api/persons/" + child), token)).andExpect(jsonPath("$.floating").value(false));
        mvc.perform(auth(delete("/api/persons/" + parent), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/persons/" + child), token)).andExpect(jsonPath("$.floating").value(true));
        mvc.perform(auth(post("/api/persons/" + parent + "/restore"), token)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/persons/" + child), token)).andExpect(jsonPath("$.floating").value(false));
    }

    @Test
    void trashIsHiddenFromViewersAndStrangers() throws Exception {
        String owner = register();
        String stranger = register();
        long treeId = createTree(owner, "Corbeille");
        long person = createPerson(owner, treeId, "Jeanne", "Martin", "FEMALE");
        mvc.perform(auth(delete("/api/persons/" + person), owner)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trees/" + treeId + "/trash"), stranger)).andExpect(status().isNotFound());
        mvc.perform(auth(post("/api/persons/" + person + "/restore"), stranger)).andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/persons/" + person + "/purge"), stranger)).andExpect(status().isNotFound());
    }
}
