<template>
  <Teleport to="body">
    <Transition name="aifix-confirm-fade">
      <div
        v-if="state.open"
        class="aifix-confirm-layer"
        role="presentation"
        @click.self="cancel"
        @keydown.esc="cancel"
      >
        <section
          ref="dialogRef"
          class="aifix-confirm-dialog"
          role="dialog"
          aria-modal="true"
          :aria-labelledby="titleId"
          :aria-describedby="messageId"
          tabindex="-1"
        >
          <header class="aifix-confirm-header">
            <div class="aifix-confirm-icon" :class="`is-${state.tone}`">
              <i :class="iconClass" aria-hidden="true"></i>
            </div>
            <div class="aifix-confirm-heading">
              <p class="aifix-confirm-eyebrow">{{ state.eyebrow }}</p>
              <h2 :id="titleId">{{ state.title }}</h2>
            </div>
            <button class="aifix-confirm-close" type="button" aria-label="关闭" @click="cancel">
              <i class="fa-solid fa-xmark" aria-hidden="true"></i>
            </button>
          </header>

          <div class="aifix-confirm-body">
            <p :id="messageId" class="aifix-confirm-message">{{ state.message }}</p>
            <div class="aifix-confirm-hint">
              <span class="aifix-confirm-hint-icon"><i class="fa-solid fa-shield-halved" aria-hidden="true"></i></span>
              <div>
                <strong>{{ state.mode === 'prompt' ? '操作说明' : '操作影响' }}</strong>
                <p>{{ state.hint }}</p>
              </div>
            </div>
            <label v-if="state.mode === 'prompt'" class="aifix-confirm-input-label">
              <span>{{ state.inputLabel }}</span>
              <input
                ref="inputRef"
                v-model="state.inputValue"
                type="text"
                :placeholder="state.placeholder"
                @keydown.enter.prevent="submit"
              >
            </label>
          </div>

          <footer class="aifix-confirm-footer">
            <button class="aifix-confirm-button is-cancel" type="button" @click="cancel">{{ state.cancelLabel }}</button>
            <button ref="confirmRef" class="aifix-confirm-button is-submit" :class="`is-${state.tone}`" type="button" @click="submit">
              <i v-if="state.mode === 'confirm'" :class="iconClass" aria-hidden="true"></i>
              {{ state.confirmLabel }}
            </button>
          </footer>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { confirmDialogState as state, resolveConfirm, resolveDialog } from '@/services/confirmDialog'

const dialogRef = ref<HTMLElement | null>(null)
const confirmRef = ref<HTMLButtonElement | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)
const titleId = 'aifix-confirm-title'
const messageId = 'aifix-confirm-message'
let previousOverflow = ''

const iconClass = computed(() => {
  if (state.mode === 'prompt') return 'fa-solid fa-pen-to-square'
  if (state.tone === 'warning') return 'fa-solid fa-triangle-exclamation'
  if (state.tone === 'primary') return 'fa-solid fa-circle-check'
  return 'fa-solid fa-trash-can'
})

function cancel() {
  if (state.mode === 'prompt') resolveDialog(null)
  else resolveConfirm(false)
}

function submit() {
  if (state.mode === 'prompt') {
    resolveDialog(state.inputValue.trim() || null)
    return
  }
  resolveConfirm(true)
}

watch(() => state.open, async (open) => {
  if (open) {
    previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    await nextTick()
    if (state.mode === 'prompt') inputRef.value?.focus()
    else confirmRef.value?.focus()
  } else {
    document.body.style.overflow = previousOverflow
    dialogRef.value?.focus()
  }
})

onBeforeUnmount(() => {
  document.body.style.overflow = previousOverflow
})
</script>

<style scoped>
.aifix-confirm-layer { position: fixed; inset: 0; z-index: 3000; display: grid; place-items: center; padding: 20px; background: rgba(15, 23, 42, .52); }
.aifix-confirm-dialog { width: min(100%, 620px); overflow: hidden; border: 1px solid #d8e1ef; border-radius: 18px; background: #fff; box-shadow: 0 24px 70px rgba(15, 23, 42, .24); outline: none; }
.aifix-confirm-header { display: flex; align-items: flex-start; gap: 16px; padding: 28px 32px 22px; }
.aifix-confirm-icon { display: grid; flex: 0 0 60px; width: 60px; height: 60px; place-items: center; border: 1px solid; border-radius: 16px; font-size: 24px; }
.aifix-confirm-icon.is-danger { border-color: #fecaca; background: #fff1f2; color: #dc2626; }
.aifix-confirm-icon.is-warning { border-color: #fed7aa; background: #fff7ed; color: #ea580c; }
.aifix-confirm-icon.is-primary { border-color: #bfdbfe; background: #eff6ff; color: #2563eb; }
.aifix-confirm-heading { min-width: 0; padding-top: 2px; }
.aifix-confirm-eyebrow { margin: 0 0 4px; color: #dc2626; font-size: 12px; font-weight: 900; letter-spacing: .08em; }
.aifix-confirm-heading h2 { margin: 0; color: #0f172a; font-size: 24px; font-weight: 900; line-height: 1.25; }
.aifix-confirm-close { display: grid; width: 42px; height: 42px; margin-left: auto; flex: 0 0 auto; place-items: center; border: 1px solid #dbe3ef; border-radius: 10px; background: #fff; color: #475569; font-size: 17px; cursor: pointer; }
.aifix-confirm-close:hover { border-color: #94a3b8; background: #f8fafc; }
.aifix-confirm-body { padding: 0 32px 28px; }
.aifix-confirm-message { margin: 0 0 18px; color: #475569; font-size: 15px; line-height: 1.65; }
.aifix-confirm-hint { display: flex; gap: 12px; border: 1px solid #dbe5f2; border-radius: 14px; background: #f8fafc; padding: 16px; }
.aifix-confirm-hint-icon { display: grid; flex: 0 0 38px; width: 38px; height: 38px; place-items: center; border: 1px solid #dbe5f2; border-radius: 10px; background: #fff; color: #64748b; }
.aifix-confirm-hint strong { display: block; margin: 0 0 4px; color: #334155; font-size: 13px; }
.aifix-confirm-hint p { margin: 0; color: #64748b; font-size: 13px; line-height: 1.6; }
.aifix-confirm-input-label { display: grid; gap: 7px; margin-top: 18px; color: #334155; font-size: 13px; font-weight: 800; }
.aifix-confirm-input-label input { width: 100%; border: 1px solid #cbd5e1; border-radius: 10px; padding: 11px 12px; color: #0f172a; outline: none; }
.aifix-confirm-input-label input:focus { border-color: #60a5fa; box-shadow: 0 0 0 3px rgba(96, 165, 250, .18); }
.aifix-confirm-footer { display: flex; justify-content: flex-end; gap: 12px; border-top: 1px solid #e5eaf2; background: #f8fafc; padding: 20px 32px; }
.aifix-confirm-button { min-width: 116px; border-radius: 10px; padding: 11px 18px; font-size: 14px; font-weight: 800; cursor: pointer; }
.aifix-confirm-button.is-cancel { border: 1px solid #dbe3ef; background: #fff; color: #475569; }
.aifix-confirm-button.is-cancel:hover { background: #f8fafc; }
.aifix-confirm-button.is-submit { border: 1px solid transparent; color: #fff; box-shadow: 0 5px 14px rgba(37, 99, 235, .18); }
.aifix-confirm-button.is-submit.is-danger { background: #ea580c; border-color: #ea580c; }
.aifix-confirm-button.is-submit.is-warning { background: #d97706; border-color: #d97706; }
.aifix-confirm-button.is-submit.is-primary { background: #2563eb; border-color: #2563eb; }
.aifix-confirm-button.is-submit:hover { filter: brightness(.96); }
.aifix-confirm-fade-enter-active, .aifix-confirm-fade-leave-active { transition: opacity .18s ease; }
.aifix-confirm-fade-enter-active .aifix-confirm-dialog, .aifix-confirm-fade-leave-active .aifix-confirm-dialog { transition: transform .18s ease; }
.aifix-confirm-fade-enter-from, .aifix-confirm-fade-leave-to { opacity: 0; }
.aifix-confirm-fade-enter-from .aifix-confirm-dialog, .aifix-confirm-fade-leave-to .aifix-confirm-dialog { transform: translateY(8px) scale(.985); }
@media (max-width: 560px) {
  .aifix-confirm-header { padding: 22px 20px 18px; }
  .aifix-confirm-body { padding: 0 20px 22px; }
  .aifix-confirm-footer { padding: 16px 20px; }
  .aifix-confirm-heading h2 { font-size: 20px; }
  .aifix-confirm-button { flex: 1; min-width: 0; }
}
</style>
