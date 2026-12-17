package com.javarush.jira.bugtracking.attachment;

import com.javarush.jira.bugtracking.ObjectType;
import com.javarush.jira.bugtracking.UserBelongRepository;
import com.javarush.jira.bugtracking.project.ProjectRepository;
import com.javarush.jira.bugtracking.sprint.SprintRepository;
import com.javarush.jira.bugtracking.task.TaskRepository;
import com.javarush.jira.common.error.NotFoundException;
import com.javarush.jira.login.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AttachmentAccess {
    private final UserBelongRepository assignments;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final SprintRepository sprints;
    private final AttachmentRepository attachments;

    private boolean allowed(long id, ObjectType type) {
        long projectId = switch (type) {
            case PROJECT -> projects.getExisted(id).id();
            case TASK -> tasks.getExisted(id).getProjectId();
            case SPRINT -> sprints.getExisted(id).getProjectId();
        };
        AuthUser user = AuthUser.get();
        return user.isAdmin()
                || assignments.existsByObjectIdAndObjectTypeAndUserIdAndEndpointIsNull(projectId, ObjectType.PROJECT, user.id())
                || type != ObjectType.PROJECT && assignments.existsByObjectIdAndObjectTypeAndUserIdAndEndpointIsNull(id, type, user.id());
    }

    void requireAccess(long id, ObjectType type) {
        if (!allowed(id, type)) throw new NotFoundException("Attachment object unavailable");
    }

    public List<Attachment> visible(long id, ObjectType type) {
        return allowed(id, type) ? attachments.getAllForObject(id, type) : List.of();
    }
}
