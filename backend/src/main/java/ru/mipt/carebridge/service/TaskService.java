package ru.mipt.carebridge.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import ru.mipt.carebridge.dto.TaskRequest;
import ru.mipt.carebridge.dto.TaskResponse;
import ru.mipt.carebridge.dto.UserRef;
import ru.mipt.carebridge.entity.Task;
import ru.mipt.carebridge.entity.TaskStatus;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.TaskProblem;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.TaskRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TaskService {
    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository tasks;
    private final CircleMemberRepository members;
    private final UserRepository users;
    private final PermissionMatrix permissions;
    private final GarageStorageService storage;

    public TaskService(TaskRepository tasks, CircleMemberRepository members, UserRepository users,
                       PermissionMatrix permissions, GarageStorageService storage) {
        this.tasks = tasks;
        this.members = members;
        this.users = users;
        this.permissions = permissions;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(UUID circleId, String email) {
        requireMember(circleId, email);
        return tasks.findAllByCircleIdOrderByCreatedAtDescIdAsc(circleId).stream()
                .map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse get(UUID circleId, UUID taskId, String email) {
        requireMember(circleId, email);
        return response(find(circleId, taskId));
    }

    @Transactional
    public TaskResponse create(UUID circleId, String email, TaskRequest request) {
        UUID userId = requireMember(circleId, email);
        User assignee = null;
        if (request.assigneeId() != null) {
            if (!members.existsByCircleIdAndUserId(circleId, request.assigneeId())) {
                throw new TaskProblem(HttpStatus.BAD_REQUEST, "Исполнитель должен быть участником круга");
            }
            assignee = users.getReferenceById(request.assigneeId());
        }
        return response(tasks.save(new Task(circleId, userId, Instant.now(), request, assignee)));
    }

    @Transactional
    public TaskResponse claim(UUID circleId, UUID taskId, String email) {
        UUID userId = requireMember(circleId, email);
        int updated = tasks.claim(circleId, taskId, userId);
        Task task = find(circleId, taskId);
        if (updated == 0) {
            UserRef assignee = assignee(task);
            throw new TaskProblem(HttpStatus.CONFLICT, "Задачу уже взял участник «" + assignee.getName() + "»", assignee);
        }
        return response(task);
    }

    @Transactional
    public TaskResponse complete(UUID circleId, UUID taskId, String email, MultipartFile file) {
        UUID userId = requireMember(circleId, email);
        Task task = tasks.findForCompletion(circleId, taskId).orElseThrow(TaskService::notFound);
        if (task.getAssignee() == null || !userId.equals(task.getAssignee().getId())) {
            throw new TaskProblem(HttpStatus.FORBIDDEN, "Выполнить задачу может только исполнитель");
        }
        if (task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new TaskProblem(HttpStatus.CONFLICT, "Задача уже выполнена");
        }
        if (file == null) {
            task.complete(Instant.now(), null);
            return response(task);
        }

        ProfileService.validatePhoto(file);
        byte[] content = ProfileService.readPhoto(file);
        String key = "circles/" + circleId + "/tasks/" + taskId + "/" + UUID.randomUUID();
        task.complete(Instant.now(), key);
        TaskResponse response = response(task);
        tasks.flush();
        deletePhotoOnRollback(key);
        storage.put(key, content, file.getContentType());
        return response;
    }

    private UUID requireMember(UUID circleId, String email) {
        UUID userId = users.findByEmail(email).orElseThrow(UserNotFoundException::new).getId();
        permissions.require(circleId, userId, PermissionMatrix.Section.CIRCLE, PermissionMatrix.Action.READ);
        return userId;
    }

    private Task find(UUID circleId, UUID taskId) {
        return tasks.findByIdAndCircleId(taskId, circleId).orElseThrow(TaskService::notFound);
    }

    private static TaskProblem notFound() {
        return new TaskProblem(HttpStatus.NOT_FOUND, "Задача не найдена");
    }

    private TaskResponse response(Task task) {
        String photoUrl = task.getPhotoKey() == null ? null : storage.signedUrl(task.getPhotoKey());
        return TaskResponse.from(task, assignee(task), photoUrl);
    }

    private static UserRef assignee(Task task) {
        User user = task.getAssignee();
        return user == null ? null : new UserRef(user.getId(), user.getName());
    }

    private void deletePhotoOnRollback(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        storage.delete(key);
                    } catch (GarageStorageService.StorageUnavailableException exception) {
                        log.warn("Не удалось удалить фото задачи {}", key, exception);
                    }
                }
            }
        });
    }
}
