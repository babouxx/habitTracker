import { HttpClientModule } from '@angular/common/http';
import { NgModule } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { FormsModule } from '@angular/forms';
import { AppComponent } from './app.component';
import { AppRoutingModule } from './app-routing.module';
import { TaskListComponent } from './view/task-list/task-list.component';
import { ExploreComponent } from './view/explore/explore.component';
import { CreateTaskComponent } from './view/create-task/create-task.component';

@NgModule({
  declarations: [AppComponent, TaskListComponent, ExploreComponent, CreateTaskComponent],
  imports: [BrowserModule, HttpClientModule, FormsModule, AppRoutingModule],
  providers: [],
  bootstrap: [AppComponent]
})
export class AppModule {}
