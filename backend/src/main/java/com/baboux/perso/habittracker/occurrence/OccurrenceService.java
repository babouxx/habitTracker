package com.baboux.perso.habittracker.occurrence;

import com.baboux.perso.habittracker.recurrence.RecurrenceEngine;
import com.baboux.perso.habittracker.task.Task;
import com.baboux.perso.habittracker.task.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lecture hybride (plan §6) : les lignes matérialisées par le batch font foi ; pour les dates sans ligne,
 * l'occurrence est calculée à la volée à partir de la règle. Aucune écriture en base ici.
 */
@Service
public class OccurrenceService {

    private final TaskRepository taskRepository;
    private final TaskOccurrenceRepository occurrenceRepository;
    private final RecurrenceEngine recurrenceEngine;

    public OccurrenceService(TaskRepository taskRepository, TaskOccurrenceRepository occurrenceRepository,
                             RecurrenceEngine recurrenceEngine) {
        this.taskRepository = taskRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.recurrenceEngine = recurrenceEngine;
    }

    /** Occurrences de l'utilisateur sur [from, to], bornes incluses, triées par date puis par tâche. */
    @Transactional(readOnly = true)
    public List<OccurrenceView> findOccurrences(long userId, LocalDate from, LocalDate to) {
        // L'historique matérialisé est gardé tel quel, même si la règle actuelle ne tombe plus ce jour-là.
        List<OccurrenceView> result = occurrenceRepository.findByUserIdAndOccurrenceDateBetween(userId, from, to)
                .stream()
                .map(OccurrenceView::of)
                .collect(Collectors.toCollection(ArrayList::new));
        Set<TaskDate> alreadyMaterialized = result.stream()
                .map(view -> new TaskDate(view.taskId(), view.date()))
                .collect(Collectors.toSet());

        for (Task task : taskRepository.findActiveRecurringByUserId(userId)) {
            for (LocalDate date : recurrenceEngine.occurrencesBetween(task.getRecurrenceRule().toDomain(), from, to)) {
                if (!alreadyMaterialized.contains(new TaskDate(task.getId(), date))) {
                    result.add(OccurrenceView.virtual(task.getId(), date));
                }
            }
        }

        result.sort(Comparator.comparing(OccurrenceView::date).thenComparing(OccurrenceView::taskId));
        return result;
    }

    private record TaskDate(Long taskId, LocalDate date) {
    }
}
