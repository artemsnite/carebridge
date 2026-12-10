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
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.Task;
import ru.mipt.carebridge.entity.TaskStatus;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.TaskProblem;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.notification.NotificationDispatcher;
import ru.mipt.carebridge.notification.NotificationEvent;
import ru.mipt.carebridge.notification.NotificationType;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.TaskRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** Задачи круга по контракту 0.5.0 (TASK-01–03) */
@Service
public class TaskService {
    private static final Logger log = LoggerFactory.getLogger(TaskService.class);
    /** Выполненные задачи показываем за последние 30 дней */
    private static final int DONE_DAYS = 30;

    private final TaskRepository tasks;
    private final CircleMemberRepository members;
    private final UserRepository users;
    private final PermissionMatrix permissions;
    private final GarageStorageService storage;
    private final NotificationDispatcher notifications;

    public TaskService(TaskRepository tasks, CircleMemberRepository members, UserRepository users,
                       PermissionMatrix permissions, GarageStorageService storage,
                       NotificationDispatcher notifications) {
        this.tasks = tasks;
        this.members = members;
        this.users = users;
        this.permissions = permissions;
        this.storage = storage;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(UUID circleId, String email, TaskStatus status) {
        actor(circleId, email);
        return tasks.findForList(circleId, Instant.now().minus(DONE_DAYS, ChronoUnit.DAYS)).stream()
                .filter(task -> status == null || task.getStatus() == status)
                .map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse get(UUID circleId, UUID taskId, String email) {
        actor(circleId, email);
        return response(find(circleId, taskId));
    }

    /** С исполнителем задача сразу «В работе», и ему приходит уведомление */
    @Transactional
    public TaskResponse create(UUID circleId, String email, TaskRequest request) {
        Actor actor = actor(circleId, email);
        notRecipient(actor);
        Task task = new Task(circleId, actor.user(), Instant.now(), request);
        if (request.assigneeId() != null) {
            task.assign(assignee(circleId, request.assigneeId()), actor.user(), Instant.now());
        }
        tasks.save(task);
        notifyAssignee(task, actor);
        return response(task);
    }

    @Transactional
    public TaskResponse update(UUID circleId, UUID taskId, String email, TaskRequest request) {
        Actor actor = actor(circleId, email);
        Task task = locked(circleId, taskId);
        authorOrOwner(actor, task);
        task.update(request);
        return response(task);
    }

    @Transactional
    public void delete(UUID circleId, UUID taskId, String email) {
        Actor actor = actor(circleId, email);
        Task task = locked(circleId, taskId);
        authorOrOwner(actor, task);
        String photo = task.getPhotoKey();
        tasks.delete(task);
        if (photo != null) {
            deletePhotoAfterCommit(photo);
        }
    }

    /** Назначить или снять исполнителя: автор, владелец и родственник */
    @Transactional
    public TaskResponse assign(UUID circleId, UUID taskId, String email, UUID assigneeId) {
        Actor actor = actor(circleId, email);
        Task task = locked(circleId, taskId);
        boolean family = actor.role() == CircleRole.OWNER || actor.role() == CircleRole.RELATIVE;
        if (!family && !isAuthor(actor, task)) {
            throw new TaskProblem(HttpStatus.FORBIDDEN, "Назначать исполнителя могут автор задачи и семья");
        }
        if (task.getStatus() == TaskStatus.DONE) {
            throw new TaskProblem(HttpStatus.CONFLICT, "Задача уже выполнена");
        }
        String oldPhoto = task.getPhotoKey();
        task.assign(assigneeId == null ? null : assignee(circleId, assigneeId), actor.user(), Instant.now());
        if (oldPhoto != null && task.getPhotoKey() == null) {
            deletePhotoAfterCommit(oldPhoto);
        }
        notifyAssignee(task, actor);
        return response(task);
    }

    /** «Беру на себя» (TASK-02): одно условное обновление, второй получает 409 с тем, кто взял */
    @Transactional
    public TaskResponse take(UUID circleId, UUID taskId, String email) {
        Actor actor = actor(circleId, email);
        notRecipient(actor);
        int updated = tasks.take(circleId, taskId, actor.user().getId());
        Task task = find(circleId, taskId);
        if (updated == 0) {
            if (task.getStatus() == TaskStatus.DONE) {
                throw new TaskProblem(HttpStatus.CONFLICT, "Задача уже выполнена");
            }
            UserRef assignee = ref(task.getAssignee());
            throw new TaskProblem(HttpStatus.CONFLICT, "Уже взял " + assignee.getName(), assignee);
        }
        return response(task);
    }

    /** «Не смогу»: исполнитель отказывается, задача снова открыта */
    @Transactional
    public TaskResponse release(UUID circleId, UUID taskId, String email) {
        Actor actor = actor(circleId, email);
        Task task = locked(circleId, taskId);
        onlyAssignee(actor, task);
        if (task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new TaskProblem(HttpStatus.CONFLICT, "Задача уже выполнена");
        }
        String oldPhoto = task.getPhotoKey();
        task.assign(null, null, Instant.now());
        if (oldPhoto != null) {
            deletePhotoAfterCommit(oldPhoto);
        }
        return response(task);
    }

    /** «Выполнена» (TASK-03): только исполнитель; открытую задачу сначала берут */
    @Transactional
    public TaskResponse complete(UUID circleId, UUID taskId, String email) {
        Actor actor = actor(circleId, email);
        Task task = locked(circleId, taskId);
        if (task.getStatus() == TaskStatus.OPEN) {
            throw new TaskProblem(HttpStatus.CONFLICT, "Сначала возьмите задачу");
        }
        onlyAssignee(actor, task);
        if (task.getStatus() == TaskStatus.DONE) {
            throw new TaskProblem(HttpStatus.CONFLICT, "Задача уже выполнена");
        }
        task.complete(Instant.now());
        return response(task);
    }

    /** Фото чека или результата — до отметки «Выполнена», только исполнитель */
    @Transactional
    public TaskResponse uploadPhoto(UUID circleId, UUID taskId, String email, MultipartFile file) {
        Actor actor = actor(circleId, email);
        Task task = locked(circleId, taskId);
        onlyAssignee(actor, task);
        ProfileService.validatePhoto(file);
        byte[] content = ProfileService.readPhoto(file);
        String oldPhoto = task.getPhotoKey();
        String key = "circles/" + circleId + "/tasks/" + taskId + "/" + UUID.randomUUID();
        task.attachPhoto(key);
        TaskResponse response = response(task);
        tasks.flush();
        deletePhotoOnRollback(key);
        storage.put(key, content, file.getContentType());
        if (oldPhoto != null) {
            deletePhotoAfterCommit(oldPhoto);
        }
        return response;
    }

    private Actor actor(UUID circleId, String email) {
        User user = users.findByEmail(email).orElseThrow(UserNotFoundException::new);
        CircleRole role = permissions.require(circleId, user.getId(),
                PermissionMatrix.Section.CIRCLE, PermissionMatrix.Action.READ);
        return new Actor(user, role);
    }

    private void notRecipient(Actor actor) {
        if (actor.role() == CircleRole.RECIPIENT) {
            throw new TaskProblem(HttpStatus.FORBIDDEN, "Подопечный только читает задачи");
        }
    }

    private boolean isAuthor(Actor actor, Task task) {
        return task.getCreatedBy().getId().equals(actor.user().getId());
    }

    private void authorOrOwner(Actor actor, Task task) {
        if (!isAuthor(actor, task) && actor.role() != CircleRole.OWNER) {
            throw new TaskProblem(HttpStatus.FORBIDDEN, "Менять задачу могут её автор и владелец круга");
        }
    }

    private void onlyAssignee(Actor actor, Task task) {
        if (task.getAssignee() == null || !task.getAssignee().getId().equals(actor.user().getId())) {
            throw new TaskProblem(HttpStatus.FORBIDDEN, "Это может только исполнитель задачи");
        }
    }

    /** Исполнитель — участник круга, но не подопечный */
    private User assignee(UUID circleId, UUID userId) {
        var member = members.findByCircleIdAndUserId(circleId, userId);
        if (member.isEmpty() || member.get().getRole() == CircleRole.RECIPIENT) {
            throw new TaskProblem(HttpStatus.BAD_REQUEST, "Исполнитель должен быть участником круга, не подопечным");
        }
        return users.getReferenceById(userId);
    }

    private void notifyAssignee(Task task, Actor actor) {
        User assignee = task.getAssignee();
        if (assignee == null || assignee.getId().equals(actor.user().getId())) {
            return;
        }
        notifications.dispatch(new NotificationEvent(
                "task:" + task.getId() + ":assigned:" + assignee.getId() + ":" + task.getTakenAt(),
                task.getCircleId(), assignee.getId(), NotificationType.TASK_ASSIGNED,
                actor.user().getName() + " поручает вам: " + task.getTitle(),
                task.getDueDate() == null ? null : "Срок — " + task.getDueDate(),
                null, null, null, task.getId()
        ));
    }

    private Task find(UUID circleId, UUID taskId) {
        return tasks.findByIdAndCircleId(taskId, circleId).orElseThrow(TaskService::notFound);
    }

    private Task locked(UUID circleId, UUID taskId) {
        return tasks.lock(circleId, taskId).orElseThrow(TaskService::notFound);
    }

    private static TaskProblem notFound() {
        return new TaskProblem(HttpStatus.NOT_FOUND, "Задача не найдена");
    }

    private TaskResponse response(Task task) {
        String photoUrl = task.getPhotoKey() == null ? null : storage.signedUrl(task.getPhotoKey());
        return new TaskResponse(task.getId(), task.getTitle(), task.getDescription(), task.getCategory(),
                task.getDueDate(), task.getStatus(), ref(task.getAssignee()), ref(task.getAssignedBy()),
                task.getTakenAt(), task.getCompletedAt(), photoUrl, ref(task.getCreatedBy()), task.getCreatedAt());
    }

    private static UserRef ref(User user) {
        return user == null ? null : new UserRef(user.getId(), user.getName());
    }

    private void deletePhotoOnRollback(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    deletePhoto(key);
                }
            }
        });
    }

    private void deletePhotoAfterCommit(String key) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deletePhoto(key);
            }
        });
    }

    private void deletePhoto(String key) {
        try {
            storage.delete(key);
        } catch (GarageStorageService.StorageUnavailableException exception) {
            log.warn("Не удалось удалить фото задачи {}", key, exception);
        }
    }

    private record Actor(User user, CircleRole role) {
    }
}
