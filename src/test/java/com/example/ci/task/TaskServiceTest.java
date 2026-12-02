package com.example.ci.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TaskServiceTest {

    private TaskService service;

    @BeforeEach
    void setUp() {
        service = new TaskService();
    }

    @Test
    void createAssignsIncrementingIdsAndStartsNotDone() {
        Task first = service.create("Write Jenkinsfile");
        Task second = service.create("Add Selenium tests");

        assertThat(first.id()).isEqualTo(1);
        assertThat(second.id()).isEqualTo(2);
        assertThat(first.done()).isFalse();
    }

    @Test
    void createStripsSurroundingWhitespace() {
        assertThat(service.create("  Build image  ").title()).isEqualTo("Build image");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "   \n"})
    void createRejectsBlankTitles(String title) {
        assertThatThrownBy(() -> service.create(title))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Title must not be blank");
    }

    @Test
    void createRejectsTitlesLongerThanLimit() {
        String tooLong = "x".repeat(TaskService.MAX_TITLE_LENGTH + 1);

        assertThatThrownBy(() -> service.create(tooLong))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most");
    }

    @Test
    void createAcceptsTitleExactlyAtLimit() {
        String atLimit = "x".repeat(TaskService.MAX_TITLE_LENGTH);

        assertThat(service.create(atLimit).title()).hasSize(TaskService.MAX_TITLE_LENGTH);
    }

    @Test
    void toggleFlipsDoneBackAndForth() {
        Task task = service.create("Deploy to staging");

        assertThat(service.toggle(task.id()).done()).isTrue();
        assertThat(service.toggle(task.id()).done()).isFalse();
    }

    @Test
    void toggleUnknownTaskThrowsNotFound() {
        assertThatThrownBy(() -> service.toggle(42))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessage("Task 42 not found");
    }

    @Test
    void deleteRemovesTask() {
        Task task = service.create("Archive artifacts");

        service.delete(task.id());

        assertThat(service.findAll()).isEmpty();
    }

    @Test
    void deleteUnknownTaskThrowsNotFound() {
        assertThatThrownBy(() -> service.delete(7)).isInstanceOf(TaskNotFoundException.class);
    }

    @Test
    void findAllReturnsTasksInCreationOrder() {
        service.create("one");
        service.create("two");
        service.create("three");

        assertThat(service.findAll()).extracting(Task::title).containsExactly("one", "two", "three");
    }
}
