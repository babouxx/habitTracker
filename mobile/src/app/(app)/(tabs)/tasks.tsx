import { useMutation, useQuery } from '@apollo/client/react';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useMemo, useState } from 'react';

import { CheckableRow } from '@/components/checkable-row';
import { Button, Chip, Grid, Label, QueryState, Row, Screen } from '@/components/ui';
import { isoDateFromDueAt, todayIso } from '@/lib/dates';
import { dueLabel } from '@/lib/labels';
import { TASKS, UPDATE_TASK } from '@/lib/operations';
import type { Task } from '@/lib/types';

type Filter = 'all' | 'upcoming' | 'overdue';

const FILTERS: { key: Filter; label: string }[] = [
  { key: 'all', label: 'Toutes' },
  { key: 'upcoming', label: 'À venir' },
  { key: 'overdue', label: 'En retard' },
];

function isOpen(task: Task) {
  return task.status === 'TODO' || task.status === 'IN_PROGRESS';
}

function matches(task: Task, filter: Filter, today: string) {
  if (filter === 'all') {
    return true;
  }
  if (!task.dueAt || !isOpen(task)) {
    return false;
  }
  const due = isoDateFromDueAt(task.dueAt);
  return filter === 'overdue' ? due < today : due >= today;
}

export default function TasksScreen() {
  const { data, loading, error, refetch } = useQuery<{ tasks: { edges: { node: Task }[] } }>(TASKS, {
    fetchPolicy: 'cache-and-network',
  });
  const [updateTask] = useMutation(UPDATE_TASK, { refetchQueries: ['Today'] });
  const [filter, setFilter] = useState<Filter>('all');
  const today = todayIso();

  useFocusEffect(
    useCallback(() => {
      refetch();
    }, [refetch]),
  );

  const tasks = useMemo(
    () => data?.tasks.edges.map((edge) => edge.node).filter((task) => matches(task, filter, today)) ?? [],
    [data, filter, today],
  );

  return (
    <Screen>
      <Label variant="title">Tâches</Label>
      <Row>
        {FILTERS.map((option) => (
          <Chip key={option.key} label={option.label} selected={filter === option.key} onPress={() => setFilter(option.key)} />
        ))}
        <Button title="Nouvelle tâche" onPress={() => router.push('/task/new')} />
      </Row>
      <QueryState loading={loading} error={error} hasData={!!data} onRetry={refetch} />
      {data && tasks.length === 0 ? <Label secondary>Aucune tâche ici.</Label> : null}
      <Grid>
        {tasks.map((task) => (
          <CheckableRow
            key={task.id}
            title={task.title}
            subtitle={dueLabel(task)}
            checked={task.status === 'DONE'}
            onToggle={() =>
              updateTask({
                variables: { id: task.id, input: { status: task.status === 'DONE' ? 'TODO' : 'DONE' } },
              })
            }
            onOpen={() => router.push(`/task/${task.id}`)}
          />
        ))}
      </Grid>
    </Screen>
  );
}
