package com.example.ci.task;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Service;

@Service
public class TaskService {

    static final int MAX_TITLE_LENGTH = 100;

    private final Map<Long, Task> tasks = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public List<Task> findAll() {
        return tasks.values().stream()
                .sorted(Comparator.comparingLong(Task::id))
                .toList();
    }

    public Task create(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Title must not be blank");
        }
        String cleaned = title.strip();
        if (cleaned.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException(
                    "Title must be at most " + MAX_TITLE_LENGTH + " characters");
        }
        Task task = new Task(sequence.incrementAndGet(), cleaned, false);
        tasks.put(task.id(), task);
        return task;
    }

    public Task toggle(long id) {
        Task updated = tasks.computeIfPresent(id, (key, current) -> current.toggled());
        if (updated == null) {
            throw new TaskNotFoundException(id);
        }
        return updated;
    }

    public void delete(long id) {
        if (tasks.remove(id) == null) {
            throw new TaskNotFoundException(id);
        }
    }
}
