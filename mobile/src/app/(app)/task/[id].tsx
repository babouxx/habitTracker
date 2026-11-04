import { useMutation, useQuery } from '@apollo/client/react';
import { router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';

import { CheckableRow } from '@/components/checkable-row';
import { DateTimeFields } from '@/components/date-time-fields';
import { DetailHeader } from '@/components/detail-header';
import { Button, Chip, Columns, ErrorText, Field, Input, Label, QueryState, Row, Screen, Section } from '@/components/ui';
import { errorMessage } from '@/lib/apollo';
import { addDays, dueAtFromIsoDate, formatDateTime, isValidIsoDate, isValidTime, todayIso } from '@/lib/dates';
import { dueLabel } from '@/lib/labels';
import { ADD_SUBTASK, DELETE_TASK, TASK, TOGGLE_SUBTASK, UPDATE_TASK } from '@/lib/operations';
import { PRIORITY_LABELS, STATUS_LABELS, type Priority, type Task, type TaskStatus } from '@/lib/types';

export default function TaskDetailScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { data, loading, error, refetch } = useQuery<{ task: Task }>(TASK, { variables: { id }, fetchPolicy: 'cache-and-network' });
  const [updateTask] = useMutation(UPDATE_TASK, { refetchQueries: ['Today', 'Tasks'] });
  const [deleteTask] = useMutation(DELETE_TASK, { refetchQueries: ['Today', 'Tasks'] });
  const [addSubtask] = useMutation(ADD_SUBTASK, { refetchQueries: ['Task'] });
  const [toggleSubtask] = useMutation(TOGGLE_SUBTASK);
  const [subtaskTitle, setSubtaskTitle] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [dueTime, setDueTime] = useState('');
  const [remindDate, setRemindDate] = useState('');
  const [remindTime, setRemindTime] = useState('09:00');
  const [actionError, setActionError] = useState<string | null>(null);

  const task = data?.task;

  async function run(action: () => Promise<unknown>) {
    setActionError(null);
    try {
      await action();
    } catch (cause) {
      setActionError(errorMessage(cause));
    }
  }

  function update(input: object) {
    return run(() => updateTask({ variables: { id, input } }));
  }

  function moveDue(days: number) {
    update({ dueAt: dueAtFromIsoDate(addDays(todayIso(), days)), dueKind: 'EXACT' });
  }

  function applyDueDate() {
    if (!isValidIsoDate(dueDate) || (dueTime && !isValidTime(dueTime))) {
      setActionError('Date ou heure invalide.');
      return;
    }
    update({ dueAt: dueAtFromIsoDate(dueDate, dueTime || undefined), dueKind: 'EXACT' });
  }

  function applyReminder() {
    if (!isValidIsoDate(remindDate) || !isValidTime(remindTime)) {
      setActionError('Le rappel a besoin d’une date et d’une heure valides.');
      return;
    }
    update({ remindAt: dueAtFromIsoDate(remindDate, remindTime) });
  }

  function submitSubtask() {
    const title = subtaskTitle.trim();
    if (title) {
      setSubtaskTitle('');
      run(() => addSubtask({ variables: { taskId: id, title } }));
    }
  }

  function remove() {
    run(async () => {
      await deleteTask({ variables: { id } });
      router.back();
    });
  }

  return (
    <Screen>
      <DetailHeader title="Tâche" />
      <QueryState loading={loading} error={error} hasData={!!task} onRetry={refetch} />
      {task ? (
        <>
          <Label variant="title">{task.title}</Label>
          {task.description ? <Label secondary>{task.description}</Label> : null}

          <Columns>
            <Section title="Suivi">
              <Field label="Statut">
                <Row>
                  {(Object.keys(STATUS_LABELS) as TaskStatus[]).map((value) => (
                    <Chip key={value} label={STATUS_LABELS[value]} selected={task.status === value} onPress={() => update({ status: value })} />
                  ))}
                </Row>
              </Field>
              <Field label="Priorité">
                <Row>
                  {(Object.keys(PRIORITY_LABELS) as Priority[]).map((value) => (
                    <Chip key={value} label={PRIORITY_LABELS[value]} selected={task.priority === value} onPress={() => update({ priority: value })} />
                  ))}
                </Row>
              </Field>
              <Field label="Sous-tâches">
                {task.subtasks.map((subtask) => (
                  <CheckableRow
                    key={subtask.id}
                    title={subtask.title}
                    checked={subtask.done}
                    onToggle={() => run(() => toggleSubtask({ variables: { id: subtask.id } }))}
                  />
                ))}
                <Input placeholder="Ajouter une sous-tâche" value={subtaskTitle} onChangeText={setSubtaskTitle} onSubmitEditing={submitSubtask} />
              </Field>
            </Section>

            <Section title="Échéance et rappel">
              <Field label="Échéance">
                <Label>{dueLabel(task) ?? 'Aucune'}</Label>
                <Row>
                  <Button title="Aujourd’hui" kind="secondary" onPress={() => moveDue(0)} />
                  <Button title="Demain" kind="secondary" onPress={() => moveDue(1)} />
                  <Button title="Dans 7 jours" kind="secondary" onPress={() => moveDue(7)} />
                  <Button title="Fin du mois" kind="secondary" onPress={() => update({ dueKind: 'END_OF_MONTH' })} />
                  <Button title="Fin de l’année" kind="secondary" onPress={() => update({ dueKind: 'END_OF_YEAR' })} />
                  {task.dueAt ? <Button title="Retirer" kind="secondary" onPress={() => update({ dueAt: null, dueKind: 'EXACT' })} /> : null}
                </Row>
              </Field>
              <DateTimeFields dateLabel="Échéance" date={dueDate} time={dueTime} onChangeDate={setDueDate} onChangeTime={setDueTime} />
              <Button title="Appliquer cette échéance" kind="secondary" onPress={applyDueDate} disabled={!dueDate} />

              <Field label="Rappel">
                <Label>{task.remindAt ? formatDateTime(task.remindAt) : 'Aucun'}</Label>
              </Field>
              <DateTimeFields dateLabel="Rappel" date={remindDate} time={remindTime} onChangeDate={setRemindDate} onChangeTime={setRemindTime} />
              <Row>
                <Button title="Enregistrer le rappel" kind="secondary" onPress={applyReminder} disabled={!remindDate} />
                {task.remindAt ? <Button title="Retirer le rappel" kind="secondary" onPress={() => update({ remindAt: null })} /> : null}
              </Row>
            </Section>
          </Columns>

          {actionError ? <ErrorText>{actionError}</ErrorText> : null}
          <Button title="Supprimer" kind="danger" onPress={remove} />
        </>
      ) : null}
    </Screen>
  );
}
