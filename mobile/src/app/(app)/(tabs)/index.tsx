import { useMutation, useQuery } from '@apollo/client/react';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { CheckableRow } from '@/components/checkable-row';
import { Columns, Input, Label, QueryState, Row, Screen, Section } from '@/components/ui';
import { ValueRow } from '@/components/value-row';
import { Spacing } from '@/constants/theme';
import { useCheckActions } from '@/hooks/use-check-actions';
import { useReminderSync } from '@/hooks/use-reminder-sync';
import { useTheme } from '@/hooks/use-theme';
import { dueAtFromIsoDate, formatDateTime, formatLongDate, formatShortDate, isoDateFromDueAt, todayIso } from '@/lib/dates';
import { dueLabel, frequencyLabel, goalLabel, streakBadge } from '@/lib/labels';
import { CREATE_TASK, TODAY } from '@/lib/operations';
import type { Today } from '@/lib/types';

const REFRESH_MS = 60_000;

function ScoreBadge({ score }: { score: number | null }) {
  const theme = useTheme();
  return (
    <View style={[styles.score, { backgroundColor: theme.backgroundSelected }]}>
      <Label variant="heading" color={theme.accent}>
        {score == null ? '–' : `${Math.round(score)} %`}
      </Label>
    </View>
  );
}

function joined(...parts: (string | undefined | null)[]) {
  return parts.filter(Boolean).join(' · ') || undefined;
}

export default function TodayScreen() {
  const date = todayIso();
  const { data, loading, error, refetch } = useQuery<{ today: Today }>(TODAY, {
    variables: { date },
    fetchPolicy: 'cache-and-network',
    pollInterval: REFRESH_MS,   // un rappel doit apparaître à son heure même si l'écran reste ouvert
  });
  const { toggleTask, toggleHabit, logValue } = useCheckActions(date);
  const [createTask] = useMutation(CREATE_TASK, { refetchQueries: ['Today', 'Tasks'] });
  const [quickTitle, setQuickTitle] = useState('');
  const today = data?.today;
  useReminderSync(today?.upcomingReminders);

  useFocusEffect(
    useCallback(() => {
      refetch();
    }, [refetch]),
  );

  function quickAdd() {
    const title = quickTitle.trim();
    if (title) {
      setQuickTitle('');
      createTask({ variables: { input: { title, dueAt: dueAtFromIsoDate(date) } } });
    }
  }

  const hasTasks = today && today.tasks.length + today.reminders.length > 0;

  return (
    <Screen>
      <Row style={styles.header}>
        <View style={styles.headerText}>
          <Label variant="title">Ma journée</Label>
          <Label secondary>{formatLongDate(date)}</Label>
        </View>
        {today ? <ScoreBadge score={today.score} /> : null}
      </Row>

      <Input
        placeholder="Ajouter une tâche pour aujourd'hui"
        value={quickTitle}
        onChangeText={setQuickTitle}
        onSubmitEditing={quickAdd}
        returnKeyType="done"
      />

      <QueryState loading={loading} error={error} hasData={!!today} onRetry={refetch} />

      {today ? (
        <Columns>
          <Section title="Habitudes">
            {today.habits.length === 0 ? <Label secondary>Aucune habitude prévue.</Label> : null}
            {today.habits.map((habit) => {
              const open = () => router.push(`/habit/${habit.id}`);
              const entry = habit.entries.find((candidate) => candidate.date === date);
              if (habit.goalType === 'BINARY') {
                return (
                  <CheckableRow
                    key={habit.id}
                    title={habit.name}
                    subtitle={frequencyLabel(habit)}
                    checked={entry?.status === 'DONE'}
                    badge={streakBadge(habit)}
                    onToggle={() => toggleHabit(habit)}
                    onOpen={open}
                  />
                );
              }
              return (
                <ValueRow
                  key={habit.id}
                  title={habit.name}
                  subtitle={joined(goalLabel(habit), frequencyLabel(habit))}
                  value={entry?.value}
                  unit={habit.unit}
                  reached={entry ? entry.status === 'DONE' : habit.goalType === 'AT_MOST'}
                  badge={streakBadge(habit)}
                  onSubmit={(value) => logValue(habit, value)}
                  onOpen={open}
                />
              );
            })}
          </Section>

          <Section title="Tâches">
            {hasTasks ? null : <Label secondary>Rien à faire aujourd’hui.</Label>}
            {today.reminders.map((task) => (
              <CheckableRow
                key={task.id}
                title={task.title}
                subtitle={`🔔 Rappel · ${task.remindAt ? formatDateTime(task.remindAt) : ''}`}
                checked={false}
                onToggle={() => toggleTask(task)}
                onOpen={() => router.push(`/task/${task.id}`)}
              />
            ))}
            {today.tasks.map((task) => {
              const dueDate = task.dueAt ? isoDateFromDueAt(task.dueAt) : date;
              return (
                <CheckableRow
                  key={task.id}
                  title={task.title}
                  subtitle={dueDate < date ? `En retard · ${formatShortDate(dueDate)}` : joined(dueLabel(task), task.category?.name)}
                  checked={task.status === 'DONE'}
                  onToggle={() => toggleTask(task)}
                  onOpen={() => router.push(`/task/${task.id}`)}
                />
              );
            })}
          </Section>
        </Columns>
      ) : null}
    </Screen>
  );
}

const styles = StyleSheet.create({
  header: { justifyContent: 'space-between', flexWrap: 'nowrap' },
  headerText: { flex: 1, gap: Spacing.half },
  score: { paddingHorizontal: 14, paddingVertical: Spacing.two, borderRadius: 12 },
});
