import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { Task, ListEntity } from './models/task.model';
import { Occurrence, ScoreResponse } from './models/occurrence.model';

@Injectable({ providedIn: 'root' })
export class HabitService {
  private apiBase = 'http://localhost:8080/api';

  constructor(private http: HttpClient) {}

  getLists(): Observable<ListEntity[]> {
    return this.http.get<ListEntity[]>(`${this.apiBase}/lists`).pipe(catchError(this.handleError));
  }

  createList(list: Partial<ListEntity>): Observable<ListEntity> {
    return this.http.post<ListEntity>(`${this.apiBase}/lists`, list).pipe(catchError(this.handleError));
  }

  deleteList(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiBase}/lists/${id}`).pipe(catchError(this.handleError));
  }

  getTasks(): Observable<Task[]> {
    return this.http.get<Task[]>(`${this.apiBase}/tasks`).pipe(catchError(this.handleError));
  }

  getImportantTasks(): Observable<Task[]> {
    return this.http.get<Task[]>(`${this.apiBase}/tasks/important`).pipe(catchError(this.handleError));
  }

  getPlannedTasks(): Observable<Task[]> {
    return this.http.get<Task[]>(`${this.apiBase}/tasks/planned`).pipe(catchError(this.handleError));
  }

  createTask(task: Partial<Task>): Observable<Task> {
    return this.http.post<Task>(`${this.apiBase}/tasks`, task).pipe(catchError(this.handleError));
  }

  updateTask(id: string, task: Partial<Task>): Observable<Task> {
    return this.http.put<Task>(`${this.apiBase}/tasks/${id}`, task).pipe(catchError(this.handleError));
  }

  deleteTask(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiBase}/tasks/${id}`).pipe(catchError(this.handleError));
  }

  getOccurrences(date: string): Observable<Occurrence[]> {
    return this.http.get<Occurrence[]>(`${this.apiBase}/occurrences/${date}`).pipe(catchError(this.handleError));
  }

  updateOccurrence(id: string, occurrence: Partial<Occurrence>): Observable<Occurrence> {
    return this.http.put<Occurrence>(`${this.apiBase}/occurrences/${id}`, occurrence).pipe(catchError(this.handleError));
  }

  getScore(date: string): Observable<ScoreResponse> {
    return this.http.get<ScoreResponse>(`${this.apiBase}/score/${date}`).pipe(catchError(this.handleError));
  }

  addSubtask(taskId: string, subtask: Partial<any>) {
    return this.http.post<any>(`${this.apiBase}/tasks/${taskId}/subtasks`, subtask).pipe(catchError(this.handleError));
  }

  updateSubtask(id: string, subtask: Partial<any>) {
    return this.http.put<any>(`${this.apiBase}/subtasks/${id}`, subtask).pipe(catchError(this.handleError));
  }

  deleteSubtask(id: string) {
    return this.http.delete(`${this.apiBase}/subtasks/${id}`).pipe(catchError(this.handleError));
  }

  private handleError(error: any) {
    console.error('API error', error);
    return throwError(() => error || 'Server error');
  }
}

