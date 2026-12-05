package ru.mipt.carebridge.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.mipt.carebridge.dto.TaskRequest;
import ru.mipt.carebridge.dto.TaskResponse;
import ru.mipt.carebridge.service.TaskService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/circles/{circleId}/tasks")
public class TaskController {
    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @GetMapping
    public List<TaskResponse> list(@PathVariable UUID circleId, Authentication auth) {
        return service.list(circleId, auth.getName());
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

    @PostMapping("/{taskId}/claim")
    public TaskResponse claim(@PathVariable UUID circleId, @PathVariable UUID taskId, Authentication auth) {
        return service.claim(circleId, taskId, auth.getName());
    }

    @PostMapping("/{taskId}/complete")
    public TaskResponse complete(@PathVariable UUID circleId, @PathVariable UUID taskId, Authentication auth) {
        return service.complete(circleId, taskId, auth.getName(), null);
    }

    @PostMapping(value = "/{taskId}/complete", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TaskResponse completeWithPhoto(@PathVariable UUID circleId, @PathVariable UUID taskId,
                                          @RequestPart("file") MultipartFile file, Authentication auth) {
        return service.complete(circleId, taskId, auth.getName(), file);
    }
}
