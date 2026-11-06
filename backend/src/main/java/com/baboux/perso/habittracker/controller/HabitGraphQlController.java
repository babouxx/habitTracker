package com.baboux.perso.habittracker.controller;

import com.baboux.perso.habittracker.category.CategoryService;
import com.baboux.perso.habittracker.category.CategoryService.CategoryView;
import com.baboux.perso.habittracker.habit.HabitService;
import com.baboux.perso.habittracker.habit.HabitService.HabitEntryView;
import com.baboux.perso.habittracker.habit.HabitService.HabitView;
import com.baboux.perso.habittracker.habit.HabitService.RecurrenceView;
import com.baboux.perso.habittracker.task.GlobalId;
import com.baboux.perso.habittracker.user.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Controller;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequiredArgsConstructor
class HabitGraphQlController {

    private final HabitService habits;
    private final CategoryService categories;

    @QueryMapping(name = "habits")
    List<HabitView> habitList(@Argument boolean archived, @AuthenticationPrincipal Jwt jwt) {
        return habits.list(CurrentUser.id(jwt), archived);
    }

    @QueryMapping
    HabitView archivedHabitByName(@Argument String name, @AuthenticationPrincipal Jwt jwt) {
        return habits.archivedByName(CurrentUser.id(jwt), name);
    }

    @QueryMapping
    HabitView habit(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        return habits.get(CurrentUser.id(jwt), GlobalId.decode("Habit", id));
    }

    @MutationMapping
    HabitView createHabit(@Argument @Valid HabitService.CreateHabitInput input, @AuthenticationPrincipal Jwt jwt) {
        return habits.create(CurrentUser.id(jwt), input);
    }

    @MutationMapping
    HabitView updateHabit(@Argument String id, @Argument @Valid HabitService.UpdateHabitInput input,
                          @AuthenticationPrincipal Jwt jwt) {
        return habits.update(CurrentUser.id(jwt), GlobalId.decode("Habit", id), input);
    }

    @MutationMapping
    HabitView archiveHabit(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        return habits.archive(CurrentUser.id(jwt), GlobalId.decode("Habit", id));
    }

    @MutationMapping
    HabitView restoreHabit(@Argument String id, @AuthenticationPrincipal Jwt jwt) {
        return habits.restore(CurrentUser.id(jwt), GlobalId.decode("Habit", id));
    }

    @MutationMapping
    HabitEntryView logHabitEntry(@Argument String habitId, @Argument LocalDate date, @Argument Boolean done,
                                 @Argument Double value, @Argument @Size(max = 2000) String note,
                                 @AuthenticationPrincipal Jwt jwt) {
        return habits.log(CurrentUser.id(jwt), GlobalId.decode("Habit", habitId), date, done, value, note);
    }

    @SchemaMapping(typeName = "Habit", field = "id")
    String habitId(HabitView habit) {
        return GlobalId.encode("Habit", habit.id());
    }

    @SchemaMapping(typeName = "HabitEntry", field = "id")
    String entryId(HabitEntryView entry) {
        return GlobalId.encode("HabitEntry", entry.id());
    }

    @SchemaMapping(typeName = "Habit")
    List<HabitEntryView> entries(HabitView habit, @Argument LocalDate from, @Argument LocalDate to) {
        return habits.entries(habit.id(), from, to);
    }

    @SchemaMapping(typeName = "Habit")
    int doneThisWeek(HabitView habit, @AuthenticationPrincipal Jwt jwt) {
        return habits.doneThisWeek(CurrentUser.id(jwt), habit.id());
    }

    @SchemaMapping(typeName = "Habit")
    CategoryView category(HabitView habit) {
        return habit.categoryId() == null ? null : categories.byIds(List.of(habit.categoryId())).get(habit.categoryId());
    }

    @SchemaMapping(typeName = "Habit")
    RecurrenceView recurrence(HabitView habit) {
        return habit.recurrenceRuleId() == null ? null
                : habits.recurrencesByIds(List.of(habit.recurrenceRuleId())).get(habit.recurrenceRuleId());
    }
}
