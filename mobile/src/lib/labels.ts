import { formatMonth, formatShortDate, isoDateFromDueAt, timeFromIso } from '@/lib/dates';
import type { Habit, Task } from '@/lib/types';

export function dueLabel(task: Pick<Task, 'dueAt' | 'dueKind'>) {
  if (!task.dueAt) {
    return undefined;
  }
  const date = isoDateFromDueAt(task.dueAt);
  if (task.dueKind === 'END_OF_MONTH') {
    return `Avant fin ${formatMonth(date)}`;
  }
  if (task.dueKind === 'END_OF_YEAR') {
    return `Avant fin ${date.slice(0, 4)}`;
  }
  const time = timeFromIso(task.dueAt);
  return time === '12:00' ? formatShortDate(date) : `${formatShortDate(date)} à ${time}`;
}

export function goalLabel(habit: Pick<Habit, 'goalType' | 'targetValue' | 'unit'>) {
  const unit = habit.unit ? ` ${habit.unit}` : '';
  switch (habit.goalType) {
    case 'BINARY':
      return undefined;
    case 'AT_LEAST':
      return `Objectif ${habit.targetValue}${unit}`;
    case 'AT_MOST':
      return `Maximum ${habit.targetValue}${unit}`;
    case 'DURATION':
      return `Objectif ${habit.targetValue} min`;
  }
}

export function frequencyLabel(habit: Pick<Habit, 'timesPerWeek' | 'doneThisWeek'>) {
  return habit.timesPerWeek ? `${habit.doneThisWeek}/${habit.timesPerWeek} cette semaine` : undefined;
}

export function streakBadge(habit: Pick<Habit, 'currentStreak' | 'timesPerWeek'>) {
  if (habit.currentStreak === 0) {
    return undefined;
  }
  return habit.timesPerWeek ? `🔥 ${habit.currentStreak} sem.` : `🔥 ${habit.currentStreak}`;
}

export function parseNumber(text: string) {
  const value = Number(text.trim().replace(',', '.'));
  return text.trim() === '' || Number.isNaN(value) ? null : value;
}
