import { useMutation, useQuery } from '@apollo/client/react';
import { router } from 'expo-router';
import { useState } from 'react';

import { DateTimeFields } from '@/components/date-time-fields';
import { DetailHeader } from '@/components/detail-header';
import { Button, Chip, ErrorText, Field, Input, Row, Screen } from '@/components/ui';
import { errorMessage } from '@/lib/apollo';
import { dueAtFromIsoDate, isValidIsoDate, isValidTime } from '@/lib/dates';
import { CATEGORIES, CREATE_TASK } from '@/lib/operations';
import { PRIORITY_LABELS, type Category, type DueKind, type Priority } from '@/lib/types';

type Deadline = 'NONE' | DueKind;

const DEADLINES: { value: Deadline; label: string }[] = [
  { value: 'NONE', label: 'Aucune' },
  { value: 'EXACT', label: 'Une date' },
  { value: 'END_OF_MONTH', label: 'Avant la fin du mois' },
  { value: 'END_OF_YEAR', label: 'Avant la fin de l’année' },
];

export default function NewTaskScreen() {
  const { data } = useQuery<{ categories: Category[] }>(CATEGORIES);
  const [createTask, { loading }] = useMutation(CREATE_TASK, { refetchQueries: ['Today', 'Tasks'] });
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [priority, setPriority] = useState<Priority>('MEDIUM');
  const [deadline, setDeadline] = useState<Deadline>('NONE');
  const [dueDate, setDueDate] = useState('');
  const [dueTime, setDueTime] = useState('');
  const [withReminder, setWithReminder] = useState(false);
  const [remindDate, setRemindDate] = useState('');
  const [remindTime, setRemindTime] = useState('09:00');
  const [categoryId, setCategoryId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  function deadlineInput() {
    if (deadline === 'NONE') {
      return {};
    }
    if (deadline === 'EXACT') {
      return { dueAt: dueAtFromIsoDate(dueDate, dueTime || undefined), dueKind: deadline };
    }
    return { dueKind: deadline };
  }

  function validationError() {
    if (deadline === 'EXACT' && !isValidIsoDate(dueDate)) {
      return 'La date doit avoir le format AAAA-MM-JJ.';
    }
    if (deadline === 'EXACT' && dueTime && !isValidTime(dueTime)) {
      return 'L’heure doit avoir le format HH:MM.';
    }
    if (withReminder && (!isValidIsoDate(remindDate) || !isValidTime(remindTime))) {
      return 'Le rappel a besoin d’une date et d’une heure valides.';
    }
    return null;
  }

  async function submit() {
    const invalid = validationError();
    setError(invalid);
    if (invalid) {
      return;
    }
    try {
      await createTask({
        variables: {
          input: {
            title,
            description: description || undefined,
            priority,
            categoryId: categoryId ?? undefined,
            remindAt: withReminder ? dueAtFromIsoDate(remindDate, remindTime) : undefined,
            ...deadlineInput(),
          },
        },
      });
      router.back();
    } catch (cause) {
      setError(errorMessage(cause));
    }
  }

  return (
    <Screen>
      <DetailHeader title="Nouvelle tâche" />
      <Field label="Titre">
        <Input accessibilityLabel="Titre" value={title} onChangeText={setTitle} autoFocus />
      </Field>
      <Field label="Description">
        <Input accessibilityLabel="Description" value={description} onChangeText={setDescription} multiline />
      </Field>
      <Field label="Priorité">
        <Row>
          {(Object.keys(PRIORITY_LABELS) as Priority[]).map((value) => (
            <Chip key={value} label={PRIORITY_LABELS[value]} selected={priority === value} onPress={() => setPriority(value)} />
          ))}
        </Row>
      </Field>
      <Field label="Échéance">
        <Row>
          {DEADLINES.map((option) => (
            <Chip key={option.value} label={option.label} selected={deadline === option.value} onPress={() => setDeadline(option.value)} />
          ))}
        </Row>
      </Field>
      {deadline === 'EXACT' ? (
        <DateTimeFields dateLabel="Échéance" date={dueDate} time={dueTime} onChangeDate={setDueDate} onChangeTime={setDueTime} />
      ) : null}
      <Field label="Rappel">
        <Row>
          <Chip label="Aucun" selected={!withReminder} onPress={() => setWithReminder(false)} />
          <Chip label="Me rappeler" selected={withReminder} onPress={() => setWithReminder(true)} />
        </Row>
      </Field>
      {withReminder ? (
        <DateTimeFields dateLabel="Rappel" date={remindDate} time={remindTime} onChangeDate={setRemindDate} onChangeTime={setRemindTime} />
      ) : null}
      {data && data.categories.length > 0 ? (
        <Field label="Catégorie">
          <Row>
            {data.categories.map((category) => (
              <Chip
                key={category.id}
                label={category.name}
                selected={categoryId === category.id}
                onPress={() => setCategoryId(categoryId === category.id ? null : category.id)}
              />
            ))}
          </Row>
        </Field>
      ) : null}
      {error ? <ErrorText>{error}</ErrorText> : null}
      <Button title="Créer" onPress={submit} disabled={loading || !title.trim()} />
    </Screen>
  );
}
