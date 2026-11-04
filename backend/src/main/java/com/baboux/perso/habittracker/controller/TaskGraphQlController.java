package com.baboux.perso.habittracker.controller;

import com.baboux.perso.habittracker.category.CategoryService;
import com.baboux.perso.habittracker.category.CategoryService.CategoryView;
import com.baboux.perso.habittracker.category.CategoryService.TagView;
import com.baboux.perso.habittracker.task.GlobalId;
import com.baboux.perso.habittracker.task.TaskService;
import com.baboux.perso.habittracker.task.TaskService.SubtaskView;
import com.baboux.perso.habittracker.task.TaskService.TaskConnection;
import com.baboux.perso.habittracker.task.TaskService.TaskView;
import com.baboux.perso.habittracker.user.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Controller
@RequiredArgsConstructor
class TaskGraphQlController {

    private final TaskService tasks;
    private final CategoryService categories;

    @QueryMapping
    TaskView task(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        return tasks.get(CurrentUser.id(jwt), GlobalId.decode("Task", id));
    }

    @QueryMapping(name = "tasks")
    TaskConnection taskList(@Argument @Min(1) @Max(100) Integer first, @Argument String after,
                            @AuthenticationPrincipal Jwt jwt) {
        return tasks.list(CurrentUser.id(jwt), first, after);
    }

    @MutationMapping
    TaskView createTask(@Argument @Valid TaskService.CreateTaskInput input, @AuthenticationPrincipal Jwt jwt) {
        return tasks.create(CurrentUser.id(jwt), input);
    }

    @MutationMapping
    TaskView updateTask(@Argument String id, @Argument @Valid TaskService.UpdateTaskInput input,
                        @AuthenticationPrincipal Jwt jwt) {
        return tasks.update(CurrentUser.id(jwt), GlobalId.decode("Task", id), input);
    }

    @MutationMapping
    boolean deleteTask(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        tasks.archive(CurrentUser.id(jwt), GlobalId.decode("Task", id));
        return true;
    }

    @MutationMapping
    SubtaskView addSubtask(@Argument String taskId, @Argument @NotBlank @Size(max = 500) String title,
                           @AuthenticationPrincipal Jwt jwt) {
        return tasks.addSubtask(CurrentUser.id(jwt), GlobalId.decode("Task", taskId), title);
    }

    @MutationMapping
    SubtaskView toggleSubtask(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        return tasks.toggleSubtask(CurrentUser.id(jwt), GlobalId.decode("Subtask", id));
    }

    @SchemaMapping(typeName = "Task", field = "id")
    String taskId(TaskView task) {
        return GlobalId.encode("Task", task.id());   // l'id exposé n'est jamais la PK brute
    }

    @SchemaMapping(typeName = "Subtask", field = "id")
    String subtaskId(SubtaskView subtask) {
        return GlobalId.encode("Subtask", subtask.id());
    }

    @BatchMapping(typeName = "Task")
    Map<TaskView, List<SubtaskView>> subtasks(List<TaskView> taskViews) {
        return listPerTask(taskViews, tasks.subtasksOf(ids(taskViews)));
    }

    @BatchMapping(typeName = "Task")
    Map<TaskView, List<TagView>> tags(List<TaskView> taskViews) {
        return listPerTask(taskViews, tasks.tagsOf(ids(taskViews)));
    }

    @BatchMapping(typeName = "Task")
    Map<TaskView, CategoryView> category(List<TaskView> taskViews) {
        Map<Long, CategoryView> byId = categories.byIds(
                taskViews.stream().map(TaskView::categoryId).filter(Objects::nonNull).distinct().toList());
        Map<TaskView, CategoryView> result = new HashMap<>();
        taskViews.forEach(task -> result.put(task, byId.get(task.categoryId())));
        return result;
    }

    @BatchMapping(typeName = "Subtask", field = "task")
    Map<SubtaskView, TaskView> taskOfSubtask(List<SubtaskView> subtasks) {
        Map<Long, TaskView> byId = tasks.tasksByIds(subtasks.stream().map(SubtaskView::taskId).distinct().toList());
        Map<SubtaskView, TaskView> result = new HashMap<>();
        subtasks.forEach(subtask -> result.put(subtask, byId.get(subtask.taskId())));
        return result;
    }

    private static List<Long> ids(List<TaskView> taskViews) {
        return taskViews.stream().map(TaskView::id).toList();
    }

    /** Une tâche sans ligne associée doit quand même recevoir une liste vide : ces champs sont non nullables. */
    private static <T> Map<TaskView, List<T>> listPerTask(List<TaskView> taskViews, Map<Long, List<T>> byTask) {
        Map<TaskView, List<T>> result = new HashMap<>();
        taskViews.forEach(task -> result.put(task, byTask.getOrDefault(task.id(), List.of())));
        return result;
    }
}
