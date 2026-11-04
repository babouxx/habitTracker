package com.baboux.perso.habittracker.common;

/** Ressource absente, archivée ou appartenant à un autre utilisateur : le client ne doit pas pouvoir les distinguer. */
public class NotFoundException extends RuntimeException {

    public NotFoundException() {
        super("Ressource introuvable");
    }
}
