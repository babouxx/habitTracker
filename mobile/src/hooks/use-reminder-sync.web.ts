import type { Task } from '@/lib/types';

/** Pas de notification locale sur le web : le rappel apparaît dans "Ma journée", rafraîchie chaque minute. */
export function useReminderSync(_reminders: Pick<Task, 'id' | 'title' | 'remindAt'>[] | undefined) {}
