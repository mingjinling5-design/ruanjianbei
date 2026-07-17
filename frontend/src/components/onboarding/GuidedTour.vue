<template>
  <Teleport to="body">
    <button
      v-if="authenticated && !running"
      data-guided-tour-trigger
      class="guided-tour-trigger"
      type="button"
      aria-label="打开新手教学"
      title="打开新手教学"
      @click="openCenter"
    >
      <i class="fa-solid fa-circle-question"></i><span>新手教学</span>
    </button>

    <div v-if="centerOpen" class="guided-tour-center-backdrop" @click.self="closeCenter">
      <section class="guided-tour-center" role="dialog" aria-modal="true" :aria-label="`${roleName}新手教学中心`">
        <header>
          <div>
            <p>{{ roleName }}课程</p>
            <h2>新手教学中心</h2>
            <span>按业务区域分章节学习，可随时退出并继续上次进度。</span>
          </div>
          <button type="button" aria-label="关闭教学中心" @click="closeCenter"><i class="fa-solid fa-xmark"></i></button>
        </header>
        <div class="guided-tour-progress-summary">
          <div><b>{{ completedCount }}</b><span>已完成章节</span></div>
          <div><b>{{ modules.length }}</b><span>全部章节</span></div>
          <div><b>{{ totalSteps }}</b><span>详细步骤</span></div>
          <button v-if="resumeModule" type="button" @click="resumeLast"><i class="fa-solid fa-play"></i>继续上次学习</button>
        </div>
        <div class="guided-tour-module-list">
          <article v-for="(module, index) in modules" :key="module.id" :class="{ completed: isCompleted(module.id) }">
            <div class="module-number"><i v-if="isCompleted(module.id)" class="fa-solid fa-check"></i><span v-else>{{ index + 1 }}</span></div>
            <div class="module-copy">
              <div><i :class="`fa-solid ${module.icon}`"></i><h3>{{ module.title }}</h3><span>{{ module.steps.length }} 步</span></div>
              <p>{{ module.summary }}</p>
            </div>
            <button type="button" @click="startModule(module, isCompleted(module.id) ? 0 : savedStep(module.id))">
              {{ isCompleted(module.id) ? '重新学习' : savedStep(module.id) > 0 ? '继续' : '开始' }}
            </button>
          </article>
        </div>
        <footer>
          <span>教学只读取页面并指引操作，不会自动提交业务数据。</span>
          <button type="button" @click="resetProgress">重置全部进度</button>
        </footer>
      </section>
    </div>

    <template v-if="running && currentStep">
      <div class="guided-tour-dim" aria-hidden="true"></div>
      <div class="guided-tour-spotlight" :style="spotlightStyle" aria-hidden="true"></div>
      <section class="guided-tour-tooltip" :style="tooltipStyle" role="dialog" aria-live="polite">
        <header>
          <div><span>{{ currentModule?.title }}</span><b>{{ stepIndex + 1 }} / {{ currentModule?.steps.length }}</b></div>
          <button type="button" aria-label="退出本章节" @click="exitTour"><i class="fa-solid fa-xmark"></i></button>
        </header>
        <div class="guided-tour-step-body">
          <h2>{{ currentStep.title }}</h2>
          <div v-if="!targetFound" class="guided-tour-target-message" role="status">
            <i class="fa-solid fa-circle-info"></i>
            <div><b>当前步骤暂无可演示内容</b><span>{{ targetMessage }}</span></div>
          </div>
          <dl>
            <div><dt>能做什么</dt><dd>{{ currentStep.purpose }}</dd></div>
            <div><dt>怎么操作</dt><dd>{{ currentStep.action }}</dd></div>
            <div><dt>完成标准</dt><dd>{{ currentStep.success }}</dd></div>
            <div v-if="currentStep.caution" class="caution"><dt>注意</dt><dd>{{ currentStep.caution }}</dd></div>
          </dl>
        </div>
        <div class="guided-tour-step-track"><span :style="{ width: `${stepProgress}%` }"></span></div>
        <footer>
          <button type="button" class="quiet" :disabled="stepIndex === 0" @click="previousStep"><i class="fa-solid fa-angle-left"></i>上一步</button>
          <button type="button" class="text" @click="exitTour">退出教学</button>
          <button type="button" class="primary" @click="nextStep">{{ isLastStep ? '完成本章' : '下一步' }}<i class="fa-solid fa-angle-right"></i></button>
        </footer>
      </section>
    </template>
  </Teleport>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { roleLabel, tourModules, type TourModule, type TourRole } from '@/services/guidedTour'

const router = useRouter()
const route = useRoute()
const centerOpen = ref(false)
const currentModule = ref<TourModule | null>(null)
const stepIndex = ref(0)
const targetRect = ref<DOMRect | null>(null)
const targetElement = ref<HTMLElement | null>(null)
const targetFound = ref(true)
const targetMessage = ref('')
const progressRevision = ref(0)

const role = computed<TourRole>(() => localStorage.getItem('role') === 'admin' || route.path.startsWith('/admin') ? 'admin' : 'user')
const authenticated = computed(() => Boolean(localStorage.getItem('token')) && !route.meta.public)
const roleName = computed(() => roleLabel(role.value))
const modules = computed(() => tourModules[role.value])
const running = computed(() => Boolean(currentModule.value))
const currentStep = computed(() => currentModule.value?.steps[stepIndex.value] || null)
const isLastStep = computed(() => stepIndex.value === (currentModule.value?.steps.length || 1) - 1)
const totalSteps = computed(() => modules.value.reduce((sum, item) => sum + item.steps.length, 0))
const stepProgress = computed(() => currentModule.value ? ((stepIndex.value + 1) / currentModule.value.steps.length) * 100 : 0)
const completedCount = computed(() => { progressRevision.value; return modules.value.filter(item => isCompleted(item.id)).length })
const resumeModule = computed(() => { progressRevision.value; const id = localStorage.getItem(storageKey('last-module')); return modules.value.find(item => item.id === id) || null })

function storageKey(suffix: string) { return `aifix-guided-tour:${role.value}:${suffix}` }
function moduleKey(id: string) { return storageKey(`module:${id}`) }
function readProgress(id: string) { try { return JSON.parse(localStorage.getItem(moduleKey(id)) || '{}') as { step?: number; completed?: boolean } } catch { return {} } }
function savedStep(id: string) { return Math.max(0, Math.min(readProgress(id).step || 0, (modules.value.find(item => item.id === id)?.steps.length || 1) - 1)) }
function isCompleted(id: string) { return Boolean(readProgress(id).completed) }
function writeProgress(id: string, step: number, completed = false) { localStorage.setItem(moduleKey(id), JSON.stringify({ step, completed, updatedAt: new Date().toISOString() })); localStorage.setItem(storageKey('last-module'), id); progressRevision.value += 1 }

const spotlightStyle = computed(() => {
  const rect = targetRect.value
  if (!rect) return { display: 'none' }
  return { left: `${Math.max(8, rect.left - 8)}px`, top: `${Math.max(8, rect.top - 8)}px`, width: `${Math.min(window.innerWidth - 16, rect.width + 16)}px`, height: `${Math.min(window.innerHeight - 16, rect.height + 16)}px` }
})

const tooltipStyle = computed(() => {
  const rect = targetRect.value
  const width = Math.min(430, window.innerWidth - 24)
  if (!rect) return { left: '12px', bottom: '12px', width: `${width}px` }
  let left = rect.right + 18
  let top = Math.max(12, rect.top)
  if (left + width > window.innerWidth - 12) left = Math.max(12, rect.left - width - 18)
  if (left < 12 || rect.width > window.innerWidth * 0.72) {
    left = Math.max(12, Math.min(window.innerWidth - width - 12, rect.left))
    top = rect.bottom + 18
    if (top + 470 > window.innerHeight) top = Math.max(12, rect.top - 480)
  }
  return { left: `${left}px`, top: `${Math.min(top, Math.max(12, window.innerHeight - 500))}px`, width: `${width}px` }
})

function openCenter() { centerOpen.value = true; localStorage.setItem(storageKey('welcome-seen'), 'true') }
function closeCenter() { centerOpen.value = false }
function resetProgress() {
  if (!window.confirm(`确认重置${roleName.value}全部教学进度吗？`)) return
  modules.value.forEach(item => localStorage.removeItem(moduleKey(item.id)))
  localStorage.removeItem(storageKey('last-module'))
  progressRevision.value += 1
}

async function startModule(module: TourModule, startAt = 0) {
  centerOpen.value = false
  currentModule.value = module
  stepIndex.value = Math.max(0, Math.min(startAt, module.steps.length - 1))
  writeProgress(module.id, stepIndex.value, false)
  if (route.path !== module.route) await router.push(module.route)
  await locateTarget()
}

async function resumeLast() { if (resumeModule.value) await startModule(resumeModule.value, savedStep(resumeModule.value.id)) }

async function locateTarget() {
  targetElement.value?.classList.remove('guided-tour-target-active')
  targetFound.value = true
  targetMessage.value = ''
  await prepareStepRoute()
  await nextTick()
  await new Promise(resolve => setTimeout(resolve, 260))
  const selectors = (currentStep.value?.selector || 'main').split(',').map(item => item.trim()).filter(Boolean)
  let element: HTMLElement | null = null
  for (const selector of selectors) {
    try { element = document.querySelector<HTMLElement>(selector) } catch { element = null }
    if (element && element.offsetParent !== null) break
  }
  if (!element || element.offsetParent === null) {
    targetFound.value = false
    targetMessage.value = currentStep.value?.emptyHint || '未在当前页面找到该功能控件。可能是页面数据尚未创建，或该功能暂不可用。'
    element = document.querySelector<HTMLElement>('main') || document.body
  }
  targetElement.value = element
  element.classList.add('guided-tour-target-active')
  element.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' })
  await new Promise(resolve => setTimeout(resolve, 280))
  updateRect()
}

async function prepareStepRoute() {
  const step = currentStep.value
  if (!step) return
  if (step.route && route.path !== step.route) {
    await router.push(step.route)
    await nextTick()
    await new Promise(resolve => setTimeout(resolve, 320))
  }
  if (!step.navigateFromSelector || (step.detailRoutePrefix && route.path.startsWith(step.detailRoutePrefix))) return
  if (currentModule.value && route.path !== currentModule.value.route) {
    await router.push(currentModule.value.route)
    await nextTick()
    await new Promise(resolve => setTimeout(resolve, 420))
  }
  const link = document.querySelector<HTMLAnchorElement>(step.navigateFromSelector)
  const href = link?.getAttribute('href')
  if (href) {
    await router.push(href)
    await nextTick()
    await new Promise(resolve => setTimeout(resolve, 420))
  }
}

function updateRect() { targetRect.value = targetElement.value?.getBoundingClientRect() || null }
async function previousStep() { if (!currentModule.value || stepIndex.value === 0) return; stepIndex.value -= 1; writeProgress(currentModule.value.id, stepIndex.value); await locateTarget() }
async function nextStep() {
  if (!currentModule.value) return
  if (isLastStep.value) {
    writeProgress(currentModule.value.id, 0, true)
    targetElement.value?.classList.remove('guided-tour-target-active')
    currentModule.value = null
    targetRect.value = null
    centerOpen.value = true
    return
  }
  stepIndex.value += 1
  writeProgress(currentModule.value.id, stepIndex.value)
  await locateTarget()
}
function exitTour() { if (currentModule.value) writeProgress(currentModule.value.id, stepIndex.value); targetElement.value?.classList.remove('guided-tour-target-active'); currentModule.value = null; targetRect.value = null }
function keyHandler(event: KeyboardEvent) { if (!running.value) return; if (event.key === 'Escape') exitTour(); if (event.key === 'ArrowRight') void nextStep(); if (event.key === 'ArrowLeft') void previousStep() }

watch(() => route.fullPath, async () => { if (running.value) await locateTarget() })
onMounted(() => { window.addEventListener('resize', updateRect); window.addEventListener('scroll', updateRect, true); window.addEventListener('keydown', keyHandler) })
onBeforeUnmount(() => { targetElement.value?.classList.remove('guided-tour-target-active'); window.removeEventListener('resize', updateRect); window.removeEventListener('scroll', updateRect, true); window.removeEventListener('keydown', keyHandler) })
</script>

<style>
.guided-tour-trigger{position:fixed;right:12px;top:50%;z-index:8800;display:grid;height:44px;width:44px;place-items:center;border:1px solid #bfdbfe;border-radius:50%;background:#16428c;color:#f8fafc;font-size:16px;font-weight:800;box-shadow:0 10px 28px rgba(15,47,99,.22);transform:translateY(-50%);transition:transform .18s ease,background .18s ease}.guided-tour-trigger span{position:absolute;height:1px;width:1px;overflow:hidden;clip:rect(0 0 0 0);white-space:nowrap}.guided-tour-trigger:hover{background:#1d4f9d;transform:translateY(-50%) scale(1.06)}
.guided-tour-center-backdrop{position:fixed;inset:0;z-index:9000;display:flex;align-items:center;justify-content:center;padding:20px;background:rgba(15,23,42,.64)}.guided-tour-center{display:flex;max-height:min(820px,calc(100vh - 40px));width:min(900px,calc(100vw - 32px));flex-direction:column;overflow:hidden;border:1px solid #dbeafe;border-radius:16px;background:#f8fafc;box-shadow:0 24px 70px rgba(15,23,42,.3)}.guided-tour-center>header{display:flex;align-items:flex-start;justify-content:space-between;background:#16428c;padding:22px 24px;color:#f8fafc}.guided-tour-center>header p{font-size:11px;font-weight:900;letter-spacing:.15em;color:#bfdbfe}.guided-tour-center>header h2{margin-top:4px;font-size:24px;font-weight:900}.guided-tour-center>header span{display:block;margin-top:6px;font-size:13px;color:#dbeafe}.guided-tour-center>header button,.guided-tour-tooltip>header button{display:grid;height:34px;width:34px;place-items:center;border-radius:8px;color:inherit}.guided-tour-center>header button:hover,.guided-tour-tooltip>header button:hover{background:rgba(255,255,255,.12)}
.guided-tour-progress-summary{display:grid;grid-template-columns:repeat(3,1fr) auto;gap:1px;border-bottom:1px solid #e2e8f0;background:#e2e8f0}.guided-tour-progress-summary>div{display:flex;align-items:baseline;gap:8px;background:#f8fafc;padding:14px 18px}.guided-tour-progress-summary b{font-size:20px;color:#16428c}.guided-tour-progress-summary span{font-size:11px;color:#64748b}.guided-tour-progress-summary button{background:#eff6ff;padding:0 18px;font-size:12px;font-weight:800;color:#16428c}.guided-tour-progress-summary button i{margin-right:7px}
.guided-tour-module-list{overflow-y:auto;padding:14px}.guided-tour-module-list article{display:grid;grid-template-columns:38px 1fr auto;align-items:center;gap:12px;border-bottom:1px solid #e2e8f0;padding:14px 10px}.guided-tour-module-list article:last-child{border-bottom:0}.module-number{display:grid;height:32px;width:32px;place-items:center;border-radius:50%;background:#e2e8f0;font-size:12px;font-weight:900;color:#475569}.completed .module-number{background:#dcfce7;color:#15803d}.module-copy>div{display:flex;align-items:center;gap:8px}.module-copy i{width:18px;color:#2563eb}.module-copy h3{font-size:14px;font-weight:900;color:#0f172a}.module-copy span{border-radius:999px;background:#f1f5f9;padding:2px 7px;font-size:10px;color:#64748b}.module-copy p{margin-top:4px;font-size:12px;line-height:1.5;color:#64748b}.guided-tour-module-list article>button{border:1px solid #bfdbfe;border-radius:8px;background:#eff6ff;padding:7px 12px;font-size:12px;font-weight:800;color:#1d4ed8}.guided-tour-module-list article>button:hover{background:#dbeafe}.guided-tour-center>footer{display:flex;align-items:center;justify-content:space-between;border-top:1px solid #e2e8f0;padding:12px 20px;font-size:11px;color:#64748b}.guided-tour-center>footer button{font-weight:800;color:#2563eb}
.guided-tour-dim{position:fixed;inset:0;z-index:9100;background:transparent;pointer-events:none}.guided-tour-spotlight{position:fixed;z-index:9101;border:2px solid #60a5fa;border-radius:12px;box-shadow:0 0 0 4px rgba(96,165,250,.2),0 0 0 9999px rgba(15,23,42,.72);pointer-events:none;transition:all .2s cubic-bezier(.16,1,.3,1)}.guided-tour-target-active{position:relative}.guided-tour-tooltip{position:fixed;z-index:9200;overflow:hidden;border:1px solid #bfdbfe;border-radius:14px;background:#f8fafc;box-shadow:0 22px 60px rgba(15,23,42,.34)}.guided-tour-tooltip>header{display:flex;align-items:center;justify-content:space-between;background:#16428c;padding:12px 14px;color:#f8fafc}.guided-tour-tooltip>header>div{display:flex;align-items:center;gap:10px}.guided-tour-tooltip>header span{font-size:12px;font-weight:800}.guided-tour-tooltip>header b{border-radius:999px;background:rgba(255,255,255,.14);padding:3px 8px;font-size:10px}.guided-tour-step-body{padding:18px}.guided-tour-step-body h2{font-size:19px;font-weight:900;color:#0f172a}.guided-tour-step-body dl{margin-top:14px;display:grid;gap:10px}.guided-tour-step-body dl>div{display:grid;grid-template-columns:72px 1fr;gap:10px;border-radius:9px;background:#f1f5f9;padding:10px}.guided-tour-step-body dt{font-size:11px;font-weight:900;color:#16428c}.guided-tour-step-body dd{font-size:12px;line-height:1.65;color:#475569}.guided-tour-step-body .caution{background:#fff7ed}.guided-tour-step-body .caution dt{color:#c2410c}.guided-tour-step-track{height:3px;background:#e2e8f0}.guided-tour-step-track span{display:block;height:100%;background:#2563eb;transition:width .2s ease}.guided-tour-tooltip>footer{display:flex;align-items:center;justify-content:space-between;padding:12px 14px}.guided-tour-tooltip>footer button{display:flex;align-items:center;gap:7px;border-radius:8px;padding:8px 11px;font-size:12px;font-weight:800}.guided-tour-tooltip>footer .quiet{border:1px solid #cbd5e1;color:#475569}.guided-tour-tooltip>footer .quiet:disabled{cursor:not-allowed;opacity:.4}.guided-tour-tooltip>footer .text{color:#64748b}.guided-tour-tooltip>footer .primary{background:#16428c;color:#f8fafc}
.guided-tour-target-message{display:flex;gap:10px;margin-top:12px;border:1px solid #fed7aa;border-radius:9px;background:#fff7ed;padding:10px;color:#9a3412}.guided-tour-target-message>i{margin-top:2px}.guided-tour-target-message>div{display:grid;gap:3px}.guided-tour-target-message b{font-size:12px}.guided-tour-target-message span{font-size:11px;line-height:1.55;color:#7c2d12}
@media(max-width:640px){.guided-tour-trigger{right:8px;height:40px;width:40px}.guided-tour-progress-summary{grid-template-columns:repeat(3,1fr)}.guided-tour-progress-summary button{grid-column:1/-1;padding:12px}.guided-tour-module-list article{grid-template-columns:34px 1fr}.guided-tour-module-list article>button{grid-column:2;justify-self:start}.guided-tour-center>footer{align-items:flex-start;gap:8px}.guided-tour-step-body dl>div{grid-template-columns:1fr;gap:4px}.guided-tour-tooltip{max-height:calc(100vh - 24px);overflow-y:auto}}
</style>
