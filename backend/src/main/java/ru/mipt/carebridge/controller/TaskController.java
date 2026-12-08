package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mipt.carebridge.dto.AssignTaskRequest;
import ru.mipt.carebridge.dto.TaskRequest;
import ru.mipt.carebridge.dto.TaskResponse;
import ru.mipt.carebridge.entity.TaskStatus;
import ru.mipt.carebridge.service.TaskService;

import java.util.List;
import java.util.UUID;

/** Задачи круга по контракту 0.5.0 (TASK-01–03) */
@RestController
@RequestMapping("/api/v1/circles/{circleId}/tasks")
public class TaskController {
    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @GetMapping
    public List<TaskResponse> list(@PathVariable UUID circleId,
                                   @RequestParam(required = false) TaskStatus status,
                                   Authentication auth) {
        return service.list(circleId, auth.getName(), status);
    }

    @GetMapping("/{taskId}")
    public TaskResponse get(@PathVariable UUID circleId, @PathVariable UUID taskId, Authentication auth) {
        return service.get(circleId, taskId, auth.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@PathVariable UUID circleId, @Valid @RequestBody TaskRequest request,
                               Authentication auth) {
        return service.create(circleId, auth.getName(), request);
    }

    @PutMapping("/{taskId}")
    public TaskResponse update(@PathVariable UUID circleId, @PathVariable UUID taskId,
                               @Valid @RequestBody TaskRequest request, Authentication auth) {
        return service.update(circleId, taskId, auth.getName(), request);
    }

    @DeleteMapping("/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID circleId, @PathVariable UUID taskId, Authentication auth) {
        service.delete(circleId, taskId, auth.getName());
    }

    @PostMapping("/{taskId}/assign")
    public TaskResponse assign(@PathVariable UUID circleId, @PathVariable UUID taskId,
                               @RequestBody(required = false) AssignTaskRequest request, Authentication auth) {
        return service.assign(circleId, taskId, auth.getName(), request == null ? null : request.assigneeId());
    }

    @PostMapping("/{taskId}/take")
    public TaskResponse take(@PathVariable UUID circleId, @PathVariable UUID taskId, Authentication auth) {
        return service.take(circleId, taskId, auth.getName());
    }

    @PostMapping("/{taskId}/release")
    public TaskResponse release(@PathVariable UUID circleId, @PathVariable UUID taskId, Authentication auth) {
        return service.release(circleId, taskId, auth.getName());
    }

    @PostMapping("/{taskId}/complete")
    public TaskResponse complete(@PathVariable UUID circleId, @PathVariable UUID taskId, Authentication auth) {
        return service.complete(circleId, taskId, auth.getName());
    }

    @PutMapping(value = "/{taskId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TaskResponse uploadPhoto(@PathVariable UUID circleId, @PathVariable UUID taskId,
                                    @RequestPart("file") MultipartFile file, Authentication auth) {
        return service.uploadPhoto(circleId, taskId, auth.getName(), file);
    }
}
