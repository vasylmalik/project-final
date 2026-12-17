package com.javarush.jira.bugtracking.attachment;

import com.javarush.jira.bugtracking.ObjectType;
import com.javarush.jira.common.error.IllegalRequestDataException;
import com.javarush.jira.common.error.NotFoundException;
import com.javarush.jira.login.AuthUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static com.javarush.jira.common.BaseHandler.createdResponse;

@RestController
@RequestMapping(value = AttachmentController.REST_URL, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Slf4j
public class AttachmentController {
    static final String REST_URL = "/api/attachments";
    private final AttachmentRepository repository;
    private final AttachmentAccess access;

    @Transactional
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Attachment> upload(@RequestPart MultipartFile file, @RequestParam ObjectType type,
                                             @RequestParam Long objectId, @AuthenticationPrincipal AuthUser authUser) {
        access.requireAccess(objectId, type);
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.contains("/") || name.contains("\\")
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalRequestDataException("Invalid attachment name");
        }
        String path = FileUtil.getPath(type.toString());
        Attachment attachment = new Attachment(null, path, objectId, type, authUser.id(), name);
        Attachment created = repository.save(attachment);
        String fileName = UUID.randomUUID().toString();
        attachment.setFileLink(attachment.getFileLink() + fileName);
        FileUtil.upload(file, path, fileName);
        return createdResponse(REST_URL, created);
    }

    @Transactional
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        log.debug("delete file id = {}", id);
        Attachment attachment = repository.getExisted(id);
        access.requireAccess(attachment.getObjectId(), attachment.getObjectType());
        if (!AuthUser.get().isAdmin() && attachment.getUserId() != AuthUser.authId()) {
            throw new NotFoundException("Attachment unavailable");
        }
        repository.deleteExisted(id);
        FileUtil.delete(attachment.getFileLink());
    }

    @GetMapping(value = "/download/{id}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<Resource> download(@PathVariable long id) {
        log.debug("download file id = {}", id);
        Attachment attachment = repository.getExisted(id);
        access.requireAccess(attachment.getObjectId(), attachment.getObjectType());
        Resource resource = FileUtil.download(attachment.getFileLink());
        return ResponseEntity.ok()
                .header("Content-Disposition", ContentDisposition.attachment()
                        .filename(attachment.getName(), StandardCharsets.UTF_8).build().toString())
                .body(resource);
    }

    @GetMapping("/for-object")
    public List<Attachment> getAllForObject(@RequestParam long objectId, @RequestParam ObjectType type) {
        log.info("get all attachment by objectId = {}", objectId);
        access.requireAccess(objectId, type);
        return repository.getAllForObject(objectId, type);
    }

    @GetMapping
    public List<Attachment> getAll() {
        log.info("get all attachment");
        if (!AuthUser.get().isAdmin()) throw new NotFoundException("Attachment list unavailable");
        return repository.findAll();
    }
}
