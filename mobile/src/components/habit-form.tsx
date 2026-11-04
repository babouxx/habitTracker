import { useQuery } from '@apollo/client/react';
import { useState } from 'react';

import { Button, Chip, ErrorText, Field, Input, Label, Row, Spaced } from '@/components/ui';
import { errorMessage } from '@/lib/apollo';
import { todayIso } from '@/lib/dates';
import { parseNumber } from '@/lib/labels';
import { CATEGORIES } from '@/lib/operations';
import { GOAL_LABELS, type Category, type Habit, type HabitGoalType } from '@/lib/types';

type FrequencyKind = 'DAILY' | 'TIMES_PER_WEEK' | 'WEEKLY' | 'MONTHLY' | 'CUSTOM';

const FREQUENCIES: { kind: FrequencyKind; label: string }[] = [
  { kind: 'DAILY', label: 'Chaque jour' },
  { kind: 'TIMES_PER_WEEK', label: 'N fois par semaine' },
  { kind: 'WEEKLY', label: 'Jours précis' },
  { kind: 'MONTHLY', label: 'Chaque mois' },
  { kind: 'CUSTOM', label: 'Tous les N jours' },
];

const DAYS = ['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'];

type Frequency = { kind: FrequencyKind; timesPerWeek: number; daysOfWeek: number[]; monthDay: string; intervalDays: string };

function initialFrequency(habit?: Habit): Frequency {
  const rule = habit?.recurrence;
  return {
    kind: habit?.timesPerWeek ? 'TIMES_PER_WEEK' : (rule?.type ?? 'DAILY'),
    timesPerWeek: habit?.timesPerWeek ?? 3,
    daysOfWeek: rule?.daysOfWeek ?? [],
    monthDay: String(rule?.monthDay ?? 1),
    intervalDays: String(rule?.intervalDays ?? 2),
  };
}

function frequencyInput(frequency: Frequency, startDate: string) {
  switch (frequency.kind) {
    case 'TIMES_PER_WEEK':
      return { timesPerWeek: frequency.timesPerWeek };
    case 'DAILY':
      return { recurrence: { type: 'DAILY', startDate } };
    case 'WEEKLY':
      return { recurrence: { type: 'WEEKLY', startDate, daysOfWeek: frequency.daysOfWeek } };
    case 'MONTHLY':
      return { recurrence: { type: 'MONTHLY', startDate, monthDay: Number(frequency.monthDay) } };
    case 'CUSTOM':
      return { recurrence: { type: 'CUSTOM', startDate, intervalDays: Number(frequency.intervalDays) } };
  }
}

/** Création et modification partagent le même formulaire : seule la valeur de départ change. */
export function HabitForm({
  habit,
  submitLabel,
  onSubmit,
}: {
  habit?: Habit;
  submitLabel: string;
  onSubmit: (input: object) => Promise<unknown>;
}) {
  const { data } = useQuery<{ categories: Category[] }>(CATEGORIES);
  const initial = initialFrequency(habit);
  const [name, setName] = useState(habit?.name ?? '');
  const [goalType, setGoalType] = useState<HabitGoalType>(habit?.goalType ?? 'BINARY');
  const [target, setTarget] = useState(habit?.targetValue == null ? '' : String(habit.targetValue));
  const [unit, setUnit] = useState(habit?.unit ?? '');
  const [frequency, setFrequency] = useState(initial);
  const [categoryId, setCategoryId] = useState(habit?.category?.id ?? null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function toggleDay(day: number) {
    const daysOfWeek = frequency.daysOfWeek.includes(day)
      ? frequency.daysOfWeek.filter((other) => other !== day)
      : [...frequency.daysOfWeek, day];
    setFrequency({ ...frequency, daysOfWeek });
  }

  async function submit() {
    const numeric = goalType !== 'BINARY';
    const targetValue = parseNumber(target);
    if (numeric && targetValue === null) {
      setError('Indique la valeur de l’objectif.');
      return;
    }
    // Une règle est immuable : on n'en crée une nouvelle que si la fréquence a vraiment changé.
    const frequencyChanged = !habit || JSON.stringify(frequency) !== JSON.stringify(initial);
    setError(null);
    setBusy(true);
    try {
      await onSubmit({
        name,
        goalType,
        ...(numeric ? { targetValue, unit: unit || undefined } : {}),
        ...(categoryId ? { categoryId } : {}),
        ...(frequencyChanged ? frequencyInput(frequency, habit?.recurrence?.startDate ?? todayIso()) : {}),
      });
    } catch (cause) {
      setError(errorMessage(cause));
      setBusy(false);
    }
  }

  return (
    <Spaced>
      <Field label="Nom">
        <Input accessibilityLabel="Nom" value={name} onChangeText={setName} autoFocus={!habit} />
      </Field>

      <Field label="Objectif">
        <Row>
          {(Object.keys(GOAL_LABELS) as HabitGoalType[]).map((value) => (
            <Chip key={value} label={GOAL_LABELS[value]} selected={goalType === value} onPress={() => setGoalType(value)} />
          ))}
        </Row>
      </Field>

      {goalType !== 'BINARY' ? (
        <Row>
          <Field label={goalType === 'DURATION' ? 'Durée en minutes' : 'Valeur'}>
            <Input accessibilityLabel="Valeur de l’objectif" keyboardType="decimal-pad" value={target} onChangeText={setTarget} placeholder="10" />
          </Field>
          {goalType !== 'DURATION' ? (
            <Field label="Unité (optionnelle)">
              <Input accessibilityLabel="Unité" value={unit} onChangeText={setUnit} placeholder="pages, km, cafés…" />
            </Field>
          ) : null}
        </Row>
      ) : null}
      {goalType === 'AT_MOST' ? <Label secondary>Un jour sans saisie compte comme réussi.</Label> : null}

      <Field label="Fréquence">
        <Row>
          {FREQUENCIES.map((option) => (
            <Chip
              key={option.kind}
              label={option.label}
              selected={frequency.kind === option.kind}
              onPress={() => setFrequency({ ...frequency, kind: option.kind })}
            />
          ))}
        </Row>
      </Field>

      {frequency.kind === 'TIMES_PER_WEEK' ? (
        <Field label="Nombre de jours par semaine">
          <Row>
            {[1, 2, 3, 4, 5, 6, 7].map((times) => (
              <Chip
                key={times}
                label={String(times)}
                selected={frequency.timesPerWeek === times}
                onPress={() => setFrequency({ ...frequency, timesPerWeek: times })}
              />
            ))}
          </Row>
        </Field>
      ) : null}
      {frequency.kind === 'WEEKLY' ? (
        <Row>
          {DAYS.map((label, index) => (
            <Chip key={label} label={label} selected={frequency.daysOfWeek.includes(index + 1)} onPress={() => toggleDay(index + 1)} />
          ))}
        </Row>
      ) : null}
      {frequency.kind === 'MONTHLY' ? (
        <Field label="Jour du mois">
          <Input keyboardType="number-pad" value={frequency.monthDay} onChangeText={(monthDay) => setFrequency({ ...frequency, monthDay })} />
        </Field>
      ) : null}
      {frequency.kind === 'CUSTOM' ? (
        <Field label="Intervalle en jours">
          <Input keyboardType="number-pad" value={frequency.intervalDays} onChangeText={(intervalDays) => setFrequency({ ...frequency, intervalDays })} />
        </Field>
      ) : null}
      {frequency.kind === 'WEEKLY' || frequency.kind === 'MONTHLY' || frequency.kind === 'CUSTOM' ? (
        <Label secondary>Le streak compte les habitudes quotidiennes et N fois par semaine.</Label>
      ) : null}
      {frequency.kind === 'TIMES_PER_WEEK' ? <Label secondary>Le streak se compte en semaines réussies.</Label> : null}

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
      <Button title={submitLabel} onPress={submit} disabled={busy || !name.trim()} />
    </Spaced>
  );
}
