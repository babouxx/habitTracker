import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class HabitService {
  private apiBase = 'http://localhost:8080/api';

  constructor(private http: HttpClient) {}

  getTodayTasks() {
    const today = new Date().toISOString().slice(0, 10);
    return this.http.get<any[]>(`${this.apiBase}/lists`).toPromise();
  }
}
