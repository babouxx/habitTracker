import { useQuery } from '@apollo/client/react';
import { router, useFocusEffect } from 'expo-router';
import { useCallback } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';

import { Button, Grid, Label, QueryState, Row, Screen } from '@/components/ui';
import { Spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';
import { frequencyLabel, goalLabel, streakBadge } from '@/lib/labels';
import { HABITS } from '@/lib/operations';
import type { Habit } from '@/lib/types';

function HabitRow({ habit }: { habit: Habit }) {
  const theme = useTheme();
  const details = [goalLabel(habit), frequencyLabel(habit), `Record ${habit.bestStreak}`, `${habit.streakFreezeStock} gel(s)`];
  return (
    <Pressable
      accessibilityRole="link"
      onPress={() => router.push(`/habit/${habit.id}`)}
      style={[styles.row, { backgroundColor: theme.backgroundElement }]}>
      <View style={styles.text}>
        <Label secondary={!habit.isActive}>{habit.name}</Label>
        <Label variant="small" secondary>
          {habit.isActive ? details.filter(Boolean).join(' · ') : 'En pause'}
        </Label>
      </View>
      <Label variant="heading" color={theme.flame}>
        {streakBadge(habit)}
      </Label>
    </Pressable>
  );
}

export default function HabitsScreen() {
  const { data, loading, error, refetch } = useQuery<{ habits: Habit[] }>(HABITS, { fetchPolicy: 'cache-and-network' });

  useFocusEffect(
    useCallback(() => {
      refetch();
    }, [refetch]),
  );

  return (
    <Screen>
      <Row>
        <Label variant="title">Habitudes</Label>
        <Button title="Nouvelle habitude" onPress={() => router.push('/habit/new')} />
      </Row>
      <QueryState loading={loading} error={error} hasData={!!data} onRetry={refetch} />
      {data?.habits.length === 0 ? <Label secondary>Aucune habitude pour l’instant.</Label> : null}
      <Grid>{data?.habits.map((habit) => <HabitRow key={habit.id} habit={habit} />)}</Grid>
    </Screen>
  );
}

const styles = StyleSheet.create({
  row: { minHeight: 56, flexDirection: 'row', alignItems: 'center', gap: 12, padding: 12, borderRadius: 12 },
  text: { flex: 1, gap: Spacing.half },
});
