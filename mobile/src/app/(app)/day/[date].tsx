import { useQuery } from '@apollo/client/react';
import { useLocalSearchParams } from 'expo-router';

import { DetailHeader } from '@/components/detail-header';
import { Label, QueryState, Screen } from '@/components/ui';
import { formatLongDate } from '@/lib/dates';
import { TODAY } from '@/lib/operations';
import type { Today } from '@/lib/types';

const ENTRY_LABELS = { DONE: 'Fait', MISSED: 'Manqué', SKIPPED: 'Sauté', FROZEN: 'Gel utilisé' };

export default function DayDetailScreen() {
  const { date } = useLocalSearchParams<{ date: string }>();
  const { data, loading, error, refetch } = useQuery<{ today: Today }>(TODAY, {
    variables: { date },
    fetchPolicy: 'cache-and-network',
  });
  const day = data?.today;
  const empty = day && day.tasks.length + day.habits.length === 0;

  return (
    <Screen>
      <DetailHeader title={formatLongDate(date)} />
      <QueryState loading={loading} error={error} hasData={!!day} onRetry={refetch} />
      {day ? <Label variant="title">{day.score == null ? 'Pas de score' : `${Math.round(day.score)} %`}</Label> : null}
      {empty ? <Label secondary>Rien de prévu ce jour-là.</Label> : null}
      {day?.habits.map((habit) => {
        const entry = habit.entries[0];
        const value = entry?.value == null ? '' : ` (${entry.value}${habit.unit ? ` ${habit.unit}` : ''})`;
        return (
          <Label key={habit.id}>
            {habit.name} : {entry ? ENTRY_LABELS[entry.status] : 'Pas de saisie'}
            {value}
          </Label>
        );
      })}
      {day?.tasks.map((task) => (
        <Label key={task.id}>
          {task.title} : {task.status === 'DONE' ? 'Fait' : 'Pas fait'}
        </Label>
      ))}
    </Screen>
  );
}
