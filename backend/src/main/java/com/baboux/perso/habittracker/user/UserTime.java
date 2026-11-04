package com.baboux.perso.habittracker.user;

import com.baboux.perso.habittracker.common.NotFoundException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Le "jour" dépend du fuseau de l'utilisateur, jamais de celui du serveur (plan §6). */
@Component
public class UserTime {

    private final AppUserRepository users;
    private final Clock clock;

    public UserTime(AppUserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    public ZoneId zone(Long userId) {
        return ZoneId.of(users.findById(userId).orElseThrow(NotFoundException::new).getTimezone());
    }

    public LocalDate today(Long userId) {
        return clock.instant().atZone(zone(userId)).toLocalDate();
    }
}
