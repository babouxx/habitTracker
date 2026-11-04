package com.baboux.perso.habittracker.controller;

import com.baboux.perso.habittracker.scoring.ScoringService;
import com.baboux.perso.habittracker.scoring.ScoringService.DailyScore;
import com.baboux.perso.habittracker.user.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequiredArgsConstructor
class ScoringGraphQlController {

    private final ScoringService scoring;

    @QueryMapping
    DailyScore dailyScore(@Argument LocalDate date, @AuthenticationPrincipal Jwt jwt) {
        return scoring.dailyScore(CurrentUser.id(jwt), date);
    }

    @QueryMapping
    List<DailyScore> heatmap(@Argument int year, @AuthenticationPrincipal Jwt jwt) {
        return scoring.heatmap(CurrentUser.id(jwt), year);
    }
}
