import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormsModule } from '@angular/forms';
import { TaskListComponent } from './task-list.component';
import { HabitService } from '../../habit.service';

describe('TaskListComponent', () => {
  let component: TaskListComponent;
  let fixture: ComponentFixture<TaskListComponent>;
  let habitService: jasmine.SpyObj<HabitService>;

  beforeEach(async () => {
    const habitSpy = jasmine.createSpyObj('HabitService', [
      'getLists',
      'getTasks',
      'getOccurrences',
      'getImportantTasks',
      'getPlannedTasks',
      'getScore'
    ]);

    const { of } = await import('rxjs');

    habitSpy.getLists.and.returnValue(of([]));
    habitSpy.getTasks.and.returnValue(of([]));
    habitSpy.getOccurrences.and.returnValue(of([]));
    habitSpy.getImportantTasks.and.returnValue(of([]));
    habitSpy.getPlannedTasks.and.returnValue(of([]));
    habitSpy.getScore.and.returnValue(of({ count: 0, score_obj: null }));

    await TestBed.configureTestingModule({
      declarations: [TaskListComponent],
      imports: [FormsModule],
      providers: [{ provide: HabitService, useValue: habitSpy }]
    }).compileComponents();

    fixture = TestBed.createComponent(TaskListComponent);
    component = fixture.componentInstance;
    habitService = TestBed.inject(HabitService) as jasmine.SpyObj<HabitService>;
  });

  it('should load initial data on init', async () => {
    fixture.detectChanges();
    await fixture.whenStable();

    expect(habitService.getLists).toHaveBeenCalled();
    expect(habitService.getTasks).toHaveBeenCalled();
    expect(habitService.getOccurrences).toHaveBeenCalled();
    expect(habitService.getImportantTasks).toHaveBeenCalled();
    expect(habitService.getPlannedTasks).toHaveBeenCalled();
    expect(habitService.getScore).toHaveBeenCalled();
    expect(component.loading).toBeFalse();
  });
});
