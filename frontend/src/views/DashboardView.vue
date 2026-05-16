<template>
  <section class="page-section dashboard-page">
    <section class="data-panel role-hero">
      <div>
        <div class="section-label">{{ roleProfile.kicker }}</div>
        <h2>{{ roleProfile.title }}</h2>
        <p>{{ roleProfile.desc }}</p>
      </div>
      <div class="role-actions">
        <el-button
          v-for="action in roleProfile.actions"
          :key="action.path"
          :type="action.primary ? 'primary' : 'default'"
          @click="router.push(action.path)"
        >
          {{ action.label }}
        </el-button>
      </div>
    </section>

    <div class="overview-strip">
      <article v-for="stat in roleProfile.stats" :key="stat.label" class="stat-card">
        <span>{{ stat.label }}</span>
        <strong>{{ stat.value }}</strong>
        <em>{{ stat.trend }}</em>
      </article>
    </div>

    <div class="dashboard-grid">
      <section class="data-panel command-panel">
        <div class="panel-title">
          <div>
            <div class="section-label">{{ roleProfile.trendKicker }}</div>
            <h2>{{ roleProfile.trendTitle }}</h2>
          </div>
          <el-tag type="success" effect="plain">实时同步</el-tag>
        </div>
        <div class="trend-board">
          <div class="trend-axis">
            <span v-for="day in days" :key="day">{{ day }}</span>
          </div>
          <div class="bar-row">
            <div v-for="(bar, index) in bars" :key="index" class="bar-wrap">
              <div class="bar" :style="{ height: bar + '%' }" />
            </div>
          </div>
        </div>
        <div class="summary-row">
          <div>
            <span>本周闭环率</span>
            <strong>94.2%</strong>
          </div>
          <div>
            <span>平均响应</span>
            <strong>18 分钟</strong>
          </div>
          <div>
            <span>高风险设备</span>
            <strong>7 台</strong>
          </div>
        </div>
      </section>

      <section class="data-panel todo-panel">
        <div class="panel-title">
          <div>
            <div class="section-label">QUEUE</div>
            <h2>{{ roleProfile.queueTitle }}</h2>
          </div>
          <el-button link type="primary">查看全部</el-button>
        </div>
        <div class="todo-list">
          <div v-for="todo in roleProfile.todos" :key="todo.title" class="todo-item">
            <el-tag :type="todo.type" size="small" effect="plain">{{ todo.status }}</el-tag>
            <div>
              <strong>{{ todo.title }}</strong>
              <span>提交时间：{{ todo.time }}</span>
            </div>
          </div>
        </div>
      </section>
    </div>

    <div class="three-column">
      <section class="data-panel asset-panel">
        <div class="section-label">{{ roleProfile.bottomPanels[0].kicker }}</div>
        <h3>{{ roleProfile.bottomPanels[0].title }}</h3>
        <div v-for="asset in assets" :key="asset.name" class="asset-row">
          <div>
            <strong>{{ asset.name }}</strong>
            <span>{{ asset.site }}</span>
          </div>
          <el-progress :percentage="asset.health" :stroke-width="8" :show-text="false" />
          <em>{{ asset.health }}%</em>
        </div>
      </section>

      <section class="data-panel risk-panel">
        <div class="section-label">{{ roleProfile.bottomPanels[1].kicker }}</div>
        <h3>{{ roleProfile.bottomPanels[1].title }}</h3>
        <div v-for="risk in risks" :key="risk.title" class="risk-row" :class="risk.level">
          <span>{{ risk.levelText }}</span>
          <strong>{{ risk.title }}</strong>
          <p>{{ risk.desc }}</p>
        </div>
      </section>

      <section class="data-panel compliance-panel">
        <div class="section-label">{{ roleProfile.bottomPanels[2].kicker }}</div>
        <h3>{{ roleProfile.bottomPanels[2].title }}</h3>
        <div class="compliance-meter">
          <strong>96</strong>
          <span>流程留痕评分</span>
        </div>
        <div class="check-list">
          <span>作业前安全确认</span>
          <span>审核节点完整</span>
          <span>案例入库可追溯</span>
        </div>
      </section>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '@/api/modules'
import { useAuthStore } from '@/stores/auth'
import type { DashboardData } from '@/types'
import type { Role } from '@/types'

const router = useRouter()
const auth = useAuthStore()
const dashboardStats = ref<DashboardData['stats']>([])
const todos = ref<DashboardData['todos']>([])
const days = ref<string[]>([])
const bars = ref<number[]>([])
const assets = ref<DashboardData['assets']>([])
const risks = ref<DashboardData['risks']>([])

const roleProfiles = {
  worker: {
    kicker: 'FIELD WORK',
    title: '维修人员工作台',
    desc: '聚焦现场检修处置、资料查询、流程执行和案例提交，减少与审核、系统配置无关的信息干扰。',
    actions: [
      { label: '发起维修对话', path: '/user/chat', primary: true },
      { label: '查看我的工单', path: '/user/orders' },
      { label: '提交案例', path: '/user/case-upload' }
    ],
    stats: [
      { label: '今日待处理', value: '7', trend: '2 项高优先级' },
      { label: '已完成工单', value: '18', trend: '本周累计' },
      { label: '我的案例', value: '12', trend: '3 条待审核' },
      { label: '资料命中', value: '91%', trend: '近 30 天' }
    ],
    todos: [
      { title: 'DX-2025 控制柜温升异常待复核', status: '待处理', type: 'warning', time: '09:20' },
      { title: 'GX-420 泵站巡检记录待归档', status: '待归档', type: 'info', time: '10:10' },
      { title: 'E03 处理案例需补充现场照片', status: '需补充', type: 'danger', time: '昨天' }
    ],
    trendKicker: 'MY WORKLOAD',
    trendTitle: '个人检修处置趋势',
    queueTitle: '我的待办',
    bottomPanels: [
      { kicker: 'EQUIPMENT', title: '负责设备健康度' },
      { kicker: 'RISKS', title: '现场风险提示' },
      { kicker: 'TRACE', title: '作业留痕' }
    ]
  },
  auditor: {
    kicker: 'REVIEW CENTER',
    title: '审核员工作台',
    desc: '聚焦资料入库、案例复核、回答修正和流程合规，突出待审队列与审核质量。',
    actions: [
      { label: '查看工单队列', path: '/user/orders', primary: true },
      { label: '复核回答修正', path: '/user/feedback' },
      { label: '检索知识资料', path: '/user/multimodal' }
    ],
    stats: [
      { label: '待审核', value: '24', trend: '文档 8 / 案例 13 / 修正 3' },
      { label: '今日通过', value: '16', trend: '平均处理 18 分钟' },
      { label: '驳回率', value: '7%', trend: '资料缺项为主' },
      { label: '知识库覆盖', value: '86%', trend: '核心设备型号' }
    ],
    todos: [
      { title: 'DX-2025 控制柜手册待审核', status: '文档', type: 'warning', time: '09:20' },
      { title: 'E03 报警修正答案待复核', status: '修正', type: 'danger', time: '10:40' },
      { title: 'GX-420 高压泵站渗漏案例待入库', status: '案例', type: 'info', time: '昨天' }
    ],
    trendKicker: 'REVIEW TREND',
    trendTitle: '审核处理趋势',
    queueTitle: '审核队列',
    bottomPanels: [
      { kicker: 'COVERAGE', title: '资料覆盖情况' },
      { kicker: 'QUALITY', title: '审核风险提示' },
      { kicker: 'COMPLIANCE', title: '合规闭环' }
    ]
  },
  admin: {
    kicker: 'ADMINISTRATION',
    title: '管理员工作台',
    desc: '聚焦人员权限、设备台账、知识库容量和系统运行状态，提供面向平台管理的总览。',
    actions: [
      { label: '用户设备管理', path: '/admin/management', primary: true },
      { label: '工单监管', path: '/admin/orders' },
      { label: '审核管理', path: '/admin/audit' }
    ],
    stats: [
      { label: '系统用户', value: '126', trend: '3 类角色' },
      { label: '设备台账', value: '482', trend: '本月新增 19' },
      { label: '知识文档', value: '1,286', trend: '向量化完成 94%' },
      { label: '待配置项', value: '5', trend: '含接口与权限' }
    ],
    todos: [
      { title: '新增审核员账号待启用', status: '权限', type: 'warning', time: '09:00' },
      { title: 'LS-800 设备型号信息待补齐', status: '台账', type: 'info', time: '昨天' },
      { title: '知识库解析任务需确认容量', status: '配置', type: 'danger', time: '周一' }
    ],
    trendKicker: 'SYSTEM TREND',
    trendTitle: '平台运行趋势',
    queueTitle: '管理事项',
    bottomPanels: [
      { kicker: 'ASSETS', title: '设备台账健康度' },
      { kicker: 'RISKS', title: '平台风险提示' },
      { kicker: 'GOVERNANCE', title: '治理闭环' }
    ]
  }
} satisfies Record<Role, {
  kicker: string
  title: string
  desc: string
  actions: Array<{ label: string; path: string; primary?: boolean }>
  stats: DashboardData['stats']
  todos: DashboardData['todos']
  trendKicker: string
  trendTitle: string
  queueTitle: string
  bottomPanels: Array<{ kicker: string; title: string }>
}>

const roleProfile = computed(() => roleProfiles[auth.role])

onMounted(async () => {
  const data = await api.getDashboard()
  dashboardStats.value = data.stats
  todos.value = data.todos
  days.value = data.days
  bars.value = data.bars
  assets.value = data.assets
  risks.value = data.risks
})
</script>

<style scoped>
.dashboard-page {
  display: grid;
  gap: 16px;
}

.role-hero {
  padding: 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  background:
    linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
    linear-gradient(135deg, rgba(24, 39, 52, 0.98), rgba(16, 24, 33, 0.94));
  background-size: 32px 32px, auto;
}

.role-hero h2 {
  margin: 6px 0 8px;
  font-size: 26px;
  color: var(--soe-ink);
}

.role-hero p {
  max-width: 760px;
  margin: 0;
  color: var(--soe-ink-muted);
  line-height: 1.7;
}

.role-actions {
  min-width: 280px;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  flex-wrap: wrap;
}

.overview-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat-card {
  min-height: 112px;
  padding: 16px;
  display: grid;
  align-content: space-between;
  gap: 8px;
  background:
    linear-gradient(180deg, rgba(23, 34, 45, 0.94), rgba(16, 24, 33, 0.9)),
    var(--soe-surface);
  border: 1px solid var(--soe-line);
  border-left: 3px solid var(--soe-accent);
  border-radius: 8px;
  box-shadow: var(--soe-ring);
  transition: transform 0.18s ease, border-color 0.18s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  border-color: rgba(69, 220, 180, 0.32);
}

.stat-card span,
.stat-card em {
  color: var(--soe-ink-muted);
  font-style: normal;
  font-size: 13px;
}

.stat-card strong {
  font-size: 30px;
  color: var(--soe-ink);
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(320px, 0.8fr);
  gap: 16px;
}

.data-panel {
  padding: 16px;
}

.panel-title {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: start;
  margin-bottom: 16px;
}

.panel-title h2,
.data-panel h3 {
  margin: 4px 0 0;
  font-size: 18px;
}

.trend-board {
  display: grid;
  grid-template-columns: 54px 1fr;
  gap: 12px;
  min-height: 260px;
  padding: 14px;
  background:
    linear-gradient(rgba(255, 255, 255, 0.045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.03) 1px, transparent 1px),
    var(--soe-surface-muted);
  background-size: 28px 28px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
}

.trend-axis {
  display: grid;
  align-content: space-between;
  color: var(--soe-ink-soft);
  font-size: 12px;
}

.bar-row {
  display: grid;
  grid-template-columns: repeat(7, minmax(24px, 1fr));
  align-items: end;
  gap: 10px;
}

.bar-wrap {
  height: 220px;
  display: flex;
  align-items: end;
  background: rgba(255, 255, 255, 0.08);
  border-radius: 6px;
  overflow: hidden;
}

.bar {
  width: 100%;
  min-height: 18px;
  background: linear-gradient(180deg, var(--soe-accent), var(--soe-primary));
  border-radius: 6px 6px 0 0;
  box-shadow: 0 -10px 24px rgba(69, 220, 180, 0.16);
}

.summary-row {
  margin-top: 12px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.045);
}

.summary-row div {
  padding: 12px;
  display: grid;
  gap: 4px;
  border-right: 1px solid var(--soe-line);
}

.summary-row div:last-child {
  border-right: 0;
}

.summary-row span,
.asset-row span,
.todo-item span {
  color: var(--soe-ink-muted);
  font-size: 12px;
}

.summary-row strong {
  font-size: 18px;
}

.todo-list {
  display: grid;
  gap: 10px;
}

.todo-item {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 12px;
  align-items: start;
  padding: 12px;
  border: 1px solid var(--soe-line);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.045);
}

.todo-item div {
  display: grid;
  gap: 4px;
}

.asset-row {
  display: grid;
  grid-template-columns: minmax(140px, 1fr) 110px auto;
  gap: 10px;
  align-items: center;
  padding: 12px 0;
  border-bottom: 1px solid var(--soe-line);
}

.asset-row:last-child {
  border-bottom: 0;
}

.asset-row div {
  display: grid;
  gap: 4px;
}

.asset-row em {
  color: var(--soe-ink-muted);
  font-style: normal;
  font-size: 12px;
}

.risk-row {
  margin-top: 12px;
  padding: 12px;
  border: 1px solid var(--soe-line);
  border-left-width: 3px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.045);
}

.risk-row.high {
  border-left-color: var(--soe-danger);
}

.risk-row.mid {
  border-left-color: var(--soe-warning);
}

.risk-row span {
  display: inline-grid;
  place-items: center;
  width: 22px;
  height: 22px;
  margin-right: 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
  font-size: 12px;
  font-weight: 800;
}

.risk-row p {
  margin: 8px 0 0;
  color: var(--soe-ink-muted);
  line-height: 1.6;
}

.compliance-meter {
  margin: 14px 0;
  padding: 16px;
  display: grid;
  place-items: center;
  border: 1px solid var(--soe-line);
  background:
    radial-gradient(circle at 50% 0%, rgba(69, 220, 180, 0.18), transparent 58%),
    var(--soe-primary-soft);
  border-radius: 8px;
}

.compliance-meter strong {
  font-size: 48px;
  color: var(--soe-primary);
}

.compliance-meter span {
  color: var(--soe-ink-muted);
}

.check-list {
  display: grid;
  gap: 8px;
  color: var(--soe-ink-muted);
}

.check-list span::before {
  content: "";
  display: inline-block;
  width: 7px;
  height: 7px;
  margin-right: 8px;
  border-radius: 999px;
  background: var(--soe-success);
}

@media (max-width: 1180px) {
  .dashboard-grid,
  .overview-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .command-panel {
    grid-column: 1 / -1;
  }
}

@media (max-width: 760px) {
  .role-hero {
    align-items: stretch;
    flex-direction: column;
  }

  .role-actions {
    min-width: 0;
    justify-content: flex-start;
  }

  .dashboard-grid,
  .overview-strip,
  .summary-row {
    grid-template-columns: 1fr;
  }

  .summary-row div {
    border-right: 0;
    border-bottom: 1px solid var(--soe-line);
  }

  .summary-row div:last-child {
    border-bottom: 0;
  }

  .trend-board {
    grid-template-columns: 1fr;
  }

  .trend-axis {
    display: none;
  }

  .asset-row {
    grid-template-columns: 1fr;
  }
}
</style>
