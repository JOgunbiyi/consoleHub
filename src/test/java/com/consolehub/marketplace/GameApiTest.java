package com.consolehub.marketplace;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.consolehub.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
public class GameApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void gameIsPubliclyVisibleOnlyAfterPublishing() throws Exception {
        String newGame = """
            {
                "title": "Test Race Game",
                "description": "Description test",
                "price": 20.99,
                "sizeMb": 100
            }
            """;

        String createdGame = mockMvc.perform(post("/api/v1/admin/games")
                .contentType(MediaType.APPLICATION_JSON)
                .content(newGame))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.published").value(false))
            .andExpect(jsonPath("$.version").value(0))
            .andReturn()
            .getResponse()
            .getContentAsString();

        String id = JsonPath.read(createdGame, "$.id");

        mockMvc.perform(get("/api/v1/games/{id}", id))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/games"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", not(hasItem(id))));

        mockMvc.perform(post("/api/v1/admin/games/{id}/publish", id)
                .queryParam("version", "0"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.published").value(true))
            .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(get("/api/v1/games"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(id)));

        mockMvc.perform(get("/api/v1/games/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.title").value("Test Race Game"))
            .andExpect(jsonPath("$.description").value("Description test"))
            .andExpect(jsonPath("$.price").value(20.99))
            .andExpect(jsonPath("$.currency").value("EUR"))
            .andExpect(jsonPath("$.sizeMb").value(100))
            .andExpect(jsonPath("$.published").value(true))
            .andExpect(jsonPath("$.version").value(1));
    }
}
