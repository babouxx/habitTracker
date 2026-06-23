package com.habittracker.model;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
public class Subtask {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne
    private Task task;

    private String titre;
    private boolean statut;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Task getTask() { return task; }
    public void setTask(Task task) { this.task = task; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public boolean isStatut() { return statut; }
    public void setStatut(boolean statut) { this.statut = statut; }
}
