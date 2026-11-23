package com.familytree;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:familytree;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "app.registration-open=true",
        "app.jwt.secret=test-secret-with-at-least-32-characters-0123456789"
})
@AutoConfigureMockMvc
abstract class IntegrationTestSupport {

    protected static final String PASSWORD = "motdepasse-solide";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper json;

    protected String registerBody(String email) throws Exception {
        return json.writeValueAsString(Map.of(
                "email", email,
                "password", PASSWORD,
                "displayName", "Test",
                "consent", true,
                "locale", "fr"));
    }

    protected String register() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(UUID.randomUUID() + "@example.test")))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    protected MockHttpServletRequestBuilder jsonBody(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    protected long createTree(String token, String name) throws Exception {
        MvcResult result = mvc.perform(jsonBody(auth(post("/api/trees"), token), Map.of("name", name)))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    protected long createPerson(String token, long treeId, String first, String last, String sex, int birthYear) throws Exception {
        Map<String, Object> body = Map.of(
                "firstName", first,
                "lastName", last,
                "sex", sex,
                "birth", Map.of("year", birthYear, "approximate", true));
        MvcResult result = mvc.perform(jsonBody(auth(post("/api/trees/" + treeId + "/persons"), token), body))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    protected long createPerson(String token, long treeId, String first, String last, String sex) throws Exception {
        return createPerson(token, treeId, first, last, sex, 1900);
    }
}
