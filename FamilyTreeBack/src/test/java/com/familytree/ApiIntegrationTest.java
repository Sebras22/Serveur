package com.familytree;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiIntegrationTest extends IntegrationTestSupport {

    @Test
    void protectedEndpointsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/trees")).andExpect(status().isUnauthorized());
    }

    @Test
    void registerRejectsShortPasswordAndMissingConsent() throws Exception {
        Map<String, Object> shortPassword = Map.of(
                "email", "short@example.test", "password", "court", "displayName", "A", "consent", true);
        mvc.perform(jsonBody(post("/api/auth/register"), shortPassword)).andExpect(status().isBadRequest());
        Map<String, Object> noConsent = Map.of(
                "email", "noconsent@example.test", "password", PASSWORD, "displayName", "B", "consent", false);
        mvc.perform(jsonBody(post("/api/auth/register"), noConsent)).andExpect(status().isBadRequest());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String body = registerBody("dup@example.test");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void loginRejectsWrongPasswordAndAcceptsRightOne() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody("login@example.test")))
                .andExpect(status().isOk());
        mvc.perform(jsonBody(post("/api/auth/login"), Map.of("email", "login@example.test", "password", "mauvais-mot-de-passe")))
                .andExpect(status().isUnauthorized());
        mvc.perform(jsonBody(post("/api/auth/login"), Map.of("email", "login@example.test", "password", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void treeLifecycleAndPersonCount() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille");
        createPerson(token, treeId, "Jeanne", "Martin", "FEMALE");
        createPerson(token, treeId, "Paul", "Martin", "MALE");
        mvc.perform(auth(get("/api/trees"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Famille"))
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[0].personCount").value(2));
        mvc.perform(auth(get("/api/trees/" + treeId + "/persons"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(auth(delete("/api/trees/" + treeId), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/trees/" + treeId + "/persons"), token)).andExpect(status().isNotFound());
    }

    @Test
    void personRequiresFirstNameLastNameAndSex() throws Exception {
        String token = register();
        long treeId = createTree(token, "Validation");
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/persons"), token),
                        Map.of("firstName", "", "lastName", "X", "sex", "MALE")))
                .andExpect(status().isBadRequest());
        mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/persons"), token),
                        Map.of("firstName", "A", "lastName", "X")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherUserCannotSeeOrModifyTheTree() throws Exception {
        String owner = register();
        String stranger = register();
        long treeId = createTree(owner, "Prive");
        createPerson(owner, treeId, "Jeanne", "Martin", "FEMALE");
        mvc.perform(auth(get("/api/trees/" + treeId + "/persons"), stranger)).andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/trees/" + treeId), stranger)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/trees"), stranger))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void gedcomExportCanBeImportedBack() throws Exception {
        String token = register();
        long treeId = createTree(token, "Export");
        createPerson(token, treeId, "Jeanne", "Martin", "FEMALE");
        createPerson(token, treeId, "Paul", "Durand", "MALE");
        MvcResult exported = mvc.perform(auth(get("/api/trees/" + treeId + "/gedcom"), token))
                .andExpect(status().isOk())
                .andReturn();
        String ged = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(ged.contains("Jeanne"));
        assertTrue(ged.contains("Durand"));
        MockMultipartFile file = new MockMultipartFile("file", "export.ged", "text/plain", ged.getBytes(StandardCharsets.UTF_8));
        MvcResult imported = mvc.perform(auth(multipart("/api/trees/import").file(file), token))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode result = json.readTree(imported.getResponse().getContentAsString());
        assertEquals(2, result.get("persons").asInt());
    }

    @Test
    void emptyGedcomUploadIsRejected() throws Exception {
        String token = register();
        MockMultipartFile empty = new MockMultipartFile("file", "vide.ged", "text/plain", new byte[0]);
        mvc.perform(auth(multipart("/api/trees/import").file(empty), token)).andExpect(status().isBadRequest());
    }

    @Test
    void accountExportIsAvailable() throws Exception {
        String token = register();
        createTree(token, "Mon arbre");
        mvc.perform(auth(get("/api/me/export"), token)).andExpect(status().isOk());
    }

    @Test
    void photosAreNotSupported() throws Exception {
        String token = register();
        long treeId = createTree(token, "Sans photo");
        long person = createPerson(token, treeId, "Jeanne", "Martin", "FEMALE");
        mvc.perform(auth(get("/api/persons/" + person), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasPhoto").doesNotExist());
        MockMultipartFile image = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[] {1, 2, 3});
        mvc.perform(auth(multipart("/api/persons/" + person + "/photo").file(image), token))
                .andExpect(status().is4xxClientError());
        mvc.perform(auth(get("/api/persons/" + person + "/photo"), token)).andExpect(status().isNotFound());
    }
}
