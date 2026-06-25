package com.habittracker.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    private ListEntity liste;

    @Column(nullable = false)
    private String titre;

    @Column(columnDefinition = "TEXT")
    private String description;

    private boolean favori;

    private boolean statut;

    private LocalDate dateObjectif;

    @Embedded
    private Recurrence recurrence = new Recurrence();

    private LocalDateTime dateCreation = LocalDateTime.now();
    private LocalDateTime dateCompletion;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnoreProperties("task")
    private List<Subtask> subtasks = new ArrayList<>();

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnoreProperties("task")
    private List<Reminder> reminders = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public ListEntity getListe() { return liste; }
    public void setListe(ListEntity liste) { this.liste = liste; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isFavori() { return favori; }
    public void setFavori(boolean favori) { this.favori = favori; }
    public boolean isStatut() { return statut; }
    public void setStatut(boolean statut) {
        this.statut = statut;
        if (statut && dateCompletion == null) {
            this.dateCompletion = LocalDateTime.now();
        }
        if (!statut) {
            this.dateCompletion = null;
        }
    }
    public LocalDate getDateObjectif() { return dateObjectif; }
    public void setDateObjectif(LocalDate dateObjectif) { this.dateObjectif = dateObjectif; }
    public Recurrence getRecurrence() { return recurrence; }
    public void setRecurrence(Recurrence recurrence) {
        if (recurrence == null) {
            this.recurrence = new Recurrence();
        } else {
            this.recurrence = recurrence;
        }
    }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
    public LocalDateTime getDateCompletion() { return dateCompletion; }
    public void setDateCompletion(LocalDateTime dateCompletion) { this.dateCompletion = dateCompletion; }
    public List<Subtask> getSubtasks() { return subtasks; }
    public void setSubtasks(List<Subtask> subtasks) {
        this.subtasks.clear();
        if (subtasks != null) {
            subtasks.forEach(this::addSubtask);
        }
    }
    public List<Reminder> getReminders() { return reminders; }
    public void setReminders(List<Reminder> reminders) {
        this.reminders.clear();
        if (reminders != null) {
            reminders.forEach(this::addReminder);
        }
    }
    public void addSubtask(Subtask subtask) {
        if (subtask != null) {
            subtask.setTask(this);
            this.subtasks.add(subtask);
        }
    }
    public void addReminder(Reminder reminder) {
        if (reminder != null) {
            reminder.setTask(this);
            this.reminders.add(reminder);
        }
    }
    public boolean isRecurring() {
        return recurrence != null && recurrence.getType() != null && recurrence.getType() != RecurrenceType.NONE;
    }
}
