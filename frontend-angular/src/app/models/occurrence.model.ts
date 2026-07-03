import { Task } from './task.model';

export interface Occurrence {
  id?: string;
  task?: Task | null;
  date?: string;
  statut?: boolean;
  sousTachesCompletees?: number | null;
}

export interface ScoreResponse {
  count: number;
  score_obj: number | null;
}
