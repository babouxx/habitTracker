package com.baboux.perso.habittracker.task;

import com.baboux.perso.habittracker.task.TaskTitleParser.ParsedTitle;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.baboux.perso.habittracker.task.TaskTitleParser.parse;
import static org.assertj.core.api.Assertions.assertThat;

class TaskTitleParserTest {

    @Test
    void readsTrailingTags() {
        assertThat(parse("Courir #sport #santé")).isEqualTo(new ParsedTitle("Courir", List.of("sport", "santé")));
    }

    @Test
    void aHashInsideAWordIsNotATag() {
        assertThat(parse("Réviser le C#")).isEqualTo(new ParsedTitle("Réviser le C#", List.of()));
    }

    @Test
    void readsLeadingTags() {
        assertThat(parse("#urgent Payer le loyer")).isEqualTo(new ParsedTitle("Payer le loyer", List.of("urgent")));
    }

    @Test
    void duplicatesIgnoringCaseKeepTheFirstSpelling() {
        assertThat(parse("#sport #Sport Courir")).isEqualTo(new ParsedTitle("Courir", List.of("sport")));
    }

    @Test
    void aTitleMadeOfTagsLeavesAnEmptyTitle() {
        assertThat(parse("#sport")).isEqualTo(new ParsedTitle("", List.of("sport")));
    }

    @Test
    void tagsMayContainDashAndUnderscore() {
        assertThat(parse("Voir #a-b_1 ok")).isEqualTo(new ParsedTitle("Voir ok", List.of("a-b_1")));
    }

    @Test
    void aTagFollowedByPunctuationIsNotATag() {
        assertThat(parse("Prix #1!").tags()).isEmpty();
    }

    @Test
    void aTooLongTagIsNotATag() {
        assertThat(parse("Long #" + "a".repeat(101)).tags()).isEmpty();
    }

    @Test
    void withoutTagsTheTitleIsOnlyTrimmed() {
        assertThat(parse("  sans   tag ").title()).isEqualTo("sans   tag");
    }
}
