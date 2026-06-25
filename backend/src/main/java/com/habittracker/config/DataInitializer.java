package com.habittracker.config;

import com.habittracker.model.*;
import com.habittracker.repository.*;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
public class DataInitializer {

    private final ListRepository listRepository;
    private final TaskRepository taskRepository;
    private final SubtaskRepository subtaskRepository;
    private final ReminderRepository reminderRepository;
    private final OccurrenceRepository occurrenceRepository;

    public DataInitializer(ListRepository listRepository,
                           TaskRepository taskRepository,
                           SubtaskRepository subtaskRepository,
                           ReminderRepository reminderRepository,
                           OccurrenceRepository occurrenceRepository) {
        this.listRepository = listRepository;
        this.taskRepository = taskRepository;
        this.subtaskRepository = subtaskRepository;
        this.reminderRepository = reminderRepository;
        this.occurrenceRepository = occurrenceRepository;
    }

    @PostConstruct
    public void init() {
        if (!listRepository.findAll().isEmpty()) {
            return;
        }

        ListEntity perso = new ListEntity();
        perso.setNom("Perso");
        perso.setCouleur("#3B82F6");
        listRepository.save(perso);

        ListEntity boulot = new ListEntity();
        boulot.setNom("Boulot");
        boulot.setCouleur("#10B981");
        listRepository.save(boulot);

        ListEntity menage = new ListEntity();
        menage.setNom("Ménage");
        menage.setCouleur("#F59E0B");
        listRepository.save(menage);

        Task sport = new Task();
        sport.setTitre("Faire du sport");
        sport.setDescription("30 minutes de cardio ou musculation.");
        sport.setFavori(true);
        sport.setStatut(false);
        sport.setListe(perso);
        Recurrence sportRecurrence = new Recurrence();
        sportRecurrence.setType(RecurrenceType.WEEKLY);
        sportRecurrence.setDaysOfWeek("MONDAY,WEDNESDAY,FRIDAY");
        sport.setRecurrence(sportRecurrence);
        taskRepository.save(sport);

        Task nettoyage = new Task();
        nettoyage.setTitre("Nettoyer la cuisine");
        nettoyage.setDescription("Balayer, essuyer les surfaces et sortir les poubelles.");
        nettoyage.setFavori(false);
        nettoyage.setStatut(false);
        nettoyage.setListe(menage);
        nettoyage.setDateObjectif(LocalDate.now().plusDays(1));
        taskRepository.save(nettoyage);

        Task blog = new Task();
        blog.setTitre("Écrire un article de blog");
        blog.setDescription("Rédiger la structure et commencer le contenu.");
        blog.setFavori(true);
        blog.setStatut(false);
        blog.setListe(boulot);
        blog.setDateObjectif(LocalDate.now().plusDays(3));
        taskRepository.save(blog);

        Task lecture = new Task();
        lecture.setTitre("Lire 20 pages");
        lecture.setDescription("Lecture personnelle pour rester motivé.");
        lecture.setFavori(false);
        lecture.setStatut(false);
        lecture.setListe(perso);
        Recurrence lectureRecurrence = new Recurrence();
        lectureRecurrence.setType(RecurrenceType.DAILY);
        lecture.setRecurrence(lectureRecurrence);
        taskRepository.save(lecture);

        Subtask course1 = new Subtask();
        course1.setTitre("Acheter du pain");
        course1.setStatut(false);
        course1.setTask(nettoyage);
        subtaskRepository.save(course1);

        Subtask course2 = new Subtask();
        course2.setTitre("Acheter des légumes");
        course2.setStatut(false);
        course2.setTask(nettoyage);
        subtaskRepository.save(course2);

        Reminder rappelBlog = new Reminder();
        rappelBlog.setDateHeure(LocalDateTime.now().plusHours(2));
        rappelBlog.setTask(blog);
        reminderRepository.save(rappelBlog);

        Occurrence occSport = new Occurrence();
        occSport.setTask(sport);
        occSport.setDate(LocalDate.now());
        occSport.setStatut(false);
        occurrenceRepository.save(occSport);

        Occurrence occLecture = new Occurrence();
        occLecture.setTask(lecture);
        occLecture.setDate(LocalDate.now());
        occLecture.setStatut(false);
        occurrenceRepository.save(occLecture);
    }
}