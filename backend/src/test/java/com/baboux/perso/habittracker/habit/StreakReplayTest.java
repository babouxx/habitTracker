package com.baboux.perso.habittracker.habit;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

import static com.baboux.perso.habittracker.habit.DayOutcome.DONE;
import static com.baboux.perso.habittracker.habit.DayOutcome.MISSED;
import static com.baboux.perso.habittracker.habit.HabitEntryStatus.SKIPPED;
import static org.assertj.core.api.Assertions.assertThat;

class StreakReplayTest {

    // Mercredi ; le lundi de cette semaine est le 16
    private static final LocalDate TODAY = LocalDate.of(2026, 3, 18);

    private static LocalDate mar(int day) {
        return LocalDate.of(2026, 3, day);
    }

    private static Predicate<LocalDate> lunMerVen() {
        return d -> switch (d.getDayOfWeek()) {
            case MONDAY, WEDNESDAY, FRIDAY -> true;
            default -> false;
        };
    }

    private static Predicate<LocalDate> tousLesJours() {
        return d -> true;
    }

    private static Predicate<LocalDate> aucun() {
        return d -> false;
    }

    private static Map<LocalDate, HabitEntryStatus> saisies(Object... paires) {
        Map<LocalDate, HabitEntryStatus> map = new TreeMap<>();
        for (int i = 0; i < paires.length; i += 2) {
            map.put((LocalDate) paires[i], (HabitEntryStatus) paires[i + 1]);
        }
        return map;
    }

    private static StreakReplay.Input jours(Map<LocalDate, HabitEntryStatus> statuses, Predicate<LocalDate> due) {
        return new StreakReplay.Input(TODAY, statuses, due, aucun(), false, null);
    }

    private static StreakReplay.Input parSemaine(Map<LocalDate, HabitEntryStatus> statuses, int n) {
        return new StreakReplay.Input(TODAY, statuses, tousLesJours(), aucun(), false, n);
    }

    @Test
    void sansSaisieRienARejouer() {
        assertThat(StreakReplay.outcomes(jours(saisies(), tousLesJours()))).isEmpty();
    }

    @Test
    void lesJoursNonPrevusSontNeutres() {
        var statuses = saisies(mar(9), HabitEntryStatus.DONE, mar(11), HabitEntryStatus.DONE);
        // mar 10, jeu 12, sam 14 non prévus ; ven 13 et lun 16 manqués
        assertThat(StreakReplay.outcomes(jours(statuses, lunMerVen())))
                .containsExactly(DONE, DONE, MISSED, MISSED);
    }

    @Test
    void unJourPrevuManqueCompte() {
        var statuses = saisies(mar(9), HabitEntryStatus.DONE);
        // mer 11, ven 13 et lun 16 manqués
        assertThat(StreakReplay.outcomes(jours(statuses, lunMerVen())))
                .containsExactly(DONE, MISSED, MISSED, MISSED);
    }

    @Test
    void unJourFaitHorsPrevuAjouteUn() {
        var statuses = saisies(mar(10), HabitEntryStatus.DONE);
        // mar 10 hors prévu mais fait ; mer 11, ven 13 et lun 16 manqués
        assertThat(StreakReplay.outcomes(jours(statuses, lunMerVen())))
                .containsExactly(DONE, MISSED, MISSED, MISSED);
    }

    @Test
    void aujourdhuiSansSaisieNePenalisePas() {
        var statuses = saisies(mar(17), HabitEntryStatus.DONE);
        assertThat(StreakReplay.outcomes(jours(statuses, tousLesJours()))).containsExactly(DONE);
    }

    @Test
    void aujourdhuiFaitCompte() {
        var statuses = saisies(mar(17), HabitEntryStatus.DONE, mar(18), HabitEntryStatus.DONE);
        assertThat(StreakReplay.outcomes(jours(statuses, tousLesJours()))).containsExactly(DONE, DONE);
    }

    @Test
    void unJourSauteEstNeutre() {
        var statuses = saisies(mar(16), HabitEntryStatus.DONE, mar(17), SKIPPED);
        assertThat(StreakReplay.outcomes(jours(statuses, tousLesJours()))).containsExactly(DONE);
    }

    @Test
    void auPlusSansSaisieEstReussi() {
        var statuses = saisies(mar(15), HabitEntryStatus.DONE);
        var input = new StreakReplay.Input(TODAY, statuses, tousLesJours(), aucun(), true, null);
        // 15 fait, 16 et 17 sans saisie donc réussis, aujourd'hui absent
        assertThat(StreakReplay.outcomes(input)).containsExactly(DONE, DONE, DONE);
    }

    @Test
    void unJourArchiveSansSaisieEstNeutre() {
        var statuses = saisies(mar(15), HabitEntryStatus.DONE);
        Predicate<LocalDate> archive = d -> d.equals(mar(16));
        var input = new StreakReplay.Input(TODAY, statuses, tousLesJours(), archive, false, null);
        // 16 archivé neutre, 17 manqué
        assertThat(StreakReplay.outcomes(input)).containsExactly(DONE, MISSED);
    }

    @Test
    void unJourReussiPuisArchiveGardeSonPlusUn() {
        var statuses = saisies(mar(16), HabitEntryStatus.DONE, mar(17), HabitEntryStatus.DONE);
        Predicate<LocalDate> archive = d -> !d.isBefore(mar(17));
        var input = new StreakReplay.Input(TODAY, statuses, tousLesJours(), archive, false, null);
        assertThat(StreakReplay.outcomes(input)).containsExactly(DONE, DONE);
    }

    @Test
    void semaineSousNDonneUnSeulManque() {
        // semaine du 2 mars pleine (3 réussites), semaine du 9 : 2 réussites
        var statuses = saisies(
                mar(2), HabitEntryStatus.DONE, mar(3), HabitEntryStatus.DONE, mar(4), HabitEntryStatus.DONE,
                mar(9), HabitEntryStatus.DONE, mar(10), HabitEntryStatus.DONE);
        assertThat(StreakReplay.outcomes(parSemaine(statuses, 3)))
                .containsExactly(DONE, DONE, DONE, DONE, DONE, MISSED);
    }

    @Test
    void semaineAtteinteNeDonneAucunManque() {
        var statuses = saisies(
                mar(2), HabitEntryStatus.DONE, mar(4), HabitEntryStatus.DONE, mar(6), HabitEntryStatus.DONE,
                mar(9), HabitEntryStatus.DONE, mar(10), HabitEntryStatus.DONE, mar(12), HabitEntryStatus.DONE);
        assertThat(StreakReplay.outcomes(parSemaine(statuses, 3)))
                .containsExactly(DONE, DONE, DONE, DONE, DONE, DONE);
    }

    @Test
    void chaqueJourReussiEnPlusDeNCompte() {
        var statuses = saisies(mar(9), HabitEntryStatus.DONE, mar(10), HabitEntryStatus.DONE, mar(11), HabitEntryStatus.DONE);
        assertThat(StreakReplay.outcomes(parSemaine(statuses, 2))).containsExactly(DONE, DONE, DONE);
    }

    @Test
    void semaineEnCoursNePenalisePas() {
        var statuses = saisies(mar(16), HabitEntryStatus.DONE);
        assertThat(StreakReplay.outcomes(parSemaine(statuses, 3))).containsExactly(DONE);
    }

    @Test
    void semaineAvecJourArchiveNePenalisePas() {
        var statuses = saisies(mar(9), HabitEntryStatus.DONE);
        Predicate<LocalDate> archive = d -> d.equals(mar(12));
        var input = new StreakReplay.Input(TODAY, statuses, tousLesJours(), archive, false, 3);
        assertThat(StreakReplay.outcomes(input)).containsExactly(DONE);
    }

    @Test
    void premiereSemainePartielleNePenalisePas() {
        var statuses = saisies(mar(7), HabitEntryStatus.DONE);
        // today = lundi 9 : la semaine du 2 est terminée mais partielle
        var input = new StreakReplay.Input(mar(9), statuses, tousLesJours(), aucun(), false, 3);
        assertThat(StreakReplay.outcomes(input)).containsExactly(DONE);
    }

    @Test
    void premiereSemaineCommenceeUnLundiPenalise() {
        var statuses = saisies(mar(2), HabitEntryStatus.DONE);
        var input = new StreakReplay.Input(mar(9), statuses, tousLesJours(), aucun(), false, 3);
        assertThat(StreakReplay.outcomes(input)).containsExactly(DONE, MISSED);
    }
}
