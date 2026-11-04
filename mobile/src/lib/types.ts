export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE' | 'CANCELLED';
export type DueKind = 'EXACT' | 'END_OF_MONTH' | 'END_OF_YEAR';
export type HabitEntryStatus = 'DONE' | 'MISSED' | 'SKIPPED' | 'FROZEN';
export type RecurrenceType = 'DAILY' | 'WEEKLY' | 'MONTHLY' | 'CUSTOM';
export type HabitGoalType = 'BINARY' | 'AT_LEAST' | 'AT_MOST' | 'DURATION';

export type Category = { id: string; name: string; color: string };
export type Tag = { id: string; name: string; color: string };
export type Subtask = { id: string; title: string; done: boolean; position: number };

export type Recurrence = {
  type: RecurrenceType;
  startDate: string;
  daysOfWeek?: number[] | null;
  monthDay?: number | null;
  intervalDays?: number | null;
};

export type Task = {
  id: string;
  title: string;
  description?: string | null;
  priority: Priority;
  status: TaskStatus;
  dueAt?: string | null;
  dueKind: DueKind;
  remindAt?: string | null;
  category?: Category | null;
  subtasks: Subtask[];
};

export type HabitEntry = {
  id: string;
  date: string;
  status: HabitEntryStatus;
  value?: number | null;
  note?: string | null;
};

export type Habit = {
  id: string;
  name: string;
  goalType: HabitGoalType;
  targetValue?: number | null;
  unit?: string | null;
  isActive: boolean;
  timesPerWeek?: number | null;
  doneThisWeek: number;
  category?: Category | null;
  recurrence?: Recurrence | null;
  currentStreak: number;
  bestStreak: number;
  streakFreezeStock: number;
  entries: HabitEntry[];
};

export type Today = {
  date: string;
  score: number | null;
  tasks: Task[];
  reminders: Task[];
  upcomingReminders: Task[];
  habits: Habit[];
};

export type HeatmapDay = { date: string; globalScore: number | null };

export const PRIORITY_LABELS: Record<Priority, string> = {
  LOW: 'Basse',
  MEDIUM: 'Moyenne',
  HIGH: 'Haute',
  URGENT: 'Urgente',
};

export const STATUS_LABELS: Record<TaskStatus, string> = {
  TODO: 'À faire',
  IN_PROGRESS: 'En cours',
  DONE: 'Fait',
  CANCELLED: 'Abandonné',
};

export const GOAL_LABELS: Record<HabitGoalType, string> = {
  BINARY: 'Fait / pas fait',
  AT_LEAST: 'Chiffre à atteindre',
  AT_MOST: 'Chiffre à ne pas dépasser',
  DURATION: 'Temps à faire',
};
