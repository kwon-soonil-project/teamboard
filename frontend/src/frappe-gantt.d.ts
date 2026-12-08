// frappe-gantt 1.x 는 타입 선언을 제공하지 않아 쓰는 부분만 적어 둡니다.
declare module 'frappe-gantt' {
  export interface FrappeTask {
    id: string
    name: string
    start: string
    end: string
    progress: number
    custom_class?: string
  }
  export interface FrappeOptions {
    view_mode?: 'Day' | 'Week' | 'Month' | 'Year' | string
    language?: string
    readonly?: boolean
    readonly_progress?: boolean
    today_button?: boolean
    view_mode_select?: boolean
    on_click?: (task: FrappeTask) => void
    on_date_change?: (task: FrappeTask, start: Date, end: Date) => void
    on_progress_change?: (task: FrappeTask, progress: number) => void
    [key: string]: unknown
  }
  export default class Gantt {
    constructor(
      wrapper: string | HTMLElement | SVGElement,
      tasks: FrappeTask[],
      options?: FrappeOptions,
    )
    refresh(tasks: FrappeTask[]): void
    change_view_mode(mode?: string, maintainPos?: boolean): void
  }
}
