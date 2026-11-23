package com.familytree;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Year;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ShareApiTest extends IntegrationTestSupport {

    private String share(String token, long treeId, Map<String, Object> body) throws Exception {
        MvcResult result = mvc.perform(jsonBody(auth(put("/api/trees/" + treeId + "/share"), token), body))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).path("token").asText(null);
    }

    @Test
    void sharingIsOffByDefault() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille");
        mvc.perform(auth(get("/api/trees/" + treeId + "/share"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("NONE"))
                .andExpect(jsonPath("$.url").doesNotExist());
    }

    @Test
    void publicShareIsReadableWithoutAccount() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille Public");
        createPerson(token, treeId, "Jeanne", "Martin", "FEMALE", 1900);
        String shareToken = share(token, treeId, Map.of("mode", "PUBLIC"));
        mvc.perform(get("/api/shared/" + shareToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Famille Public"))
                .andExpect(jsonPath("$.persons.length()").value(1));
    }

    @Test
    void unknownTokenIsNotFound() throws Exception {
        mvc.perform(get("/api/shared/jeton-inconnu")).andExpect(status().isNotFound());
    }

    @Test
    void disablingShareInvalidatesTheLink() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille");
        String shareToken = share(token, treeId, Map.of("mode", "PUBLIC"));
        mvc.perform(get("/api/shared/" + shareToken)).andExpect(status().isOk());
        share(token, treeId, Map.of("mode", "NONE"));
        mvc.perform(get("/api/shared/" + shareToken)).andExpect(status().isNotFound());
    }

    @Test
    void passwordShareRequiresTheRightPassword() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille Protegee");
        String shareToken = share(token, treeId, Map.of("mode", "PASSWORD", "password", "secret-partage"));
        mvc.perform(get("/api/shared/" + shareToken)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shared/" + shareToken).header("X-Share-Password", "mauvais-secret"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/shared/" + shareToken).header("X-Share-Password", "secret-partage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Famille Protegee"));
    }

    @Test
    void passwordShareWithoutPasswordIsRejected() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille");
        mvc.perform(jsonBody(auth(put("/api/trees/" + treeId + "/share"), token), Map.of("mode", "PASSWORD")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sharePasswordAttemptsAreLimited() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille Limitee");
        String shareToken = share(token, treeId, Map.of("mode", "PASSWORD", "password", "secret-partage"));
        for (int i = 0; i < 10; i++) {
            mvc.perform(get("/api/shared/" + shareToken).header("X-Share-Password", "essai-" + i))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/shared/" + shareToken).header("X-Share-Password", "secret-partage"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void regeneratingTheTokenBreaksTheOldLink() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille");
        String oldToken = share(token, treeId, Map.of("mode", "PUBLIC"));
        MvcResult result = mvc.perform(auth(post("/api/trees/" + treeId + "/share/regenerate"), token))
                .andExpect(status().isOk())
                .andReturn();
        String newToken = json.readTree(result.getResponse().getContentAsString()).get("token").asText();
        assertNotEquals(oldToken, newToken);
        mvc.perform(get("/api/shared/" + oldToken)).andExpect(status().isNotFound());
        mvc.perform(get("/api/shared/" + newToken)).andExpect(status().isOk());
    }

    @Test
    void livingPeopleAreMaskedForVisitors() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille Masque");
        int livingYear = Year.now().getValue() - 30;
        createPerson(token, treeId, "Alice", "Vivante", "FEMALE", livingYear);
        String shareToken = share(token, treeId, Map.of("mode", "PUBLIC"));
        mvc.perform(get("/api/shared/" + shareToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persons[0].firstName").value("Alice"))
                .andExpect(jsonPath("$.persons[0].lastName").value("Vivante"))
                .andExpect(jsonPath("$.persons[0].sex").value("UNKNOWN"))
                .andExpect(jsonPath("$.persons[0].birth.year").value(livingYear))
                .andExpect(jsonPath("$.persons[0].birth.month").doesNotExist())
                .andExpect(jsonPath("$.persons[0].birthPlace").doesNotExist());
    }

    @Test
    void sharePageExposesPreviewMetadata() throws Exception {
        String token = register();
        long treeId = createTree(token, "Famille Apercu");
        String shareToken = share(token, treeId, Map.of("mode", "PUBLIC"));
        MvcResult page = mvc.perform(get("/s/" + shareToken).accept("text/html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("og:title")))
                .andReturn();
        assertTrue(page.getResponse().getContentAsString().contains("Famille Apercu"));
        MvcResult unknown = mvc.perform(get("/s/jeton-inconnu").accept("text/html")).andReturn();
        assertFalse(unknown.getResponse().getContentAsString().contains("Famille Apercu"));
    }

    @Test
    void onlyTheOwnerCanConfigureSharing() throws Exception {
        String owner = register();
        String stranger = register();
        long treeId = createTree(owner, "Famille");
        mvc.perform(jsonBody(auth(put("/api/trees/" + treeId + "/share"), stranger), Map.of("mode", "PUBLIC")))
                .andExpect(status().isNotFound());
    }
}
