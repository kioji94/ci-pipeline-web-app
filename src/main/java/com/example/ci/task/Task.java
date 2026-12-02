package com.example.ci.task;

public record Task(long id, String title, boolean done) {

    public Task toggled() {
        return new Task(id, title, !done);
    }
}
