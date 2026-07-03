import { Component, OnInit } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { HabitService } from '../../habit.service';
import { Task } from '../../models/task.model';
import { Occurrence, ScoreResponse } from '../../models/occurrence.model';

@Component({
  selector: 'app-task-list',
  templateUrl: './task-list.component.html',
  styleUrls: ['./task-list.component.scss']
})
export class TaskListComponent implements OnInit {
  loading = true;
  todayDate = new Date().toISOString().slice(0, 10);

  tasks: Task[] = [];
  todayOccurrences: Occurrence[] = [];
  score: ScoreResponse | null = null;

  constructor(private habitService: HabitService) {}

  ngOnInit(): void {
    this.loadData();
  }

  async loadData(): Promise<void> {
    this.loading = true;
    try {
      const [tasks, todayOccurrences, score] = await Promise.all([
        firstValueFrom(this.habitService.getTasks()),
        firstValueFrom(this.habitService.getOccurrences(this.todayDate)),
        firstValueFrom(this.habitService.getScore(this.todayDate))
      ]);

      this.tasks = tasks || [];
      this.todayOccurrences = todayOccurrences || [];
      this.score = score || { count: 0, score_obj: null };
    } finally {
      this.loading = false;
    }
  }

  async toggleTask(task: Task): Promise<void> {
    await firstValueFrom(this.habitService.updateTask(task.id!, { ...task, statut: !task.statut }));
    await this.loadData();
  }

  async toggleOccurrence(occurrence: Occurrence): Promise<void> {
    await firstValueFrom(this.habitService.updateOccurrence(occurrence.id!, { ...occurrence, statut: !occurrence.statut }));
    await this.loadData();
  }
}
