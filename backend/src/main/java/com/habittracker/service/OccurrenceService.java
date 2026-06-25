package com.habittracker.service;

import com.habittracker.model.Occurrence;
import com.habittracker.model.Task;
import com.habittracker.repository.OccurrenceRepository;
import com.habittracker.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class OccurrenceService {

    private final TaskRepository taskRepository;
    private final OccurrenceRepository occurrenceRepository;

    public OccurrenceService(TaskRepository taskRepository, OccurrenceRepository occurrenceRepository) {
        this.taskRepository = taskRepository;
        this.occurrenceRepository = occurrenceRepository;
    }

    @Transactional
    public List<Occurrence> findOrCreateOccurrences(LocalDate date) {
        List<Occurrence> occurrences = new ArrayList<>(occurrenceRepository.findByDate(date));
        List<Task> tasks = taskRepository.findAll();

        for (Task task : tasks) {
            if (!task.isRecurring()) {
                continue;
            }
            LocalDate startDate = task.getDateObjectif() != null ? task.getDateObjectif() : task.getDateCreation().toLocalDate();
            if (date.isBefore(startDate)) {
                continue;
            }
            boolean exists = occurrences.stream().anyMatch(o -> o.getTask().getId().equals(task.getId()));
            if (!exists && task.getRecurrence().occursOn(date)) {
                Occurrence occurrence = new Occurrence();
                occurrence.setTask(task);
                occurrence.setDate(date);
                occurrence.setStatut(false);
                occurrence.setSousTachesCompletees(0);
                occurrenceRepository.save(occurrence);
                occurrences.add(occurrence);
            }
        }

        return occurrences;
    }

    @Transactional(readOnly = true)
    public double computeScore(LocalDate date) {
        List<Occurrence> occurrences = occurrenceRepository.findByDate(date);
        if (occurrences.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        int count = 0;
        for (Occurrence occurrence : occurrences) {
            Task task = occurrence.getTask();
            double score;
            if (task.getSubtasks() != null && !task.getSubtasks().isEmpty()) {
                long total = task.getSubtasks().size();
                long done = task.getSubtasks().stream().filter(subtask -> subtask.isStatut()).count();
                score = total == 0 ? (occurrence.isStatut() ? 1.0 : 0.0) : ((double) done / total);
            } else {
                score = occurrence.isStatut() ? 1.0 : 0.0;
            }
            sum += score;
            count++;
        }
        return count == 0 ? 0.0 : sum / count;
    }
}
