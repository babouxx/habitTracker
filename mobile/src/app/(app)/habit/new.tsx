import { useMutation } from '@apollo/client/react';
import { router } from 'expo-router';

import { DetailHeader } from '@/components/detail-header';
import { HabitForm } from '@/components/habit-form';
import { Screen } from '@/components/ui';
import { CREATE_HABIT } from '@/lib/operations';

export default function NewHabitScreen() {
  const [createHabit] = useMutation(CREATE_HABIT, { refetchQueries: ['Today', 'Habits'] });

  return (
    <Screen>
      <DetailHeader title="Nouvelle habitude" />
      <HabitForm
        submitLabel="Créer"
        onSubmit={async (input) => {
          await createHabit({ variables: { input } });
          router.back();
        }}
      />
    </Screen>
  );
}
