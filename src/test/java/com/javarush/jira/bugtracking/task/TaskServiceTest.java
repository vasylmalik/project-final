package com.javarush.jira.bugtracking.task;

import com.javarush.jira.BaseTests;
import com.javarush.jira.common.error.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;

import java.time.Duration;

import static com.javarush.jira.bugtracking.task.TaskTestData.DONE_TASK_ID;
import static com.javarush.jira.bugtracking.task.TaskTestData.TODO_TASK_ID;
import static org.junit.jupiter.api.Assertions.*;

@Sql(scripts = {"classpath:db/changelog.sql", "classpath:data.sql"}, config = @SqlConfig(encoding = "UTF-8"))
class TaskServiceTest extends BaseTests {

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskRepository taskRepository;

    @Test
    void getTimeInWork() {
        Task task = taskRepository.getExisted(DONE_TASK_ID);
        Duration actual = taskService.getTimeInWork(task);
        assertEquals(Duration.ofHours(4).plusMinutes(30), actual);
    }

    @Test
    void getTimeInTesting() {
        Task task = taskRepository.getExisted(DONE_TASK_ID);
        Duration actual = taskService.getTimeInTesting(task);
        assertEquals(Duration.ofHours(20).plusMinutes(30), actual);
    }

    @Test
    void getTimeWhenActivityNotFound() {
        Task todoTask = taskRepository.getExisted(TODO_TASK_ID);
        assertThrows(NotFoundException.class, () -> taskService.getTimeInWork(todoTask));
        assertThrows(NotFoundException.class, () -> taskService.getTimeInTesting(todoTask));
    }
}
