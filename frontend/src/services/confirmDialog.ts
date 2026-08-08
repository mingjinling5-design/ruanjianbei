import { reactive } from 'vue'

export type ConfirmTone = 'danger' | 'warning' | 'primary'

export type ConfirmDialogOptions = {
  title?: string
  eyebrow?: string
  hint?: string
  confirmLabel?: string
  cancelLabel?: string
  tone?: ConfirmTone
}

export type PromptDialogOptions = ConfirmDialogOptions & {
  inputLabel?: string
  placeholder?: string
}

type DialogResult = boolean | string | null

export const confirmDialogState = reactive({
  open: false,
  mode: 'confirm' as 'confirm' | 'prompt',
  message: '',
  title: '确认操作',
  eyebrow: '高风险操作',
  hint: '请核对当前操作范围，确认后系统会立即提交变更。',
  confirmLabel: '确认操作',
  cancelLabel: '取消',
  tone: 'danger' as ConfirmTone,
  inputLabel: '输入内容',
  inputValue: '',
  placeholder: '',
  resolve: null as ((value: DialogResult) => void) | null
})

function finishDialog(value: DialogResult) {
  const resolve = confirmDialogState.resolve
  confirmDialogState.open = false
  confirmDialogState.resolve = null
  resolve?.(value)
}

function beginDialog(mode: 'confirm' | 'prompt', message: string, options: ConfirmDialogOptions & { inputLabel?: string; inputValue?: string; placeholder?: string }) {
  if (confirmDialogState.resolve) finishDialog(mode === 'prompt' ? null : false)

  confirmDialogState.mode = mode
  confirmDialogState.message = message
  confirmDialogState.title = options.title || (mode === 'prompt' ? '填写操作信息' : '确认操作')
  confirmDialogState.eyebrow = options.eyebrow || '高风险操作'
  confirmDialogState.hint = options.hint || (mode === 'prompt' ? '请填写后继续，取消不会提交本次操作。' : '请核对当前操作范围，确认后系统会立即提交变更。')
  confirmDialogState.confirmLabel = options.confirmLabel || (mode === 'prompt' ? '继续' : '确认操作')
  confirmDialogState.cancelLabel = options.cancelLabel || '取消'
  confirmDialogState.tone = options.tone || (mode === 'prompt' ? 'primary' : 'danger')
  confirmDialogState.inputLabel = options.inputLabel || '输入内容'
  confirmDialogState.inputValue = options.inputValue || ''
  confirmDialogState.placeholder = options.placeholder || ''

  return new Promise<DialogResult>((resolve) => {
    confirmDialogState.resolve = resolve
    confirmDialogState.open = true
  })
}

export function requestConfirm(message: string, options: ConfirmDialogOptions = {}) {
  return beginDialog('confirm', message, options) as Promise<boolean>
}

export function requestPrompt(message: string, defaultValue = '', options: PromptDialogOptions = {}) {
  return beginDialog('prompt', message, {
    ...options,
    inputValue: defaultValue
  }) as Promise<string | null>
}

export function resolveConfirm(value: boolean) {
  finishDialog(value)
}

export function resolveDialog(value: DialogResult) {
  finishDialog(value)
}

declare global {
  interface Window {
    AifixConfirm?: {
      open: typeof requestConfirm
      close: () => void
    }
    AifixPrompt?: {
      open: typeof requestPrompt
      close: () => void
    }
  }
}

export function installConfirmDialog() {
  window.AifixConfirm = {
    open: requestConfirm,
    close: () => finishDialog(false)
  }
  window.AifixPrompt = {
    open: requestPrompt,
    close: () => finishDialog(null)
  }
}
