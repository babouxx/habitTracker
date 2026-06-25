import { Component, OnInit } from '@angular/core';
import { HabitService } from '../../habit.service';

@Component({
  selector: 'app-task-list',
  templateUrl: './task-list.component.html',
  styleUrls: ['./task-list.component.scss']
})
export class TaskListComponent implements OnInit {
  loading = true;
  todayTasks: any[] = [];

  constructor(private habitService: HabitService) {}

  ngOnInit(): void {
    this.loadTodayTasks();
  }

  async loadTodayTasks(): Promise<void> {
    console.log('Loading today tasks...');
    this.loading = true;
    try {
      this.todayTasks = await this.habitService.getTodayTasks();
      console.log('Today tasks loaded:', this.todayTasks);
    } finally {
      this.loading = false;
      console.log('Finished loading today tasks.');
    }
  }
}
