package com.javarush.jira.bugtracking.task;

import com.javarush.jira.AbstractControllerTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaskDurationsTest extends AbstractControllerTest {
    @Autowired private TaskService service;
    @Autowired private TaskRepository tasks;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void sumsMatchingMilestonesAndIgnoresUnpairedAndDuplicateEvents() {
        jdbc.update("delete from activity where task_id=1");
        jdbc.update("""
                insert into activity(author_id,task_id,updated,status_code) values
                (1,1,'2025-01-01 09:00:00','done'),
                (1,1,'2025-01-01 09:10:00','in_progress'),
                (1,1,'2025-01-01 09:15:00','in_progress'),
                (1,1,'2025-01-01 09:20:00','ready_for_review'),
                (1,1,'2025-01-01 09:25:00','review'),
                (1,1,'2025-01-01 09:30:00','test'),
                (1,1,'2025-01-01 09:40:00','done'),
                (1,1,'2025-01-01 09:45:00','in_progress'),
                (1,1,'2025-01-01 09:50:00','ready_for_review'),
                (1,1,'2025-01-01 09:55:00','in_progress')
                """);
        Task task = tasks.getExisted(1L);
        assertEquals(Duration.ofMinutes(15), service.getDevelopmentDuration(task));
        assertEquals(Duration.ofMinutes(20), service.getTestingDuration(task));
    }
}
