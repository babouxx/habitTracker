import { Component, OnInit } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { HabitService } from '../../habit.service';
import { ListEntity, Task } from '../../models/task.model';

@Component({
  selector: 'app-create-task',
  templateUrl: './create-task.component.html',
  styleUrls: ['./create-task.component.scss']
})
export class CreateTaskComponent implements OnInit {
  loading = false;
  lists: ListEntity[] = [];

  newListName = '';
  newListColor = '#2563eb';

  newTask: Partial<Task> = {
    titre: '',
    description: '',
    dateObjectif: '',
    favori: false,
    statut: false,
    recurrence: { type: 'NONE' },
    liste: null,
    subtasks: [],
    reminders: []
  };

  constructor(private habitService: HabitService) {}

  ngOnInit(): void {
    this.loadLists();
  }

  async loadLists(): Promise<void> {
    this.loading = true;
    try {
      this.lists = await firstValueFrom(this.habitService.getLists());
    } finally {
      this.loading = false;
    }
  }

  async createList(): Promise<void> {
    if (!this.newListName.trim()) {
      return;
    }

    const created = await firstValueFrom(
      this.habitService.createList({
        nom: this.newListName.trim(),
        couleur: this.newListColor
      })
    );

    this.lists = [...this.lists, created];
    this.newListName = '';
    this.newListColor = '#2563eb';
  }

  async createTask(): Promise<void> {
    if (!this.newTask.titre?.trim()) {
      return;
    }

    const payload = {
      ...this.newTask,
      titre: this.newTask.titre.trim(),
      description: this.newTask.description?.trim() || '',
      dateObjectif: this.newTask.dateObjectif || null,
      liste: this.newTask.liste ? { id: this.newTask.liste.id } : null,
      recurrence: this.newTask.recurrence?.type ? { ...this.newTask.recurrence } : null,
      subtasks: (this.newTask.subtasks || []).filter((subtask: any) => subtask.titre?.trim())
    };

    await firstValueFrom(this.habitService.createTask(payload));
    this.newTask = {
      titre: '',
      description: '',
      dateObjectif: '',
      favori: false,
      statut: false,
      recurrence: { type: 'NONE' },
      liste: null,
      subtasks: [],
      reminders: []
    };
  }
}
