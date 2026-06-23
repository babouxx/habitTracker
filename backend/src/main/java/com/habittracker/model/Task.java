package com.habittracker.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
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

    private boolean statut; // false = à faire, true = faite

    private LocalDate dateObjectif;

    private LocalDateTime dateCreation = LocalDateTime.now();
    private LocalDateTime dateCompletion;

    // getters & setters (omitted for brevity in this scaffold)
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
    public void setStatut(boolean statut) { this.statut = statut; }
    public LocalDate getDateObjectif() { return dateObjectif; }
    public void setDateObjectif(LocalDate dateObjectif) { this.dateObjectif = dateObjectif; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
    public LocalDateTime getDateCompletion() { return dateCompletion; }
    public void setDateCompletion(LocalDateTime dateCompletion) { this.dateCompletion = dateCompletion; }
}
