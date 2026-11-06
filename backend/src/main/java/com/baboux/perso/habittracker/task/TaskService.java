package com.baboux.perso.habittracker.task;

import com.baboux.perso.habittracker.category.Category;
import com.baboux.perso.habittracker.category.CategoryRepository;
import com.baboux.perso.habittracker.category.CategoryService;
import com.baboux.perso.habittracker.category.CategoryService.TagView;
import com.baboux.perso.habittracker.category.Tag;
import com.baboux.perso.habittracker.category.TagRepository;
import com.baboux.perso.habittracker.common.InvalidInputException;
import com.baboux.perso.habittracker.common.NotFoundException;
import com.baboux.perso.habittracker.common.PageInfo;
import com.baboux.perso.habittracker.user.UserTime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Limit;
import org.springframework.graphql.data.ArgumentValue;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final String CURSOR = "TaskCursor";

    /** Construit sous transaction : les résolveurs de champ ne touchent jamais une entité JPA. */
    public record TaskView(Long id, String title, String description, Priority priority,
                           TaskStatus status, OffsetDateTime dueAt, DueKind dueKind, OffsetDateTime remindAt, Long categoryId) {

        public static TaskView of(Task task) {
            return new TaskView(task.getId(), task.getTitle(), task.getDescription(), task.getPriority(), task.getStatus(),
                    utc(task.getDueAt()), task.getDueKind(), utc(task.getRemindAt()),
                    task.getCategory() == null ? null : task.getCategory().getId());
        }

        private static OffsetDateTime utc(Instant instant) {
            return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
        }
    }

    public record SubtaskView(Long id, Long taskId, String title, boolean done, int position) {

        static SubtaskView of(Subtask subtask) {
            return new SubtaskView(subtask.getId(), subtask.getTask().getId(), subtask.getTitle(),
                    subtask.isDone(), subtask.getPosition());
        }
    }

    public record TaskEdge(TaskView node, String cursor) {
    }

    public record TaskConnection(List<TaskEdge> edges, PageInfo pageInfo) {
    }

    public record CreateTaskInput(@NotBlank @Size(max = 500) String title,
                                  @Size(max = 10_000) String description,
                                  Priority priority,
                                  OffsetDateTime dueAt,
                                  DueKind dueKind,
                                  OffsetDateTime remindAt,
                                  String categoryId,
                                  List<String> tagIds) {
    }

    /**
     * Tout est optionnel : un champ absent reste inchangé, d'où le motif plutôt que {@code @NotBlank}.
     * {@code dueAt} et {@code remindAt} distinguent "absent" de "null explicite", qui efface la valeur.
     */
    public record UpdateTaskInput(@Pattern(regexp = "(?s).*\\S.*", message = "ne doit pas être vide") @Size(max = 500) String title,
                                  @Size(max = 10_000) String description,
                                  Priority priority,
                                  TaskStatus status,
                                  ArgumentValue<OffsetDateTime> dueAt,
                                  DueKind dueKind,
                                  ArgumentValue<OffsetDateTime> remindAt,
                                  String categoryId,
                                  List<String> tagIds) {
    }

    private final TaskRepository taskRepository;
    private final SubtaskRepository subtaskRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final CategoryService categoryService;
    private final UserTime userTime;
    private final Clock clock;

    public TaskService(TaskRepository taskRepository, SubtaskRepository subtaskRepository,
                       CategoryRepository categoryRepository, TagRepository tagRepository, CategoryService categoryService,
                       UserTime userTime, Clock clock) {
        this.taskRepository = taskRepository;
        this.subtaskRepository = subtaskRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.categoryService = categoryService;
        this.userTime = userTime;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TaskView get(Long userId, Long taskId) {
        return TaskView.of(owned(userId, taskId));
    }

    @Transactional(readOnly = true)
    public TaskConnection list(Long userId, Integer first, String after) {
        int size = first == null ? DEFAULT_PAGE_SIZE : first;
        long afterId = after == null ? 0 : GlobalId.decode(CURSOR, after);
        // Une ligne de plus que demandé : c'est elle qui dit s'il reste une page.
        List<Task> rows = taskRepository.findPage(userId, afterId, Limit.of(size + 1));
        List<TaskEdge> edges = rows.stream()
                .limit(size)
                .map(task -> new TaskEdge(TaskView.of(task), GlobalId.encode(CURSOR, task.getId())))
                .toList();
        PageInfo pageInfo = new PageInfo(rows.size() > size, after != null,
                edges.isEmpty() ? null : edges.getFirst().cursor(),
                edges.isEmpty() ? null : edges.getLast().cursor());
        return new TaskConnection(edges, pageInfo);
    }

    @Transactional
    public TaskView create(Long userId, CreateTaskInput input) {
        TaskTitleParser.ParsedTitle parsed = TaskTitleParser.parse(input.title());
        if (parsed.title().isEmpty()) {
            throw new InvalidInputException("Cette tâche n'a pas de titre");
        }
        Task task = new Task(userId, parsed.title());
        task.setDescription(input.description());
        applyDeadline(task, input.dueAt(), input.dueKind());
        task.setRemindAt(input.remindAt() == null ? null : input.remindAt().toInstant());
        if (input.priority() != null) {
            task.setPriority(input.priority());
        }
        if (input.categoryId() != null) {
            task.setCategory(ownedCategory(userId, input.categoryId()));
        }
        Set<Tag> tags = new HashSet<>(categoryService.findOrCreateTags(userId, parsed.tags()));
        if (input.tagIds() != null) {
            tags.addAll(ownedTags(userId, input.tagIds()));
        }
        task.setTags(tags);
        return TaskView.of(taskRepository.saveAndFlush(task));
    }

    @Transactional
    public TaskView update(Long userId, Long taskId, UpdateTaskInput input) {
        Task task = owned(userId, taskId);
        if (input.title() != null) {
            task.setTitle(input.title());
        }
        if (input.description() != null) {
            task.setDescription(input.description());
        }
        if (input.priority() != null) {
            task.setPriority(input.priority());
        }
        if (input.status() != null) {
            task.setStatus(input.status());
        }
        if (!input.dueAt().isOmitted() || input.dueKind() != null) {
            applyDeadline(task, input.dueAt().value(), input.dueKind());
        }
        if (!input.remindAt().isOmitted()) {
            OffsetDateTime remindAt = input.remindAt().value();
            task.setRemindAt(remindAt == null ? null : remindAt.toInstant());
        }
        if (input.categoryId() != null) {
            task.setCategory(ownedCategory(userId, input.categoryId()));
        }
        if (input.tagIds() != null) {
            task.setTags(ownedTags(userId, input.tagIds()));
        }
        return TaskView.of(task);
    }

    /** "Avant la fin du mois" : la date sert de repère, ou aujourd'hui si elle est absente, et l'échéance va au bout de la période. */
    private void applyDeadline(Task task, OffsetDateTime dueAt, DueKind kind) {
        DueKind effectiveKind = kind == null ? DueKind.EXACT : kind;
        task.setDueKind(effectiveKind);
        if (effectiveKind == DueKind.EXACT) {
            task.setDueAt(dueAt == null ? null : dueAt.toInstant());
            return;
        }
        ZoneId zone = userTime.zone(task.getUserId());
        LocalDate reference = dueAt == null ? userTime.today(task.getUserId()) : dueAt.atZoneSameInstant(zone).toLocalDate();
        LocalDate lastDay = reference.with(effectiveKind == DueKind.END_OF_MONTH
                ? TemporalAdjusters.lastDayOfMonth()
                : TemporalAdjusters.lastDayOfYear());
        task.setDueAt(lastDay.atTime(23, 59, 59).atZone(zone).toInstant());
    }

    @Transactional
    public void archive(Long userId, Long taskId) {
        owned(userId, taskId).setArchivedAt(clock.instant());
    }

    @Transactional
    public SubtaskView addSubtask(Long userId, Long taskId, String title) {
        Task task = owned(userId, taskId);
        int position = (int) subtaskRepository.countByTaskId(taskId);
        return SubtaskView.of(subtaskRepository.save(new Subtask(task, title, position)));
    }

    @Transactional
    public SubtaskView toggleSubtask(Long userId, Long subtaskId) {
        Subtask subtask = subtaskRepository.findOwned(subtaskId, userId).orElseThrow(NotFoundException::new);
        subtask.setDone(!subtask.isDone());
        return SubtaskView.of(subtask);
    }

    // Chargement par lot : les ids viennent de lignes déjà filtrées par utilisateur.

    @Transactional(readOnly = true)
    public Map<Long, List<SubtaskView>> subtasksOf(Collection<Long> taskIds) {
        return subtaskRepository.findByTaskIds(taskIds).stream()
                .map(SubtaskView::of)
                .collect(Collectors.groupingBy(SubtaskView::taskId));
    }

    @Transactional(readOnly = true)
    public Map<Long, List<TagView>> tagsOf(Collection<Long> taskIds) {
        return taskRepository.findTagsByTaskIds(taskIds).stream()
                .collect(Collectors.groupingBy(row -> (Long) row[0],
                        Collectors.mapping(row -> TagView.of((Tag) row[1]), Collectors.toList())));
    }

    @Transactional(readOnly = true)
    public Map<Long, TaskView> tasksByIds(Collection<Long> taskIds) {
        return taskRepository.findAllById(taskIds).stream()
                .map(TaskView::of)
                .collect(Collectors.toMap(TaskView::id, view -> view));
    }

    /** Point de passage unique de l'isolation : absente, archivée ou étrangère, la réponse est la même. */
    private Task owned(Long userId, Long taskId) {
        return taskRepository.findByIdAndUserIdAndArchivedAtIsNull(taskId, userId).orElseThrow(NotFoundException::new);
    }

    private Category ownedCategory(Long userId, String categoryId) {
        return categoryRepository.findByIdAndUserId(GlobalId.decode("Category", categoryId), userId)
                .orElseThrow(NotFoundException::new);
    }

    private Set<Tag> ownedTags(Long userId, List<String> tagIds) {
        Set<Long> ids = tagIds.stream().map(id -> GlobalId.decode("Tag", id)).collect(Collectors.toSet());
        List<Tag> tags = tagRepository.findByUserIdAndIdIn(userId, ids);
        if (tags.size() != ids.size()) {
            throw new NotFoundException();
        }
        return new HashSet<>(tags);
    }
}
