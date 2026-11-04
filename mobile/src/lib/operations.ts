import { gql } from '@apollo/client';

const CATEGORY_FIELDS = gql`
  fragment CategoryFields on Category {
    id
    name
    color
  }
`;

const TASK_FIELDS = gql`
  fragment TaskFields on Task {
    id
    title
    description
    priority
    status
    dueAt
    dueKind
    remindAt
    category {
      ...CategoryFields
    }
    subtasks {
      id
      title
      done
      position
    }
  }
  ${CATEGORY_FIELDS}
`;

const HABIT_FIELDS = gql`
  fragment HabitFields on Habit {
    id
    name
    goalType
    targetValue
    unit
    isActive
    timesPerWeek
    doneThisWeek
    currentStreak
    bestStreak
    streakFreezeStock
    category {
      ...CategoryFields
    }
  }
  ${CATEGORY_FIELDS}
`;

export const TODAY = gql`
  query Today($date: Date!) {
    today(date: $date) {
      date
      score
      tasks {
        ...TaskFields
      }
      reminders {
        ...TaskFields
      }
      upcomingReminders {
        id
        title
        remindAt
      }
      habits {
        ...HabitFields
        entries(from: $date, to: $date) {
          id
          date
          status
          value
        }
      }
    }
  }
  ${TASK_FIELDS}
  ${HABIT_FIELDS}
`;

export const TASKS = gql`
  query Tasks {
    tasks(first: 100) {
      edges {
        node {
          ...TaskFields
        }
      }
    }
  }
  ${TASK_FIELDS}
`;

export const TASK = gql`
  query Task($id: ID!) {
    task(id: $id) {
      ...TaskFields
    }
  }
  ${TASK_FIELDS}
`;

export const CREATE_TASK = gql`
  mutation CreateTask($input: CreateTaskInput!) {
    createTask(input: $input) {
      ...TaskFields
    }
  }
  ${TASK_FIELDS}
`;

export const UPDATE_TASK = gql`
  mutation UpdateTask($id: ID!, $input: UpdateTaskInput!) {
    updateTask(id: $id, input: $input) {
      id
      title
      description
      priority
      status
      dueAt
      dueKind
      remindAt
      category {
        ...CategoryFields
      }
    }
  }
  ${CATEGORY_FIELDS}
`;

export const DELETE_TASK = gql`
  mutation DeleteTask($id: ID!) {
    deleteTask(id: $id)
  }
`;

export const ADD_SUBTASK = gql`
  mutation AddSubtask($taskId: ID!, $title: String!) {
    addSubtask(taskId: $taskId, title: $title) {
      id
      title
      done
      position
    }
  }
`;

export const TOGGLE_SUBTASK = gql`
  mutation ToggleSubtask($id: ID!) {
    toggleSubtask(id: $id) {
      id
      done
    }
  }
`;

export const HABITS = gql`
  query Habits {
    habits {
      ...HabitFields
    }
  }
  ${HABIT_FIELDS}
`;

export const HABIT = gql`
  query Habit($id: ID!, $from: Date!, $to: Date!) {
    habit(id: $id) {
      ...HabitFields
      recurrence {
        type
        startDate
        daysOfWeek
        monthDay
        intervalDays
      }
      entries(from: $from, to: $to) {
        id
        date
        status
        value
      }
    }
  }
  ${HABIT_FIELDS}
`;

export const CREATE_HABIT = gql`
  mutation CreateHabit($input: CreateHabitInput!) {
    createHabit(input: $input) {
      id
    }
  }
`;

export const UPDATE_HABIT = gql`
  mutation UpdateHabit($id: ID!, $input: UpdateHabitInput!) {
    updateHabit(id: $id, input: $input) {
      ...HabitFields
    }
  }
  ${HABIT_FIELDS}
`;

export const LOG_HABIT = gql`
  mutation LogHabit($habitId: ID!, $date: Date!, $done: Boolean, $value: Float) {
    logHabitEntry(habitId: $habitId, date: $date, done: $done, value: $value) {
      id
      date
      status
      value
    }
  }
`;

export const CATEGORIES = gql`
  query Categories {
    categories {
      ...CategoryFields
    }
    tags {
      id
      name
      color
    }
  }
  ${CATEGORY_FIELDS}
`;

export const CREATE_CATEGORY = gql`
  mutation CreateCategory($input: CreateCategoryInput!) {
    createCategory(input: $input) {
      ...CategoryFields
    }
  }
  ${CATEGORY_FIELDS}
`;

export const CREATE_TAG = gql`
  mutation CreateTag($input: CreateTagInput!) {
    createTag(input: $input) {
      id
      name
      color
    }
  }
`;

export const HEATMAP = gql`
  query Heatmap($year: Int!) {
    heatmap(year: $year) {
      date
      globalScore
    }
  }
`;

export const ME = gql`
  query Me {
    me {
      email
      timezone
    }
  }
`;
