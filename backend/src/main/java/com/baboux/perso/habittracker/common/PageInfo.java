package com.baboux.perso.habittracker.common;

/** Pagination Relay (type {@code PageInfo} du schéma). */
public record PageInfo(boolean hasNextPage, boolean hasPreviousPage, String startCursor, String endCursor) {
}
