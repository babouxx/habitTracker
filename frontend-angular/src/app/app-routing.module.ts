import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { CreateTaskComponent } from './view/create-task/create-task.component';
import { ExploreComponent } from './view/explore/explore.component';
import { TaskListComponent } from './view/task-list/task-list.component';

const routes: Routes = [
  { path: '', redirectTo: '/today', pathMatch: 'full' },
  { path: 'today', component: TaskListComponent },
  { path: 'explore', component: ExploreComponent },
  { path: 'create', component: CreateTaskComponent }
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule {}
