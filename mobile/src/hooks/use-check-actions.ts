import { useMutation } from '@apollo/client/react';
import * as Haptics from 'expo-haptics';
import { Platform } from 'react-native';

import { LOG_HABIT, UPDATE_TASK } from '@/lib/operations';
import type { Habit, Task } from '@/lib/types';

type LoggedEntry = { __typename: string; id: string; date: string; status: string; value: number | null };

function tapFeedback() {
  if (Platform.OS !== 'web') {
    Haptics.selectionAsync();
  }
}

/** Les saisies de "Ma journée" : réponse optimiste pour l'instantané, refetch ensuite pour le score et le streak. */
export function useCheckActions(date: string) {
  const [updateTask] = useMutation(UPDATE_TASK, { refetchQueries: ['Today'] });
  const [logHabit] = useMutation<{ logHabitEntry: LoggedEntry | null }>(LOG_HABIT, {
    refetchQueries: ['Today', 'Habits', 'Habit'],
  });

  function toggleTask(task: Task) {
    tapFeedback();
    const status = task.status === 'DONE' ? 'TODO' : 'DONE';
    return updateTask({
      variables: { id: task.id, input: { status } },
      optimisticResponse: {
        updateTask: {
          __typename: 'Task',
          id: task.id,
          title: task.title,
          description: task.description ?? null,
          priority: task.priority,
          status,
          dueAt: task.dueAt ?? null,
          dueKind: task.dueKind,
          remindAt: task.remindAt ?? null,
          category: task.category ?? null,
        },
      },
    });
  }

  function toggleHabit(habit: Habit) {
    tapFeedback();
    const done = !habit.entries.some((entry) => entry.date === date && entry.status === 'DONE');
    return logHabit({
      variables: { habitId: habit.id, date, done },
      optimisticResponse: {
        logHabitEntry: done
          ? { __typename: 'HabitEntry', id: `optimistic-${habit.id}`, date, status: 'DONE', value: null }
          : null,
      },
      update(cache, { data }) {
        const entry = data?.logHabitEntry;
        cache.modify({
          id: cache.identify({ __typename: 'Habit', id: habit.id }),
          fields: {
            entries: (_existing, { toReference }) => (entry ? [toReference(entry)] : []),
          },
        });
      },
    });
  }

  /** {@code null} efface la saisie du jour. */
  function logValue(habit: Habit, value: number | null) {
    tapFeedback();
    return logHabit({ variables: value === null ? { habitId: habit.id, date, done: false } : { habitId: habit.id, date, value } });
  }

  return { toggleTask, toggleHabit, logValue };
}
