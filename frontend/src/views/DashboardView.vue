<template>
  <section class="page-section dashboard-page">
    <div class="overview-strip">
      <article v-for="stat in dashboardStats" :key="stat.label" class="stat-card">
        <span>{{ stat.label }}</span>
        <strong>{{ stat.value }}</strong>
        <em>{{ stat.trend }}</em>
      </article>
    </div>

    <div class="dashboard-grid">
      <section class="data-panel command-panel">
        <div class="panel-title">
          <div>
            <div class="section-label">COMMAND CENTER</div>
            <h2>检修运行态势</h2>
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
            <h2>待处理事项</h2>
          </div>
          <el-button link type="primary">查看全部</el-button>
        </div>
        <div class="todo-list">
          <div v-for="todo in todos" :key="todo.title" class="todo-item">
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
        <div class="section-label">ASSETS</div>
        <h3>关键设备健康度</h3>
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
        <div class="section-label">RISKS</div>
        <h3>风险提示</h3>
        <div v-for="risk in risks" :key="risk.title" class="risk-row" :class="risk.level">
          <span>{{ risk.levelText }}</span>
          <strong>{{ risk.title }}</strong>
          <p>{{ risk.desc }}</p>
        </div>
      </section>

      <section class="data-panel compliance-panel">
        <div class="section-label">COMPLIANCE</div>
        <h3>合规闭环</h3>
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
import { dashboardStats, todos } from '@/mock/data'

const days = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const bars = [42, 58, 36, 72, 66, 84, 61]
const assets = [
  { name: 'DX-2025 控制柜', site: '一车间 / 3 号线', health: 86 },
  { name: 'GX-420 高压泵站', site: '动力站 / 北区', health: 73 },
  { name: 'LS-800 传感模块', site: '仓储区 / 冷链', health: 92 }
]
const risks = [
  { level: 'high', levelText: '高', title: '温升异常连续出现', desc: 'DX-2025 近 24 小时出现 3 次 E03 报警。' },
  { level: 'mid', levelText: '中', title: '手册版本待确认', desc: '2 份维护手册需审核后才能进入知识库。' }
]
</script>

<style scoped>
.dashboard-page {
  display: grid;
  gap: 16px;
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
  background: var(--soe-surface);
  border: 1px solid var(--soe-line);
  border-left: 3px solid var(--soe-primary);
  border-radius: 6px;
  box-shadow: var(--soe-shadow);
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
  background: var(--soe-surface-muted);
  border: 1px solid var(--soe-line);
  border-radius: 6px;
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
  background: rgba(15, 76, 129, 0.06);
  border-radius: 4px;
}

.bar {
  width: 100%;
  min-height: 18px;
  background: linear-gradient(180deg, #2b6f9f, var(--soe-primary));
  border-radius: 4px 4px 0 0;
}

.summary-row {
  margin-top: 12px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  border: 1px solid var(--soe-line);
  border-radius: 6px;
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
  border-radius: 6px;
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
  border-radius: 6px;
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
  background: var(--soe-surface-muted);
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
  background: var(--soe-primary-soft);
  border-radius: 6px;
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
