package com.habittracker.controller;

import com.habittracker.model.*;
import com.habittracker.repository.*;
import com.habittracker.service.OccurrenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@CrossOrigin(origins = "*")
@RequestMapping("/api")
public class TaskController {

    private final ListRepository listRepo;
    private final TaskRepository taskRepo;
    private final OccurrenceRepository occurrenceRepo;
    private final SubtaskRepository subtaskRepo;
    private final ReminderRepository reminderRepo;
    private final OccurrenceService occurrenceService;

    public TaskController(ListRepository listRepo,
                          TaskRepository taskRepo,
                          OccurrenceRepository occurrenceRepo,
                          SubtaskRepository subtaskRepo,
                          ReminderRepository reminderRepo,
                          OccurrenceService occurrenceService) {
        this.listRepo = listRepo;
        this.taskRepo = taskRepo;
        this.occurrenceRepo = occurrenceRepo;
        this.subtaskRepo = subtaskRepo;
        this.reminderRepo = reminderRepo;
        this.occurrenceService = occurrenceService;
    }

    @GetMapping("/lists")
    public List<ListEntity> getLists() {
        return listRepo.findAll();
    }

    @GetMapping("/lists/{id}")
    public ResponseEntity<ListEntity> getList(@PathVariable UUID id) {
        return listRepo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/lists")
    public ListEntity createList(@RequestBody ListEntity l) {
        return listRepo.save(l);
    }

    @PutMapping("/lists/{id}")
    public ResponseEntity<ListEntity> updateList(@PathVariable UUID id, @RequestBody ListEntity updated) {
        return listRepo.findById(id).map(existing -> {
            existing.setNom(updated.getNom());
            existing.setCouleur(updated.getCouleur());
            return ResponseEntity.ok(listRepo.save(existing));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/lists/{id}")
    public ResponseEntity<?> deleteList(@PathVariable UUID id) {
        return listRepo.findById(id).map(list -> {
            listRepo.delete(list);
            return ResponseEntity.noContent().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/tasks")
    public List<Task> getTasks() {
        return taskRepo.findAll();
    }

    @GetMapping("/tasks/{id}")
    public ResponseEntity<Task> getTask(@PathVariable UUID id) {
        return taskRepo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/tasks")
    public Task createTask(@RequestBody Task t) {
        resolveTaskList(t);
        attachChildren(t);
        if (t.getDateCreation() == null) {
            t.setDateCreation(LocalDateTime.now());
        }
        return taskRepo.save(t);
    }

    @PutMapping("/tasks/{id}")
    public ResponseEntity<Task> updateTask(@PathVariable UUID id, @RequestBody Task updated) {
        return taskRepo.findById(id).map(task -> {
            task.setTitre(updated.getTitre());
            task.setDescription(updated.getDescription());
            task.setFavori(updated.isFavori());
            task.setStatut(updated.isStatut());
            task.setDateObjectif(updated.getDateObjectif());
            if (updated.getRecurrence() != null) {
                task.setRecurrence(updated.getRecurrence());
            }
            resolveTaskList(updated);
            if (updated.getListe() != null) {
                task.setListe(updated.getListe());
            }
            task.setSubtasks(updated.getSubtasks());
            task.setReminders(updated.getReminders());
            attachChildren(task);
            return ResponseEntity.ok(taskRepo.save(task));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/tasks/{id}")
    public ResponseEntity<?> deleteTask(@PathVariable UUID id) {
        return taskRepo.findById(id).map(task -> {
            taskRepo.delete(task);
            return ResponseEntity.noContent().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/tasks/important")
    public List<Task> getImportantTasks() {
        return taskRepo.findByFavoriTrue();
    }

    @GetMapping("/tasks/planned")
    public List<Task> getPlannedTasks() {
        return taskRepo.findAll().stream()
                .filter(task -> !task.isRecurring() && task.getDateObjectif() != null)
                .sorted(Comparator.comparing(Task::getDateObjectif, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList());
    }

    @GetMapping("/tasks/{taskId}/subtasks")
    public List<Subtask> getTaskSubtasks(@PathVariable UUID taskId) {
        return subtaskRepo.findByTaskId(taskId);
    }

    @PostMapping("/tasks/{taskId}/subtasks")
    public ResponseEntity<Subtask> addSubtask(@PathVariable UUID taskId, @RequestBody Subtask subtask) {
        return taskRepo.findById(taskId).map(task -> {
            subtask.setTask(task);
            return ResponseEntity.ok(subtaskRepo.save(subtask));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/subtasks/{id}")
    public ResponseEntity<Subtask> updateSubtask(@PathVariable UUID id, @RequestBody Subtask updated) {
        return subtaskRepo.findById(id).map(subtask -> {
            subtask.setTitre(updated.getTitre());
            subtask.setStatut(updated.isStatut());
            return ResponseEntity.ok(subtaskRepo.save(subtask));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/subtasks/{id}")
    public ResponseEntity<?> deleteSubtask(@PathVariable UUID id) {
        return subtaskRepo.findById(id).map(subtask -> {
            subtaskRepo.delete(subtask);
            return ResponseEntity.noContent().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/tasks/{taskId}/reminders")
    public List<Reminder> getTaskReminders(@PathVariable UUID taskId) {
        return reminderRepo.findByTaskId(taskId);
    }

    @PostMapping("/tasks/{taskId}/reminders")
    public ResponseEntity<Reminder> addReminder(@PathVariable UUID taskId, @RequestBody Reminder reminder) {
        return taskRepo.findById(taskId).map(task -> {
            reminder.setTask(task);
            return ResponseEntity.ok(reminderRepo.save(reminder));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/reminders/{id}")
    public ResponseEntity<?> deleteReminder(@PathVariable UUID id) {
        return reminderRepo.findById(id).map(reminder -> {
            reminderRepo.delete(reminder);
            return ResponseEntity.noContent().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/occurrences/{date}")
    public List<Occurrence> getOccurrences(@PathVariable String date) {
        LocalDate d = LocalDate.parse(date);
        return occurrenceService.findOrCreateOccurrences(d);
    }

    @PutMapping("/occurrences/{id}")
    public ResponseEntity<Occurrence> updateOccurrence(@PathVariable UUID id, @RequestBody Occurrence updated) {
        return occurrenceRepo.findById(id).map(occurrence -> {
            occurrence.setStatut(updated.isStatut());
            occurrence.setSousTachesCompletees(updated.getSousTachesCompletees());
            return ResponseEntity.ok(occurrenceRepo.save(occurrence));
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/score/{date}")
    public Map<String, Object> scoreForDate(@PathVariable String date) {
        LocalDate d = LocalDate.parse(date);
        List<Occurrence> occs = occurrenceRepo.findByDate(d);
        Map<String, Object> res = new HashMap<>();
        if (occs.isEmpty()) {
            res.put("count", 0);
            res.put("score_obj", null);
            return res;
        }
        double sum = 0;
        for (Occurrence o : occs) {
            double s;
            Task task = o.getTask();
            if (task != null && task.getSubtasks() != null && !task.getSubtasks().isEmpty()) {
                long total = task.getSubtasks().size();
                long done = task.getSubtasks().stream().filter(Subtask::isStatut).count();
                s = total == 0 ? (o.isStatut() ? 1.0 : 0.0) : ((double) done / total);
            } else {
                s = o.isStatut() ? 1.0 : 0.0;
            }
            sum += s;
        }
        res.put("count", occs.size());
        res.put("score_obj", sum / occs.size());
        return res;
    }

    private void resolveTaskList(Task task) {
        if (task == null || task.getListe() == null || task.getListe().getId() == null) {
            return;
        }
        listRepo.findById(task.getListe().getId()).ifPresent(task::setListe);
    }

    private void attachChildren(Task task) {
        if (task.getSubtasks() != null) {
            task.getSubtasks().forEach(subtask -> subtask.setTask(task));
        }
        if (task.getReminders() != null) {
            task.getReminders().forEach(reminder -> reminder.setTask(task));
        }
    }
}
