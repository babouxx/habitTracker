package com.habittracker.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@JsonIgnoreProperties("task")
public class Occurrence {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    private Task task;

    private LocalDate date;
    private boolean statut;
    private Integer sousTachesCompletees;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Task getTask() { return task; }
    public void setTask(Task task) { this.task = task; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public boolean isStatut() { return statut; }
    public void setStatut(boolean statut) { this.statut = statut; }
    public Integer getSousTachesCompletees() { return sousTachesCompletees; }
    public void setSousTachesCompletees(Integer v) { this.sousTachesCompletees = v; }
}
