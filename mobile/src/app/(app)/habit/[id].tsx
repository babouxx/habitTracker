import { useMutation, useQuery } from '@apollo/client/react';
import { router, useLocalSearchParams } from 'expo-router';
import { StyleSheet, View } from 'react-native';

import { DetailHeader } from '@/components/detail-header';
import { Button, Label, QueryState, Row, Screen } from '@/components/ui';
import { ValueRow } from '@/components/value-row';
import { YearHeatmap } from '@/components/year-heatmap';
import { Spacing } from '@/constants/theme';
import { useCheckActions } from '@/hooks/use-check-actions';
import { useTheme } from '@/hooks/use-theme';
import { todayIso } from '@/lib/dates';
import { frequencyLabel, goalLabel } from '@/lib/labels';
import { HABIT, UPDATE_HABIT } from '@/lib/operations';
import type { Habit } from '@/lib/types';

const HEAT_BY_STATUS: Record<string, number> = { DONE: 100, FROZEN: 40, SKIPPED: 40, MISSED: 10 };

function Stat({ value, label }: { value: number; label: string }) {
  const theme = useTheme();
  return (
    <View style={[styles.stat, { backgroundColor: theme.backgroundElement }]}>
      <Label variant="title">{value}</Label>
      <Label variant="small" secondary>
        {label}
      </Label>
    </View>
  );
}

export default function HabitDetailScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const today = todayIso();
  const year = new Date().getFullYear();
  const { data, loading, error, refetch } = useQuery<{ habit: Habit }>(HABIT, {
    variables: { id, from: `${year}-01-01`, to: `${year}-12-31` },
    fetchPolicy: 'cache-and-network',
  });
  const { toggleHabit, logValue } = useCheckActions(today);
  const [updateHabit] = useMutation(UPDATE_HABIT, { refetchQueries: ['Today', 'Habits'] });

  const habit = data?.habit;
  const entryToday = habit?.entries.find((entry) => entry.date === today);
  const unit = habit?.timesPerWeek ? 'semaine(s)' : 'jour(s)';

  return (
    <Screen>
      <DetailHeader title="Habitude" />
      <QueryState loading={loading} error={error} hasData={!!habit} onRetry={refetch} />
      {habit ? (
        <>
          <Row>
            <Label variant="title">{habit.name}</Label>
            <Button title="Modifier" kind="secondary" onPress={() => router.push(`/habit/edit/${habit.id}`)} />
          </Row>
          <Label secondary>{[goalLabel(habit), frequencyLabel(habit)].filter(Boolean).join(' · ') || 'Fait ou pas fait, chaque jour prévu'}</Label>
          <Row>
            <Stat value={habit.currentStreak} label={`Série en cours, en ${unit}`} />
            <Stat value={habit.bestStreak} label="Record" />
            <Stat value={habit.streakFreezeStock} label="Gels" />
          </Row>
          {habit.goalType === 'BINARY' ? (
            <Button
              title={entryToday?.status === 'DONE' ? 'Retirer la coche du jour' : 'Fait aujourd’hui'}
              kind={entryToday?.status === 'DONE' ? 'secondary' : 'primary'}
              onPress={() => toggleHabit(habit)}
            />
          ) : (
            <ValueRow
              title="Aujourd’hui"
              subtitle={goalLabel(habit)}
              value={entryToday?.value}
              unit={habit.unit}
              reached={entryToday ? entryToday.status === 'DONE' : habit.goalType === 'AT_MOST'}
              onSubmit={(value) => logValue(habit, value)}
            />
          )}
          <Label variant="heading">{year}</Label>
          <YearHeatmap
            year={year}
            values={habit.entries.map((entry) => ({ date: entry.date, value: HEAT_BY_STATUS[entry.status] ?? null }))}
          />
          <Button
            title={habit.isActive ? 'Mettre en pause' : 'Réactiver'}
            kind="secondary"
            onPress={() => updateHabit({ variables: { id, input: { isActive: !habit.isActive } } })}
          />
        </>
      ) : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  stat: { flexGrow: 1, flexBasis: 140, padding: 12, borderRadius: 12, gap: Spacing.half },
});
