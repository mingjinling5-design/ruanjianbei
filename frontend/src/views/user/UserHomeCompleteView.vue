<template>
  <div class="legacy-static-page h-screen flex flex-col overflow-hidden">
    <nav class="bg-primary text-white h-14 flex items-center justify-between px-6 shrink-0 z-50 shadow-md">
            <div class="flex items-center space-x-3">
                <i class="fa-solid fa-cube text-2xl"></i>
                <span class="text-xl font-bold tracking-wide">智能设备检修系统</span>
            </div>
            <div class="flex space-x-1 text-sm font-medium">
                <a href="/user/home" class="px-4 py-2 bg-white/20 rounded cursor-pointer border-b-2 border-white transition">首页</a>
                <a href="/user/workbench" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">工作台</a>
                <a href="/user/tasks" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">任务中心</a>
                <a href="/user/knowledge" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">AI知识库</a>
                <a href="/user/devices" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">设备台账</a>
            </div>
            <div class="flex items-center space-x-5">
                <div class="relative cursor-pointer hover:text-gray-200">
                    <i class="fa-regular fa-bell text-xl"></i>
                    <span id="nav-alert-count" class="absolute -top-1 -right-1 bg-red-500 text-white text-[10px] min-w-4 h-4 px-1 flex items-center justify-center rounded-full border-2 border-primary">--</span>
                </div>
                <div class="flex items-center space-x-2 cursor-pointer pl-2 border-l border-white/20">
                    <img src="https://api.dicebear.com/7.x/avataaars/svg?seed=Felix" alt="avatar" class="w-8 h-8 rounded-full bg-white">
                    <div class="text-xs flex flex-col">
                        <span class="font-bold text-sm">张工程师</span>
                        <span class="text-white/70">设备管理部 <i class="fa-solid fa-angle-down ml-1"></i></span>
                    </div>
                </div>
            </div>
        </nav>

        <main class="flex-1 overflow-y-auto">
            <div class="p-4 space-y-4 max-w-[1600px] mx-auto">
                
                <div class="hero-bg rounded-2xl shadow-sm h-80 flex items-center px-10 relative">
                    <div class="z-10 w-1/2">
                        <div class="text-blue-600 font-bold bg-blue-100/80 inline-block px-3 py-1 rounded-full text-sm mb-4">
                            <i class="fa-solid fa-robot mr-1"></i> AI赋能设备检修全流程
                        </div>
                        <h1 class="text-4xl font-extrabold text-gray-900 mb-4 tracking-tight">让设备检修更<span class="text-blue-600">智能</span>、更<span class="text-blue-600">高效</span>、更<span class="text-blue-600">规范</span></h1>
                        <p class="text-gray-600 text-base mb-6 leading-relaxed max-w-xl">融合AI辅助诊断、知识沉淀、多模态检索与工单闭环管理，驱动检修业务数字化升级。</p>
                        
                        <div class="flex gap-4">
                            <div class="flex items-center bg-white/60 px-4 py-2 rounded-lg text-sm text-gray-700 font-medium border border-white"><img src="https://img.icons8.com/color/48/artificial-intelligence.png" class="w-5 h-5 mr-2"> AI辅助诊断</div>
                            <div class="flex items-center bg-white/60 px-4 py-2 rounded-lg text-sm text-gray-700 font-medium border border-white"><img src="https://img.icons8.com/color/48/books.png" class="w-5 h-5 mr-2"> 知识沉淀复用</div>
                            <div class="flex items-center bg-white/60 px-4 py-2 rounded-lg text-sm text-gray-700 font-medium border border-white"><img src="https://img.icons8.com/color/48/search--v1.png" class="w-5 h-5 mr-2"> 多模态检索</div>
                            <div class="flex items-center bg-white/60 px-4 py-2 rounded-lg text-sm text-gray-700 font-medium border border-white"><img src="https://img.icons8.com/color/48/refresh--v1.png" class="w-5 h-5 mr-2"> 工单闭环管理</div>
                        </div>
                    </div>

                    <div class="z-10 absolute right-10 top-6 bottom-6 w-[550px] flex flex-col justify-between">
                        
                        <div class="flex gap-4 justify-end">
                            <div class="glass-card rounded-xl p-3 w-48 shadow-lg relative">
                                <div class="text-xs text-gray-500 mb-1">设备健康度</div>
                                <div class="flex items-center justify-center h-20 relative">
                                    <div id="hero-health-ring" class="w-full h-full"></div>
                                    <div class="absolute inset-0 flex flex-col items-center justify-center">
                                        <span class="text-2xl font-bold text-blue-600"><span id="hero-health-score">--</span><span class="text-xs">分</span></span>
                                        <span id="hero-health-basis" class="text-[10px] text-green-500">设备健康均值</span>
                                    </div>
                                </div>
                            </div>
                            <div class="glass-card rounded-xl p-3 w-48 shadow-lg">
                                <div class="text-xs text-gray-500 mb-2">设备预警统计 (台账)</div>
                                <div class="space-y-2">
                                    <div class="flex items-center justify-between text-xs"><span class="flex items-center"><span class="w-2 h-2 rounded-full bg-red-500 mr-2"></span>严重健康低</span> <span id="alert-critical-count" class="font-bold text-gray-700">--</span></div>
                                    <div class="flex items-center justify-between text-xs"><span class="flex items-center"><span class="w-2 h-2 rounded-full bg-orange-500 mr-2"></span>健康待关注</span> <span id="alert-warning-count" class="font-bold text-gray-700">--</span></div>
                                    <div class="flex items-center justify-between text-xs"><span class="flex items-center"><span class="w-2 h-2 rounded-full bg-yellow-500 mr-2"></span>临近保养</span> <span id="alert-maintenance-count" class="font-bold text-gray-700">--</span></div>
                                </div>
                            </div>
                        </div>

                        <div class="glass-card rounded-xl p-4 w-full shadow-lg h-[130px] flex">
                            <div class="w-1/2 border-r border-gray-200/50 pr-2">
                                <div class="text-xs text-gray-500 flex justify-between"><span>工单趋势 (近7天)</span> <span class="text-[10px] flex gap-2"><span class="text-blue-500">● 新增</span><span class="text-green-500">● 完成</span></span></div>
                                <div id="hero-trend-chart" class="w-full h-20"></div>
                            </div>
                            <div class="w-1/2 pl-4">
                                <div class="text-xs text-gray-500 mb-1">工单状态分布</div>
                                <div id="hero-pie-chart" class="w-full h-24 -mt-2"></div>
                            </div>
                        </div>

                    </div>
                </div>

                <div id="dashboard-summary" class="grid grid-cols-6 gap-4">
                    <div class="bg-white rounded-xl shadow-sm p-4 flex flex-col justify-between h-32 border-l-4 border-blue-500">
                        <div class="text-gray-500 text-sm">在线设备数</div>
                        <div class="flex items-end justify-between">
                            <div>
                                <span id="metric-online-devices" class="text-2xl font-bold text-gray-800">--</span> <span class="text-xs text-gray-500">台</span>
                                <div id="metric-online-basis" class="text-xs text-gray-500 mt-1">依据：设备台账</div>
                            </div>
                            <div id="mini-chart-1" class="w-16 h-10"></div>
                        </div>
                    </div>
                    <div class="bg-white rounded-xl shadow-sm p-4 flex flex-col justify-between h-32 border-l-4 border-indigo-500">
                        <div class="text-gray-500 text-sm">待处理工单</div>
                        <div class="flex items-end justify-between">
                            <div>
                                <span id="metric-open-orders" class="text-2xl font-bold text-gray-800">--</span> <span class="text-xs text-gray-500">单</span>
                                <div id="metric-open-basis" class="text-xs text-gray-500 mt-1">依据：未关闭工单</div>
                            </div>
                            <div id="mini-chart-2" class="w-16 h-10"></div>
                        </div>
                    </div>
                    <div class="bg-white rounded-xl shadow-sm p-4 flex flex-col justify-between h-32 border-l-4 border-teal-500 relative">
                        <div class="text-gray-500 text-sm">本月检修任务</div>
                        <div class="flex items-end justify-between">
                            <div>
                                <span id="metric-month-tasks" class="text-2xl font-bold text-gray-800">--</span> <span class="text-xs text-gray-500">项</span>
                                <div class="text-xs text-gray-500 mt-1">完成率 <span id="metric-closure-rate" class="text-teal-500 font-bold">--%</span></div>
                                <div id="metric-month-basis" class="text-[10px] text-gray-400 mt-0.5">依据：本月工单</div>
                            </div>
                            <div id="mini-ring-1" class="w-12 h-12 absolute right-4 bottom-3"></div>
                        </div>
                    </div>
                    <div class="bg-white rounded-xl shadow-sm p-4 flex flex-col justify-between h-32 border-l-4 border-purple-500 relative">
                        <div class="text-gray-500 text-sm">知识条目数</div>
                        <div class="flex items-end justify-between">
                            <div>
                                <span id="metric-knowledge-items" class="text-2xl font-bold text-gray-800">--</span> <span class="text-xs text-gray-500">条</span>
                                <div id="metric-knowledge-basis" class="text-xs text-gray-500 mt-1">依据：知识库条目</div>
                            </div>
                            <i class="fa-solid fa-address-book text-4xl text-purple-100 absolute right-4 bottom-4"></i>
                        </div>
                    </div>
                    <div class="bg-white rounded-xl shadow-sm p-4 flex flex-col justify-between h-32 border-l-4 border-orange-500 relative">
                        <div class="text-gray-500 text-sm">故障处理时长</div>
                        <div class="flex items-end justify-between">
                            <div>
                                <span id="metric-average-hours" class="text-2xl font-bold text-gray-800">--</span> <span class="text-xs text-gray-500">小时</span>
                                <div id="metric-hours-basis" class="text-xs text-gray-500 mt-1">依据：已完成工单</div>
                            </div>
                            <i class="fa-regular fa-clock text-4xl text-orange-100 absolute right-4 bottom-4"></i>
                        </div>
                    </div>
                    <div class="bg-white rounded-xl shadow-sm p-4 flex flex-col justify-between h-32 border-l-4 border-green-500 relative">
                        <div class="text-gray-500 text-sm">巡检完成率</div>
                        <div class="flex items-end justify-between">
                            <div>
                                <span id="metric-inspection-rate" class="text-2xl font-bold text-gray-800">--</span> <span class="text-xs text-gray-500">%</span>
                                <div id="metric-inspection-basis" class="text-xs text-gray-500 mt-1">依据：工单进度均值</div>
                            </div>
                            <div class="w-8 h-8 rounded-full bg-green-500 text-white flex items-center justify-center absolute right-4 bottom-4"><i class="fa-solid fa-check"></i></div>
                        </div>
                    </div>
                </div>

                <div class="grid grid-cols-12 gap-4">
                    
                    <div class="col-span-12 lg:col-span-6 xl:col-span-3 bg-white rounded-xl shadow-sm border border-gray-100 p-4 h-[304px] flex flex-col min-w-0">
                        <div class="flex justify-between items-start gap-3">
                            <div>
                                <h3 class="font-bold text-gray-900 text-base flex items-center">待办事项 <span id="todo-total-count" class="bg-red-500 text-white text-[11px] min-w-5 h-5 px-1.5 rounded-full ml-2 inline-flex items-center justify-center">--</span></h3>
                                <div id="todo-basis" class="text-[11px] text-gray-400 mt-1">依据：工单、设备和知识库数据</div>
                            </div>
                            <a href="/user/tasks#todo" aria-label="查看全部待办事项" class="shrink-0 inline-flex h-7 items-center gap-1 rounded-lg border border-blue-100 bg-blue-50 px-2.5 text-xs font-medium text-blue-600 hover:bg-blue-100">全部 <i class="fa-solid fa-angle-right"></i></a>
                        </div>
                        <ul id="todo-list" class="mt-3 space-y-2 flex-1 overflow-y-auto pr-1">
                        </ul>
                    </div>

                    <div class="col-span-12 lg:col-span-6 xl:col-span-3 bg-white rounded-xl shadow-sm border border-gray-100 p-4 h-[304px] flex flex-col min-w-0">
                        <div class="flex justify-between items-start gap-3">
                            <div>
                                <h3 class="font-bold text-gray-900 text-base">近期工单</h3>
                                <div id="recent-orders-basis" class="text-[11px] text-gray-400 mt-1">依据：最新提交工单</div>
                            </div>
                            <a href="/user/tasks#orders" aria-label="查看更多近期工单" class="shrink-0 inline-flex h-7 items-center gap-1 rounded-lg border border-blue-100 bg-blue-50 px-2.5 text-xs font-medium text-blue-600 hover:bg-blue-100">更多 <i class="fa-solid fa-angle-right"></i></a>
                        </div>
                        <ul id="recent-order-list" class="mt-3 space-y-2 flex-1 overflow-y-auto pr-1">
                        </ul>
                    </div>

                    <div class="col-span-12 lg:col-span-6 xl:col-span-3 bg-white rounded-xl shadow-sm border border-gray-100 p-4 h-[304px] flex flex-col min-w-0">
                        <div class="flex justify-between items-start gap-3">
                            <div>
                                <h3 class="font-bold text-gray-900 text-base">今日重点任务</h3>
                                <div id="today-task-basis" class="text-[11px] text-gray-400 mt-1">依据：未关闭工单优先级</div>
                            </div>
                            <a href="/user/tasks#focus" aria-label="查看更多今日重点任务" class="shrink-0 inline-flex h-7 items-center gap-1 rounded-lg border border-blue-100 bg-blue-50 px-2.5 text-xs font-medium text-blue-600 hover:bg-blue-100">更多 <i class="fa-solid fa-angle-right"></i></a>
                        </div>
                        <div id="today-task-list" class="mt-3 space-y-2 flex-1 overflow-y-auto pr-1">
                        </div>
                    </div>

                    <div class="col-span-12 lg:col-span-6 xl:col-span-3 bg-white rounded-xl shadow-sm border border-gray-100 p-4 h-[304px] flex flex-col min-w-0">
                        <div class="flex justify-between items-start gap-3">
                            <div>
                                <h3 class="font-bold text-gray-900 text-base">设备健康预警</h3>
                                <div id="device-warning-basis" class="text-[11px] text-gray-400 mt-1">依据：健康分和保养周期</div>
                            </div>
                            <a href="/user/tasks#warnings" aria-label="查看更多设备健康预警" class="shrink-0 inline-flex h-7 items-center gap-1 rounded-lg border border-blue-100 bg-blue-50 px-2.5 text-xs font-medium text-blue-600 hover:bg-blue-100">更多 <i class="fa-solid fa-angle-right"></i></a>
                        </div>
                        <ul id="device-warning-list" class="mt-3 space-y-2 flex-1 overflow-y-auto pr-1">
                        </ul>
                    </div>
                </div>

                <div class="pb-6"></div> </div>
        </main>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installLegacyNavigation, runLegacyScripts } from '@/legacy/legacyRuntime'
import legacy_cdn_compat_js from '@/legacy/scripts/cdn-compat.js?raw'
import legacy_chart_data_js from '@/legacy/scripts/chart-data.js?raw'
import legacy_api_interface_js from '@/legacy/scripts/api-interface.js?raw'
import legacy_notification_center_js from '@/legacy/scripts/notification-center.js?raw'
import legacy_interactive_js from '@/legacy/scripts/interactive.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "notification-center.js", source: legacy_notification_center_js },
  { name: "UserHomeCompleteView-inline-4.js", source: "tailwind.config = {\r\n            theme: {\r\n                extend: {\r\n                    colors: {\r\n                        primary: '#16428c', \r\n                        secondary: '#3b82f6', \r\n                        bgGray: '#f0f2f5',\r\n                        darkBlue: '#0b2046',\r\n                    }\r\n                }\r\n            }\r\n        }" },
  { name: "UserHomeCompleteView-inline-5.js", source: "document.addEventListener('DOMContentLoaded', async function() {\r\n            const chartData = window.MaintenanceChartData;\r\n            try {\r\n                await chartData.refresh();\r\n            } catch (error) {\r\n                console.warn('Failed to refresh dashboard data:', error);\r\n            }\r\n            const orderTrend = chartData.orderTrend();\r\n            const statusItems = chartData.statusDistribution();\r\n            const healthScore = chartData.healthScore();\r\n            const closedCount = chartData.workOrders.filter(order => order.closedAt).length;\r\n            const closureRate = chartData.workOrders.length ? Math.round((closedCount / chartData.workOrders.length) * 100) : 0;\r\n            const deviceHealthTrend = chartData.miniRuntimeTrend();\r\n            const latestMonth = chartData.workOrders[0]?.submittedAt?.slice(0, 7) || '';\r\n            const monthOrders = chartData.workOrders.filter(order => order.submittedAt.startsWith(latestMonth));\r\n            const openOrders = chartData.workOrders.filter(order => !order.closedAt);\r\n            const closedOrders = chartData.workOrders.filter(order => order.closedAt && order.hours != null);\r\n            const onlineDevices = chartData.devices.filter(device => String(device.status).includes('运行')).length || chartData.devices.filter(device => Number(device.health) >= 80).length;\r\n            const avgRepairHours = closedOrders.length\r\n                ? Number((closedOrders.reduce((sum, order) => sum + Number(order.hours || 0), 0) / closedOrders.length).toFixed(1))\r\n                : 0;\r\n            const inspectionRate = chartData.workOrders.length\r\n                ? Number((chartData.workOrders.reduce((sum, order) => sum + Number(order.progress || 0), 0) / chartData.workOrders.length).toFixed(1))\r\n                : 0;\r\n            const citationTotal = chartData.knowledgeItems.reduce((sum, item) => sum + Number(item.citations || 0), 0);\r\n            const formatNumber = value => Number(value).toLocaleString('zh-CN');\r\n            const setText = (id, value) => {\r\n                const node = document.getElementById(id);\r\n                if (node) node.textContent = value;\r\n            };\r\n            const escapeHtml = value => String(value ?? '').replace(/[&<>\"']/g, char => ({\r\n                '&': '&amp;',\r\n                '<': '&lt;',\r\n                '>': '&gt;',\r\n                '\"': '&quot;',\r\n                \"'\": '&#39;'\r\n            }[char]));\r\n            const setHtml = (id, value) => {\r\n                const node = document.getElementById(id);\r\n                if (node) node.innerHTML = value;\r\n            };\r\n            const iconColorClass = {\r\n                blue: 'text-blue-500 bg-blue-50',\r\n                indigo: 'text-indigo-500 bg-indigo-50',\r\n                teal: 'text-teal-500 bg-teal-50',\r\n                purple: 'text-purple-500 bg-purple-50'\r\n            };\r\n            const priorityRank = value => /紧急|绱ф/.test(String(value)) ? 3 : /高|楂/.test(String(value)) ? 2 : /中|涓/.test(String(value)) ? 1 : 0;\r\n            const orderStatusView = order => {\r\n                if (order.closedAt) return { label: '已关闭', cls: 'text-green-600 border-green-200 bg-green-50' };\r\n                if (Number(order.progress || 0) >= 90) return { label: '待确认', cls: 'text-cyan-600 border-cyan-200 bg-cyan-50' };\r\n                if (Number(order.progress || 0) >= 40) return { label: '处理中', cls: 'text-blue-600 border-blue-200 bg-blue-50' };\r\n                return { label: '待处理', cls: 'text-red-500 border-red-200 bg-red-50' };\r\n            };\r\n            const criticalDevices = chartData.devices.filter(device => Number(device.health) < 65);\r\n            const warningDevices = chartData.devices.filter(device => Number(device.health) >= 65 && Number(device.health) < 80);\r\n            const maintenanceDueDevices = chartData.devices.filter(device => Number(device.nextMaintenanceDays) <= 15);\r\n            const taskSource = openOrders.length ? openOrders : chartData.workOrders.slice(0, 4);\r\n\r\n            setText('metric-online-devices', formatNumber(onlineDevices));\r\n            setText('metric-online-basis', `依据：设备台账 ${chartData.devices.length} 台，运行中 ${onlineDevices} 台`);\r\n            setText('metric-open-orders', formatNumber(openOrders.length));\r\n            setText('metric-open-basis', `依据：工单池 ${chartData.workOrders.length} 单，未关闭 ${openOrders.length} 单`);\r\n            setText('metric-month-tasks', formatNumber(monthOrders.length));\r\n            setText('metric-closure-rate', `${closureRate}%`);\r\n            setText('metric-month-basis', `依据：${latestMonth} 工单 ${monthOrders.length} 单，已关闭 ${closedCount} 单`);\r\n            setText('metric-knowledge-items', formatNumber(chartData.knowledgeItems.length));\r\n            setText('metric-knowledge-basis', `依据：知识条目 ${chartData.knowledgeItems.length} 条，引用 ${citationTotal} 次`);\r\n            setText('metric-average-hours', String(avgRepairHours));\r\n            setText('metric-hours-basis', `依据：${closedOrders.length} 单已完成工单平均耗时`);\r\n            setText('metric-inspection-rate', String(inspectionRate));\r\n            setText('metric-inspection-basis', `依据：${chartData.workOrders.length} 单工单进度均值`);\r\n            setText('hero-health-score', String(healthScore));\r\n            setText('hero-health-basis', `依据 ${chartData.devices.length} 台`);\r\n            setText('alert-critical-count', String(criticalDevices.length));\r\n            setText('alert-warning-count', String(warningDevices.length));\r\n            setText('alert-maintenance-count', String(maintenanceDueDevices.length));\r\n            setText('nav-alert-count', String(openOrders.length + criticalDevices.length + maintenanceDueDevices.length));\r\n\r\n            const todoItems = [\r\n                { label: '工单待处理', count: openOrders.filter(order => Number(order.progress || 0) < 40).length, icon: 'fa-clipboard-list', color: 'blue', basis: '未关闭且进度 < 40%' },\r\n                { label: '工单处理中', count: openOrders.filter(order => Number(order.progress || 0) >= 40 && Number(order.progress || 0) < 90).length, icon: 'fa-clipboard-check', color: 'indigo', basis: '未关闭且进度 40%-89%' },\r\n                { label: '工单待验收', count: openOrders.filter(order => Number(order.progress || 0) >= 90).length, icon: 'fa-list-check', color: 'teal', basis: '未关闭且进度 >= 90%' },\r\n                { label: '设备健康预警', count: criticalDevices.length + warningDevices.length, icon: 'fa-shield-halved', color: 'purple', basis: '健康分 < 80' }\r\n            ];\r\n            const todoTotal = todoItems.reduce((sum, item) => sum + item.count, 0);\r\n            setText('todo-total-count', String(todoTotal));\r\n            setText('todo-basis', `依据：${openOrders.length} 单未关闭工单，${criticalDevices.length + warningDevices.length} 台预警设备`);\r\n            setHtml('todo-list', todoItems.map(item => `\r\n                <li class=\"group rounded-lg border border-gray-100 bg-gray-50/70 p-3 transition hover:border-blue-100 hover:bg-blue-50/70\" title=\"口径：${escapeHtml(item.basis)}\">\r\n                    <div class=\"flex items-center justify-between gap-3\">\r\n                        <div class=\"flex items-center gap-3 min-w-0\">\r\n                            <span class=\"${iconColorClass[item.color]} h-8 w-8 rounded-lg flex items-center justify-center shrink-0\"><i class=\"fa-solid ${item.icon}\"></i></span>\r\n                            <div class=\"min-w-0\">\r\n                                <div class=\"text-sm font-bold text-gray-800 truncate\">${escapeHtml(item.label)}</div>\r\n                                <div class=\"text-[11px] text-gray-400 truncate\">${escapeHtml(item.basis)}</div>\r\n                            </div>\r\n                        </div>\r\n                        <span class=\"${item.count ? 'bg-red-500 text-white' : 'bg-gray-200 text-gray-500'} text-xs min-w-6 h-6 px-1.5 flex items-center justify-center rounded-full font-bold\">${item.count}</span>\r\n                    </div>\r\n                </li>\r\n            `).join(''));\r\n\r\n            const recentOrders = [...chartData.workOrders].sort((a, b) => String(b.submittedAt).localeCompare(String(a.submittedAt))).slice(0, 5);\r\n            setText('recent-orders-basis', `依据：工单池 ${chartData.workOrders.length} 单，按提交时间倒序`);\r\n            setHtml('recent-order-list', recentOrders.map(order => {\r\n                const status = orderStatusView(order);\r\n                return `\r\n                    <li class=\"rounded-lg border border-gray-100 bg-white px-3 py-2 transition hover:border-blue-100 hover:bg-blue-50/40\">\r\n                        <div class=\"flex items-center justify-between gap-2\">\r\n                            <span class=\"text-[11px] text-gray-400 truncate\">${escapeHtml(order.id)}</span>\r\n                            <span class=\"${status.cls} border px-1.5 py-0.5 rounded text-[10px] shrink-0\">${status.label}</span>\r\n                        </div>\r\n                        <div class=\"mt-1 text-sm font-bold text-gray-800 truncate\">${escapeHtml(order.device)}</div>\r\n                        <div class=\"mt-0.5 text-[11px] text-gray-500 truncate\">${escapeHtml(order.fault || '')}</div>\r\n                    </li>\r\n                `;\r\n            }).join(''));\r\n\r\n            const focusTasks = [...taskSource]\r\n                .sort((a, b) => priorityRank(b.priority) - priorityRank(a.priority) || Number(a.progress || 0) - Number(b.progress || 0))\r\n                .slice(0, 4);\r\n            setText('today-task-basis', `依据：${openOrders.length} 单未关闭工单，按优先级和进度排序`);\r\n            setHtml('today-task-list', focusTasks.map(order => {\r\n                const status = orderStatusView(order);\r\n                const progress = Number(order.progress || 0);\r\n                return `\r\n                    <div class=\"rounded-lg border border-gray-100 bg-white px-3 py-2 transition hover:border-blue-100 hover:bg-blue-50/40\">\r\n                        <div class=\"flex items-center justify-between gap-2\">\r\n                            <div class=\"min-w-0\">\r\n                                <div class=\"flex items-center gap-2\">\r\n                                    <span class=\"text-[11px] font-bold text-gray-500\">${escapeHtml(String(order.submittedAt).slice(11, 16) || '--:--')}</span>\r\n                                    <span class=\"text-sm font-bold text-gray-800 truncate\">${escapeHtml(order.device)}</span>\r\n                                </div>\r\n                                <div class=\"mt-0.5 text-[11px] text-gray-500 truncate\">${escapeHtml(order.team)} · ${escapeHtml(order.fault)}</div>\r\n                            </div>\r\n                            <span class=\"${status.cls} border text-[10px] px-1.5 py-0.5 rounded shrink-0\">${status.label}</span>\r\n                        </div>\r\n                        <div class=\"mt-2 flex items-center gap-2\">\r\n                            <div class=\"h-1.5 flex-1 rounded-full bg-gray-100 overflow-hidden\"><div class=\"h-full rounded-full bg-blue-500\" style=\"width:${Math.min(progress, 100)}%\"></div></div>\r\n                            <span class=\"w-8 text-right text-[10px] font-bold text-gray-400\">${progress}%</span>\r\n                        </div>\r\n                    </div>\r\n                `;\r\n            }).join(''));\r\n\r\n            const warningRows = [...chartData.devices]\r\n                .filter(device => Number(device.health) < 85 || Number(device.nextMaintenanceDays) <= 15)\r\n                .sort((a, b) => Number(a.health) - Number(b.health) || Number(a.nextMaintenanceDays) - Number(b.nextMaintenanceDays))\r\n                .slice(0, 3);\r\n            setText('device-warning-basis', `依据：设备台账 ${chartData.devices.length} 台，筛选健康分 < 85 或 15 天内保养`);\r\n            setHtml('device-warning-list', warningRows.map(device => {\r\n                const health = Number(device.health);\r\n                const severity = health < 65\r\n                    ? { label: '严重', wrap: 'bg-red-50/60 border-red-100', iconWrap: 'bg-red-100 text-red-500', icon: 'fa-triangle-exclamation', tag: 'bg-red-500', bar: 'bg-red-500' }\r\n                    : health < 80\r\n                        ? { label: '警告', wrap: 'bg-orange-50/60 border-orange-100', iconWrap: 'bg-orange-100 text-orange-500', icon: 'fa-bell', tag: 'bg-orange-500', bar: 'bg-orange-500' }\r\n                        : { label: '注意', wrap: 'bg-yellow-50/60 border-yellow-100', iconWrap: 'bg-yellow-100 text-yellow-600', icon: 'fa-circle-exclamation', tag: 'bg-yellow-500', bar: 'bg-yellow-500' };\r\n                return `\r\n                    <li class=\"${severity.wrap} rounded-lg border p-3\">\r\n                        <div class=\"flex items-start gap-3\">\r\n                        <div class=\"${severity.iconWrap} w-8 h-8 rounded-full flex items-center justify-center shrink-0 mt-0.5\"><i class=\"fa-solid ${severity.icon}\"></i></div>\r\n                        <div class=\"flex-1 min-w-0\">\r\n                            <div class=\"flex justify-between items-center mb-0.5 gap-2\"><span class=\"text-gray-800 text-sm font-bold truncate\">${escapeHtml(device.name)}</span> <span class=\"text-[10px] text-gray-400 shrink-0\">${Number(device.nextMaintenanceDays)}天后保养</span></div>\r\n                            <div class=\"text-xs text-gray-500 truncate\">健康分 ${health}，区域：${escapeHtml(device.area)}</div>\r\n                        </div>\r\n                        <span class=\"${severity.tag} text-white text-[10px] px-1.5 py-0.5 rounded shrink-0\">${severity.label}</span>\r\n                        </div>\r\n                        <div class=\"mt-2 h-1.5 rounded-full bg-white/70 overflow-hidden\"><div class=\"h-full ${severity.bar}\" style=\"width:${Math.max(health, 8)}%\"></div></div>\r\n                    </li>\r\n                `;\r\n            }).join(''));\r\n\r\n            // 公共精简样式设置\r\n            const miniLineBase = {\r\n                grid: { top: 5, bottom: 5, left: 0, right: 0 },\r\n                xAxis: { type: 'category', show: false },\r\n                yAxis: { type: 'value', show: false },\r\n                tooltip: { show: false }\r\n            };\r\n\r\n            // 1. Hero区域：环形健康进度条\r\n            var heroHealthRing = echarts.init(document.getElementById('hero-health-ring'));\r\n            heroHealthRing.setOption({\r\n                series: [{\r\n                    type: 'pie', radius: ['80%', '100%'], avoidLabelOverlap: false, hoverAnimation: false,\r\n                    label: { show: false }, labelLine: { show: false },\r\n                    data: [\r\n                        { value: healthScore, itemStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{offset:0, color:'#3b82f6'},{offset:1, color:'#06b6d4'}]) } },\r\n                        { value: 100 - healthScore, itemStyle: { color: '#e5e7eb' } }\r\n                    ]\r\n                }]\r\n            });\r\n\r\n            // 2. Hero区域：工单趋势折线图\r\n            var heroTrendChart = echarts.init(document.getElementById('hero-trend-chart'));\r\n            heroTrendChart.setOption({\r\n                grid: { top: 10, bottom: 20, left: 20, right: 10 },\r\n                xAxis: { type: 'category', data: orderTrend.days, axisLabel: { fontSize: 8, color: '#9ca3af' }, axisLine: {show: false}, axisTick: {show: false} },\r\n                yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', color: '#f3f4f6' } }, axisLabel: {show: false} },\r\n                series: [\r\n                    { data: orderTrend.submitted, type: 'line', smooth: true, symbolSize: 0, itemStyle: {color: '#3b82f6'}, areaStyle: { color: 'rgba(59,130,246,0.1)' } },\r\n                    { data: orderTrend.closed, type: 'line', smooth: true, symbolSize: 0, itemStyle: {color: '#10b981'} }\r\n                ]\r\n            });\r\n\r\n            // 3. Hero区域：饼图\r\n            var heroPieChart = echarts.init(document.getElementById('hero-pie-chart'));\r\n            const totalStatus = statusItems.reduce((sum, item) => sum + item.value, 0) || 1;\r\n            const statusColors = ['#3b82f6', '#8b5cf6', '#06b6d4', '#10b981'];\r\n            const statusPieData = statusItems.map((item, index) => ({\r\n                value: item.value,\r\n                name: `${item.name} ${Math.round((item.value / totalStatus) * 100)}%`,\r\n                itemStyle: { color: statusColors[index] }\r\n            }));\r\n            heroPieChart.setOption({\r\n                tooltip: { trigger: 'item' },\r\n                legend: { orient: 'vertical', right: 0, top: 'center', itemWidth: 6, itemHeight: 6, textStyle: {fontSize: 9}, data: statusPieData.map(item => item.name) },\r\n                series: [{\r\n                    type: 'pie', radius: ['40%', '70%'], center: ['30%', '50%'], label: { show: false },\r\n                    data: statusPieData\r\n                }]\r\n            });\r\n\r\n            // 4. 卡片1迷你折线图\r\n            var miniChart1 = echarts.init(document.getElementById('mini-chart-1'));\r\n            miniChart1.setOption({ ...miniLineBase, series: [{ data: deviceHealthTrend, type: 'line', smooth: true, itemStyle: {color: '#3b82f6'}, areaStyle: {color: 'rgba(59,130,246,0.2)'} }] });\r\n\r\n            // 5. 卡片2迷你折线图\r\n            var miniChart2 = echarts.init(document.getElementById('mini-chart-2'));\r\n            miniChart2.setOption({ ...miniLineBase, series: [{ data: orderTrend.processing, type: 'line', smooth: true, itemStyle: {color: '#8b5cf6'}, areaStyle: {color: 'rgba(139,92,246,0.2)'} }] });\r\n\r\n            // 6. 卡片3迷你环形图\r\n            var miniRing1 = echarts.init(document.getElementById('mini-ring-1'));\r\n            miniRing1.setOption({\r\n                series: [{\r\n                    type: 'pie', radius: ['60%', '100%'], avoidLabelOverlap: false, hoverAnimation: false, label: { show: false },\r\n                    data: [{ value: closureRate, itemStyle: { color: '#14b8a6' } }, { value: 100 - closureRate, itemStyle: { color: '#e5e7eb' } }]\r\n                }]\r\n            });\r\n\r\n            // 窗口自适应\r\n            window.addEventListener('resize', function() {\r\n                heroHealthRing.resize(); heroTrendChart.resize(); heroPieChart.resize();\r\n                miniChart1.resize(); miniChart2.resize(); miniRing1.resize();\r\n            });\r\n        });" },
  { name: "interactive.js", source: legacy_interactive_js }
]

onMounted(() => {
  cleanupLegacyNavigation = installLegacyNavigation(router)
  runLegacyScripts(legacyScripts)
})

onBeforeUnmount(() => {
  cleanupLegacyNavigation?.()
})
</script>

<style>
.legacy-static-page { background-color: #f0f2f5; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
        ::-webkit-scrollbar { width: 6px; height: 6px; }
        ::-webkit-scrollbar-thumb { background: #d1d5db; border-radius: 4px; }
        ::-webkit-scrollbar-track { background: transparent; }
        
        /* 首页头部渐变背景 */
        .hero-bg {
            background: linear-gradient(135deg, #e4efff 0%, #ffffff 100%);
            position: relative;
            overflow: hidden;
        }
        .hero-bg::before {
            content: '';
            position: absolute;
            right: 0;
            top: 0;
            width: 55%;
            height: 100%;
            background: url('https://images.unsplash.com/photo-1581091226825-a6a2a5aee158?ixlib=rb-4.0.3&auto=format&fit=crop&w=1000&q=80') center/cover;
            mask-image: linear-gradient(to left, rgba(0,0,0,0.8) 0%, rgba(0,0,0,0) 100%);
            -webkit-mask-image: linear-gradient(to left, rgba(0,0,0,0.6) 0%, rgba(0,0,0,0) 100%);
            z-index: 0;
            opacity: 0.6;
            mix-blend-mode: multiply;
        }
        
        /* 悬浮玻璃态卡片 */
        .glass-card {
            background: rgba(255, 255, 255, 0.85);
            backdrop-filter: blur(10px);
            border: 1px solid rgba(255, 255, 255, 0.5);
            box-shadow: 0 8px 32px rgba(0, 32, 90, 0.1);
        }
</style>
