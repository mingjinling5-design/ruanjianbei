<template>
  <section class="knowledge-graph-panel" :class="{ 'graph-fullscreen': fullscreen }">
    <header class="graph-header">
      <div><div class="graph-eyebrow">RELATION MAP</div><h2 class="graph-title">关联知识图谱</h2></div>
      <div class="graph-actions">
        <button type="button" title="重新加载" aria-label="重新加载图谱" @click="loadGraph"><i class="fa-solid fa-rotate-right" :class="{ 'fa-spin': state === 'loading' }"></i></button>
        <button type="button" title="重置视图" aria-label="重置图谱视图" @click="resetGraph"><i class="fa-solid fa-arrows-to-circle"></i></button>
        <button type="button" :title="fullscreen ? '退出全屏' : '展开图谱'" :aria-label="fullscreen ? '退出全屏' : '展开图谱'" @click="fullscreen = !fullscreen"><i class="fa-solid" :class="fullscreen ? 'fa-compress' : 'fa-expand'"></i></button>
      </div>
    </header>
    <div class="graph-toolbar">
      <label class="graph-search"><i class="fa-solid fa-magnifying-glass"></i><input v-model="searchTerm" type="search" placeholder="查找实体或文档" aria-label="查找实体或文档"></label>
      <span class="graph-stat">{{ visibleNodeCount }} 节点 · {{ visibleEdgeCount }} 关系</span>
    </div>
    <div class="graph-stage">
      <div ref="graphRef" class="graph-canvas"></div>
      <div v-if="state !== 'ready'" class="graph-state" role="status">
        <template v-if="state === 'loading'"><i class="fa-solid fa-spinner fa-spin mr-2"></i>正在加载关系图谱…</template>
        <template v-else-if="state === 'error'"><i class="fa-solid fa-triangle-exclamation mr-2"></i>{{ message }}<button type="button" class="graph-retry" @click="loadGraph">重试</button></template>
        <template v-else>{{ message }}</template>
      </div>
      <div class="graph-hint"><i class="fa-solid fa-hand-pointer mr-1"></i>拖拽节点 · 滚轮缩放 · 点击查看关联</div>
    </div>
    <div class="graph-legend">
      <button v-for="item in typeItems" :key="item.type" type="button" class="legend-item" :class="{ muted: !visibleTypes.has(item.type) }" @click="toggleType(item.type)"><span class="legend-dot" :style="{ backgroundColor: item.color }"></span>{{ item.label }}</button>
    </div>
    <aside v-if="selectedNode" class="graph-inspector">
      <div class="inspector-icon" :style="{ backgroundColor: selectedNode.color }"><i class="fa-solid fa-share-nodes"></i></div>
      <div class="min-w-0 flex-1"><div class="inspector-type">{{ selectedNode.typeLabel }} · {{ selectedNode.degree }} 条关系</div><div class="inspector-name">{{ selectedNode.name }}</div></div>
      <button v-if="selectedNode.documentId" type="button" class="inspector-open" @click="openSelected">查看<br>知识</button>
    </aside>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { echarts, type ECharts } from '@/charts/echarts'
import type { ECElementEvent } from 'echarts/core'
import { api } from '@/api/modules'

type DataRow = Record<string, unknown>
type GraphNode = { id: string; name: string; type: string; typeLabel: string; documentId: string; degree: number; color: string }
type PreviewRef = { documentId: string; chunkId?: string; pageNo?: string; title: string }
const emit = defineEmits<{ preview: [result: PreviewRef] }>()
const typeItems = [
  { type: 'DOCUMENT', label: '文档', color: '#94a3b8' },
  { type: 'DEVICE', label: '设备', color: '#60a5fa' },
  { type: 'FAULT', label: '故障', color: '#f87171' },
  { type: 'COMPONENT', label: '部件', color: '#fbbf24' },
  { type: 'ACTION', label: '动作', color: '#34d399' }
]
const graphRef = ref<HTMLElement | null>(null)
const state = ref<'loading' | 'ready' | 'empty' | 'error'>('loading')
const message = ref('')
const searchTerm = ref('')
const fullscreen = ref(false)
const nodes = ref<DataRow[]>([])
const edges = ref<DataRow[]>([])
const selectedNode = ref<GraphNode | null>(null)
const visibleTypes = ref(new Set(typeItems.map((item) => item.type)))
let chart: ECharts | null = null
let resizeObserver: ResizeObserver | null = null

function rowText(row: DataRow | null | undefined, keys: string[], fallback = '') { if (!row) return fallback; for (const key of keys) { const value = row[key]; if (value !== undefined && value !== null && String(value).trim()) return String(value) } return fallback }
function typeLabel(type: string) { return typeItems.find((item) => item.type === type)?.label || '实体' }
function typeColor(type: string) { return typeItems.find((item) => item.type === type)?.color || '#a78bfa' }
function normalizedNodes(): GraphNode[] {
  const degree = new Map<string, number>()
  for (const edge of edges.value) { const source = String(edge.source ?? ''); const target = String(edge.target ?? ''); degree.set(source, (degree.get(source) || 0) + 1); degree.set(target, (degree.get(target) || 0) + 1) }
  return nodes.value.map((node) => { const id = String(node.id ?? ''); const type = rowText(node, ['type', 'entityType'], 'ENTITY').toUpperCase(); return { id, name: rowText(node, ['name', 'normalizedName', 'label'], '未命名实体'), type, typeLabel: typeLabel(type), documentId: rowText(node, ['documentId', 'document_id'], ''), degree: degree.get(id) || 0, color: typeColor(type) } }).filter((node) => node.id)
}
const filteredNodes = computed(() => { const query = searchTerm.value.trim().toLowerCase(); return normalizedNodes().filter((node) => visibleTypes.value.has(node.type) && (!query || `${node.name} ${node.typeLabel}`.toLowerCase().includes(query))) })
const visibleNodeCount = computed(() => filteredNodes.value.length)
const visibleEdgeCount = computed(() => { const ids = new Set(filteredNodes.value.map((node) => node.id)); return edges.value.filter((edge) => ids.has(String(edge.source ?? '')) && ids.has(String(edge.target ?? ''))).length })
function escapeHtml(value: unknown) { return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char] as string) }
function renderGraph() {
  if (!graphRef.value || state.value !== 'ready') return
  chart = chart || echarts.init(graphRef.value)
  const visible = filteredNodes.value
  const ids = new Set(visible.map((node) => node.id))
  const visibleEdges = edges.value.filter((edge) => ids.has(String(edge.source ?? '')) && ids.has(String(edge.target ?? '')))
  chart.setOption({
    backgroundColor: 'transparent', animationDuration: 350, animationDurationUpdate: 450,
    tooltip: { trigger: 'item', confine: true, backgroundColor: 'rgba(255,255,255,.98)', borderColor: '#dbeafe', borderWidth: 1, textStyle: { color: '#334155', fontSize: 11 }, formatter: (params: { dataType?: string; data?: { name?: string; typeLabel?: string; degree?: number } }) => params?.dataType === 'node' && params.data ? `<div style="line-height:1.8"><strong style="color:#1e3a8a">${escapeHtml(params.data.name)}</strong><br/>类型：${escapeHtml(params.data.typeLabel)}<br/>关系：${Number(params.data.degree || 0)} 条</div>` : '' },
    series: [{ type: 'graph', layout: 'force', roam: true, draggable: true, focusNodeAdjacency: true, force: { repulsion: 155, edgeLength: [65, 145], gravity: 0.08, friction: 0.22 }, data: visible.map((node) => ({ ...node, symbolSize: Math.min(31, 13 + Math.min(14, node.degree * 1.7)), itemStyle: { color: node.color, borderColor: '#ffffff', borderWidth: 1.5 }, label: { show: false } })), links: visibleEdges.map((edge) => ({ source: String(edge.source ?? ''), target: String(edge.target ?? ''), value: rowText(edge, ['predicate', 'relation', 'label'], '') })), label: { show: false, position: 'right', distance: 7, color: '#334155', fontSize: 10 }, lineStyle: { color: '#94a3b8', width: 1, opacity: .52, curveness: .08 }, emphasis: { focus: 'adjacency', itemStyle: { borderColor: '#2563eb', borderWidth: 2.5, shadowBlur: 12, shadowColor: 'rgba(37,99,235,.35)' }, lineStyle: { color: '#60a5fa', opacity: .95, width: 1.8 }, label: { show: true, color: '#1e3a8a', fontWeight: 'bold' } } }]
  }, true)
  chart.off('click')
  chart.on('click', (params: ECElementEvent) => { if (params.dataType === 'node' && params.data) selectedNode.value = params.data as GraphNode })
}
function resetGraph() { searchTerm.value = ''; visibleTypes.value = new Set(typeItems.map((item) => item.type)); selectedNode.value = null; chart?.dispatchAction({ type: 'restore' }); renderGraph() }
function toggleType(type: string) { const next = new Set(visibleTypes.value); if (next.has(type)) { if (next.size === 1) return; next.delete(type) } else next.add(type); visibleTypes.value = next }
function openSelected() { if (selectedNode.value?.documentId) emit('preview', { documentId: selectedNode.value.documentId, title: selectedNode.value.name }) }
async function loadGraph() {
  state.value = 'loading'; message.value = ''
  try {
    const payload = await api.getKnowledgeGraph({ limit: 300 })
    const data = payload && typeof payload === 'object' && 'data' in payload ? (payload as DataRow).data : payload
    const row = data && typeof data === 'object' ? data as DataRow : {}
    nodes.value = Array.isArray(row.nodes) ? row.nodes as DataRow[] : []
    edges.value = Array.isArray(row.edges) ? row.edges as DataRow[] : []
    if (!nodes.value.length) { state.value = 'empty'; message.value = '暂无可展示的知识关系，请先审核并解析知识文档。'; return }
    state.value = 'ready'; await nextTick(); renderGraph()
  } catch (reason) { state.value = 'error'; message.value = reason instanceof Error ? reason.message : '知识图谱加载失败，请稍后重试。' }
}
watch([searchTerm, visibleTypes], () => renderGraph())
watch(fullscreen, async () => { await nextTick(); chart?.resize() })
onMounted(() => { void loadGraph(); if (graphRef.value && typeof ResizeObserver !== 'undefined') { resizeObserver = new ResizeObserver(() => chart?.resize()); resizeObserver.observe(graphRef.value) } })
onBeforeUnmount(() => { resizeObserver?.disconnect(); chart?.dispose(); chart = null })
</script>

<style scoped>
.knowledge-graph-panel { position: relative; display: flex; min-height: 0; height: 100%; flex-direction: column; overflow: hidden; border: 1px solid #e2e8f0; border-radius: 16px; background: #ffffff; color: #1e293b; box-shadow: 0 12px 30px rgba(15,23,42,.08); }
.graph-fullscreen { position: fixed; inset: 22px; z-index: 1100; box-shadow: 0 30px 90px rgba(15,23,42,.45); }
.graph-header { display: flex; align-items: center; justify-content: space-between; padding: 15px 16px 10px; }
.graph-eyebrow { color: #64748b; font-size: 9px; font-weight: 800; letter-spacing: .18em; }.graph-title { margin-top: 3px; color: #1f2937; font-size: 15px; font-weight: 800; }.graph-actions { display: flex; gap: 4px; }.graph-actions button { width: 28px; height: 28px; border-radius: 7px; color: #94a3b8; }.graph-actions button:hover { background: #eff6ff; color: #2563eb; }
.graph-toolbar { display: flex; align-items: center; gap: 9px; padding: 0 14px 11px; }.graph-search { display: flex; min-width: 0; flex: 1; align-items: center; gap: 7px; border: 1px solid #e2e8f0; border-radius: 8px; background: #f8fafc; padding: 7px 9px; color: #94a3b8; }.graph-search input { min-width: 0; flex: 1; border: 0; outline: 0; background: transparent; color: #334155; font-size: 11px; }.graph-search input::placeholder { color: #94a3b8; }.graph-stat { flex: none; color: #94a3b8; font-size: 10px; white-space: nowrap; }
.graph-stage { position: relative; min-height: 260px; flex: 1; overflow: hidden; background-color: #fbfdff; background-image: radial-gradient(#dbeafe 1px, transparent 1px); background-size: 19px 19px; }.graph-canvas { position: absolute; inset: 0; }.graph-state { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; padding: 20px; background: rgba(255,255,255,.9); color: #64748b; font-size: 11px; text-align: center; }.graph-retry { margin-left: 8px; border-radius: 7px; background: #2563eb; padding: 5px 9px; color: #fff; font-size: 10px; }.graph-hint { position: absolute; right: 10px; bottom: 9px; border: 1px solid #e2e8f0; border-radius: 6px; background: rgba(255,255,255,.9); padding: 5px 7px; color: #94a3b8; font-size: 9px; }
.graph-legend { display: flex; flex-wrap: wrap; gap: 7px 11px; border-top: 1px solid #e2e8f0; padding: 10px 14px 12px; }.legend-item { display: inline-flex; align-items: center; gap: 5px; color: #64748b; font-size: 10px; }.legend-item:hover { color: #2563eb; }.legend-item.muted { opacity: .34; }.legend-dot { width: 7px; height: 7px; border-radius: 999px; box-shadow: 0 0 8px currentColor; }
.graph-inspector { display: flex; align-items: center; gap: 10px; border-top: 1px solid #e2e8f0; background: #f8fafc; padding: 10px 14px; }.inspector-icon { display: flex; width: 30px; height: 30px; flex: none; align-items: center; justify-content: center; border-radius: 9px; color: #fff; font-size: 12px; }.inspector-type { color: #94a3b8; font-size: 9px; }.inspector-name { overflow: hidden; margin-top: 2px; color: #1f2937; font-size: 12px; font-weight: 700; text-overflow: ellipsis; white-space: nowrap; }.inspector-open { border-radius: 7px; background: #2563eb; padding: 5px 8px; color: #fff; font-size: 10px; line-height: 1.25; }
@media (max-width: 640px) { .graph-fullscreen { inset: 8px; } .graph-stat { display: none; } }
</style>
