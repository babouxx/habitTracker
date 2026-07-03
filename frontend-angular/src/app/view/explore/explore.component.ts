import { Component, OnInit } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { HabitService } from '../../habit.service';
import { Task } from '../../models/task.model';

@Component({
  selector: 'app-explore',
  templateUrl: './explore.component.html',
  styleUrls: ['./explore.component.scss']
})
export class ExploreComponent implements OnInit {
  loading = false;
  importantTasks: Task[] = [];
  plannedTasks: Task[] = [];
  allTasks: Task[] = [];

  constructor(private habitService: HabitService) {}

  ngOnInit(): void {
    this.loadData();
  }

  async loadData(): Promise<void> {
    this.loading = true;
    try {
      const [importantTasks, plannedTasks, allTasks] = await Promise.all([
        firstValueFrom(this.habitService.getImportantTasks()),
        firstValueFrom(this.habitService.getPlannedTasks()),
        firstValueFrom(this.habitService.getTasks())
      ]);
      this.importantTasks = importantTasks || [];
      this.plannedTasks = plannedTasks || [];
      this.allTasks = allTasks || [];
    } finally {
      this.loading = false;
    }
  }
}
