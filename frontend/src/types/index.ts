export type Role = 'worker' | 'auditor' | 'admin'

export interface MenuItem {
  path: string
  name: string
  label: string
  icon: string
  kicker: string
  roles: Role[]
}

export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface RepairStep {
  title: string
  risk: '低' | '中' | '高'
  content: string
  tip: string
}
