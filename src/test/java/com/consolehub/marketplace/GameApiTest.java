package com.consolehub.marketplace;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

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

    @Test
    void createWithBlankTitleReturnsBadRequest() throws Exception {
        postNewGame("   ")
            .andExpect(status().isBadRequest());
    }

    @Test
    void editWithBlankTitleReturnsBadRequest() throws Exception {
        String id = createGame();

        editGame(id, editBody("   ", 0))
            .andExpect(status().isBadRequest());
    }

    @Test
    void editWithoutVersionReturnsBadRequest() throws Exception {
        String id = createGame();
        String editWithoutVersion = """
            {
                "title": "Edited Race Game",
                "description": "Description test",
                "price": 20.99,
                "sizeMb": 100
            }
            """;

        editGame(id, editWithoutVersion)
            .andExpect(status().isBadRequest());
    }

    @Test
    void publicReadOfUnknownGameReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/games/{id}", UUID.randomUUID()))
            .andExpect(status().isNotFound());
    }

    @Test
    void adminReadOfUnknownGameReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/admin/games/{id}", UUID.randomUUID()))
            .andExpect(status().isNotFound());
    }

    @Test
    void adminReadOfUnpublishedGameReturnsTheGame() throws Exception {
        String id = createGame();

        mockMvc.perform(get("/api/v1/admin/games/{id}", id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.published").value(false));
    }

    @Test
    void editWithStaleVersionReturnsConflict() throws Exception {
        String id = createGame();

        editGame(id, editBody("First Edit", 0))
            .andExpect(status().isOk());

        editGame(id, editBody("Second Edit", 0))
            .andExpect(status().isConflict());
    }

    @Test
    void publishingAnAlreadyPublishedGameReturnsConflict() throws Exception {
        String id = createGame();

        String publishedGame = publishGame(id, 0)
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        int currentVersion = JsonPath.read(publishedGame, "$.version");

        publishGame(id, currentVersion)
            .andExpect(status().isConflict());
    }

    private ResultActions postNewGame(String title) throws Exception {
        String newGame = """
            {
                "title": "%s",
                "description": "Description test",
                "price": 20.99,
                "sizeMb": 100
            }
            """.formatted(title);

        return mockMvc.perform(post("/api/v1/admin/games")
            .contentType(MediaType.APPLICATION_JSON)
            .content(newGame));
    }

    private String createGame() throws Exception {
        String createdGame = postNewGame("Test Race Game")
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return JsonPath.read(createdGame, "$.id");
    }

    private String editBody(String title, int version) {
        return """
            {
                "title": "%s",
                "description": "Description test",
                "price": 20.99,
                "sizeMb": 100,
                "version": %d
            }
            """.formatted(title, version);
    }

    private ResultActions editGame(String id, String body) throws Exception {
        return mockMvc.perform(put("/api/v1/admin/games/{id}", id)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
    }

    private ResultActions publishGame(String id, int version) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/games/{id}/publish", id)
            .queryParam("version", String.valueOf(version)));
    }
}
