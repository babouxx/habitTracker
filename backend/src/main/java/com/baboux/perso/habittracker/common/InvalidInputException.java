package com.baboux.perso.habittracker.common;

/** Entrée refusée par une règle métier (exposée en {@code extensions.code = VALIDATION}). */
public class InvalidInputException extends RuntimeException {

    public InvalidInputException(String message) {
        super(message);
    }
}
