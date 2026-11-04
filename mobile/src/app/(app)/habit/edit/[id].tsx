import { useMutation, useQuery } from '@apollo/client/react';
import { router, useLocalSearchParams } from 'expo-router';

import { DetailHeader } from '@/components/detail-header';
import { HabitForm } from '@/components/habit-form';
import { QueryState, Screen } from '@/components/ui';
import { todayIso } from '@/lib/dates';
import { HABIT, UPDATE_HABIT } from '@/lib/operations';
import type { Habit } from '@/lib/types';

export default function EditHabitScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const today = todayIso();
  const { data, loading, error, refetch } = useQuery<{ habit: Habit }>(HABIT, {
    variables: { id, from: today, to: today },
    fetchPolicy: 'network-only',
  });
  const [updateHabit] = useMutation(UPDATE_HABIT, { refetchQueries: ['Today', 'Habits', 'Habit'] });

  return (
    <Screen>
      <DetailHeader title="Modifier l’habitude" />
      <QueryState loading={loading} error={error} hasData={!!data} onRetry={refetch} />
      {data ? (
        <HabitForm
          habit={data.habit}
          submitLabel="Enregistrer"
          onSubmit={async (input) => {
            await updateHabit({ variables: { id, input } });
            router.back();
          }}
        />
      ) : null}
    </Screen>
  );
}
