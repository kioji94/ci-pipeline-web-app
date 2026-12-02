package com.example.ci.task;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TaskControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TaskService service;

    @BeforeEach
    void cleanState() {
        service.findAll().forEach(task -> service.delete(task.id()));
    }

    private static String json(String title) {
        return "{\"title\":\"" + title + "\"}";
    }

    @Test
    void createReturns201WithTheNewTask() throws Exception {
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content(json("Ship it")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Ship it"))
                .andExpect(jsonPath("$.done").value(false));
    }

    @Test
    void createWithBlankTitleReturns400AndMessage() throws Exception {
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content(json("   ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Title must not be blank"));
    }

    @Test
    void listReturnsCreatedTasks() throws Exception {
        service.create("first");
        service.create("second");

        mvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("first"));
    }

    @Test
    void toggleFlipsDoneFlag() throws Exception {
        Task task = service.create("toggle me");

        mvc.perform(patch("/api/tasks/{id}/toggle", task.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));
    }

    @Test
    void toggleUnknownTaskReturns404() throws Exception {
        mvc.perform(patch("/api/tasks/{id}/toggle", 9999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Task 9999 not found"));
    }

    @Test
    void deleteReturns204ThenTaskIsGone() throws Exception {
        Task task = service.create("delete me");

        mvc.perform(delete("/api/tasks/{id}", task.id())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/tasks/{id}", task.id())).andExpect(status().isNotFound());
    }

    @Test
    void infoEndpointReportsApplicationName() throws Exception {
        mvc.perform(get("/api/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("ci-web-app"));
    }

    @Test
    void healthEndpointIsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
