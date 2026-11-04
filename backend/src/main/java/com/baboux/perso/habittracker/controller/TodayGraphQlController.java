package com.baboux.perso.habittracker.controller;

import com.baboux.perso.habittracker.common.NotFoundException;
import com.baboux.perso.habittracker.today.TodayService;
import com.baboux.perso.habittracker.today.TodayService.TodayView;
import com.baboux.perso.habittracker.user.AppUser;
import com.baboux.perso.habittracker.user.AppUserRepository;
import com.baboux.perso.habittracker.user.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

import java.time.LocalDate;

@Controller
@RequiredArgsConstructor
class TodayGraphQlController {

    record Me(String email, String timezone) {
    }

    private final TodayService todayService;
    private final AppUserRepository users;

    @QueryMapping
    TodayView today(@Argument LocalDate date, @AuthenticationPrincipal Jwt jwt) {
        return todayService.forDate(CurrentUser.id(jwt), date);
    }

    @QueryMapping
    Me me(@AuthenticationPrincipal Jwt jwt) {
        AppUser user = users.findById(CurrentUser.id(jwt)).orElseThrow(NotFoundException::new);
        return new Me(user.getEmail(), user.getTimezone());
    }
}
