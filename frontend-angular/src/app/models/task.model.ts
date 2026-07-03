export interface ListEntity {
  id?: string;
  nom?: string;
  couleur?: string | null;
}

export interface Subtask {
  id?: string;
  titre: string;
  statut: boolean;
}

export interface Reminder {
  id?: string;
  dateHeure?: string;
}

export interface Recurrence {
  type?: string;
  daysOfWeek?: string | null;
  dayOfMonth?: number | null;
  weekOfMonth?: number | null;
  weekDay?: string | null;
}

export interface Task {
  id?: string;
  titre: string;
  description?: string | null;
  favori?: boolean;
  statut?: boolean;
  dateObjectif?: string | null;
  recurrence?: Recurrence | null;
  liste?: ListEntity | null;
  subtasks?: Subtask[];
  reminders?: Reminder[];
  dateCreation?: string;
  dateCompletion?: string | null;
}
