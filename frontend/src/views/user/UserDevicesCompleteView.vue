<template>
  <div class="legacy-static-page h-screen flex flex-col overflow-hidden">
    <nav class="bg-primary text-white h-14 flex items-center justify-between px-6 shrink-0 z-50 shadow-md">
            <div class="flex items-center space-x-3">
                <i class="fa-solid fa-cube text-2xl"></i>
                <span class="text-xl font-bold tracking-wide">智能设备检修系统</span>
            </div>
            
            <div class="flex space-x-1 text-sm font-medium">
                <a href="/user/home" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">首页</a>
                <a href="/user/workbench" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">工作台</a>
                <a href="/user/tasks" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">任务中心</a>
                <a href="/user/knowledge" class="px-4 py-2 hover:bg-white/10 rounded cursor-pointer transition">AI知识库</a>
                <a href="/user/devices" class="px-4 py-2 bg-white/20 rounded cursor-pointer border-b-2 border-white transition">设备台账</a>
            </div>

            <div class="flex items-center space-x-5">
                <div class="relative cursor-pointer hover:text-gray-200">
                    <i class="fa-regular fa-bell text-xl"></i>
                    <span class="absolute -top-1 -right-1 bg-red-500 text-white text-[10px] w-4 h-4 flex items-center justify-center rounded-full border-2 border-primary">8</span>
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

        <main class="flex-1 flex p-4 gap-4 overflow-hidden">
            
            <div class="flex-1 flex flex-col overflow-y-auto pr-1 gap-4">
                
                <div class="bg-white rounded-xl shadow-sm p-5 shrink-0 border border-gray-100">
                    <h2 class="text-2xl font-bold text-gray-800 flex items-center space-x-2 mb-2">
                        <span class="text-brandBlue">设备台账</span> <span class="text-gray-400 font-normal">/</span> <span>设备总览与全生命周期管理</span>
                    </h2>
                    <p class="text-gray-500 text-sm mb-5">统一管理设备资产、运行状态、检修记录与全生命周期信息，保障设备安全高效运行。</p>
                    
                    <div class="grid grid-cols-5 gap-4">
                        <div class="bg-white border border-blue-50 shadow-sm rounded-xl p-4 flex items-center gap-4 relative overflow-hidden">
                            <div class="w-14 h-14 bg-blue-50 text-blue-500 rounded-full flex items-center justify-center text-2xl shrink-0"><i class="fa-solid fa-chart-simple"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs font-bold mb-0.5">设备总数</div>
                                <div class="text-3xl font-bold text-gray-800"><span id="device-total-count">--</span> <span class="text-xs font-normal text-gray-500">台</span></div>
                                <div id="device-total-basis" class="text-[10px] text-gray-500 mt-1">依据设备档案实时统计</div>
                            </div>
                        </div>
                        <div class="bg-white border border-gray-100 shadow-sm rounded-xl p-4 flex items-center gap-4">
                            <div class="w-14 h-14 bg-green-50 text-green-500 rounded-full flex items-center justify-center text-2xl shrink-0"><i class="fa-solid fa-heart-pulse"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs font-bold mb-0.5">在运行</div>
                                <div class="text-3xl font-bold text-brandBlue"><span id="device-running-count">--</span> <span class="text-xs font-normal text-gray-500">台</span></div>
                                <div id="device-running-basis" class="text-[10px] text-gray-500 mt-1">依据状态为运行中统计</div>
                            </div>
                        </div>
                        <div class="bg-white border border-gray-100 shadow-sm rounded-xl p-4 flex items-center gap-4">
                            <div class="w-14 h-14 bg-orange-50 text-orange-500 rounded-full flex items-center justify-center text-2xl shrink-0"><i class="fa-solid fa-wrench"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs font-bold mb-0.5">检修中</div>
                                <div class="text-3xl font-bold text-gray-800"><span id="device-repairing-count">--</span> <span class="text-xs font-normal text-gray-500">台</span></div>
                                <div id="device-repairing-basis" class="text-[10px] text-gray-500 mt-1">依据状态为检修中统计</div>
                            </div>
                        </div>
                        <div class="bg-white border border-gray-100 shadow-sm rounded-xl p-4 flex items-center gap-4">
                            <div class="w-14 h-14 bg-gray-100 text-gray-500 rounded-full flex items-center justify-center text-2xl shrink-0"><i class="fa-solid fa-pause"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs font-bold mb-0.5">异常/停用</div>
                                <div class="text-3xl font-bold text-brandBlue"><span id="device-abnormal-count">--</span> <span class="text-xs font-normal text-gray-500">台</span></div>
                                <div id="device-abnormal-basis" class="text-[10px] text-gray-500 mt-1">依据异常或停用状态统计</div>
                            </div>
                        </div>
                        <div class="bg-white border border-gray-100 shadow-sm rounded-xl p-4 flex items-center gap-4">
                            <div class="w-14 h-14 bg-blue-50 text-blue-500 rounded-full flex items-center justify-center text-2xl shrink-0"><i class="fa-solid fa-plus"></i></div>
                            <div>
                                <div class="text-gray-500 text-xs font-bold mb-0.5">临近保养</div>
                                <div class="text-3xl font-bold text-gray-800"><span id="device-maintenance-count">--</span> <span class="text-xs font-normal text-gray-500">台</span></div>
                                <div id="device-maintenance-basis" class="text-[10px] text-gray-500 mt-1">依据 15 天内保养计划</div>
                            </div>
                        </div>
                    </div>
                </div>

                <div class="bg-white rounded-xl shadow-sm border border-gray-100 flex-1 flex flex-col p-5 shrink-0">
                    
                    <div class="flex items-center justify-between gap-3 mb-4 shrink-0">
                        <div class="flex gap-3 flex-1">
                            <div class="flex flex-col w-[200px]">
                                <span class="text-xs text-gray-500 mb-1">设备名称/编号</span>
                                <input id="deviceKeywordInput" type="text" placeholder="请输入设备名称/编号" class="w-full border border-gray-200 rounded py-1.5 px-3 text-sm focus:outline-none focus:border-blue-500 text-gray-600">
                            </div>
                            <div class="flex flex-col w-36">
                                <span class="text-xs text-gray-500 mb-1">设备类型</span>
                                <div class="relative">
                                    <select id="deviceTypeFilter" class="w-full border border-gray-200 rounded py-1.5 px-3 text-sm appearance-none bg-white focus:outline-none focus:border-blue-500 text-gray-600">
                                        <option value="">请选择</option>
                                    </select>
                                    <i class="fa-solid fa-angle-down absolute right-3 top-2.5 text-gray-400 text-sm pointer-events-none"></i>
                                </div>
                            </div>
                            <div class="flex flex-col w-36">
                                <span class="text-xs text-gray-500 mb-1">所属区域</span>
                                <div class="relative">
                                    <select id="deviceAreaFilter" class="w-full border border-gray-200 rounded py-1.5 px-3 text-sm appearance-none bg-white focus:outline-none focus:border-blue-500 text-gray-600">
                                        <option value="">请选择</option>
                                    </select>
                                    <i class="fa-solid fa-angle-down absolute right-3 top-2.5 text-gray-400 text-sm pointer-events-none"></i>
                                </div>
                            </div>
                            <div class="flex flex-col w-32">
                                <span class="text-xs text-gray-500 mb-1">设备状态</span>
                                <div class="relative">
                                    <select id="deviceStatusFilter" class="w-full border border-gray-200 rounded py-1.5 px-3 text-sm appearance-none bg-white focus:outline-none focus:border-blue-500 text-gray-600">
                                        <option value="">请选择</option>
                                    </select>
                                    <i class="fa-solid fa-angle-down absolute right-3 top-2.5 text-gray-400 text-sm pointer-events-none"></i>
                                </div>
                            </div>
                            <div class="flex flex-col w-36">
                                <span class="text-xs text-gray-500 mb-1">使用部门</span>
                                <div class="relative">
                                    <select id="deviceDeptFilter" class="w-full border border-gray-200 rounded py-1.5 px-3 text-sm appearance-none bg-white focus:outline-none focus:border-blue-500 text-gray-600">
                                        <option value="">请选择</option>
                                    </select>
                                    <i class="fa-solid fa-angle-down absolute right-3 top-2.5 text-gray-400 text-sm pointer-events-none"></i>
                                </div>
                            </div>
                        </div>
                        
                        <div class="flex gap-2 items-end pb-0.5 mt-4">
                            <button id="deviceQueryBtn" class="bg-brandBlue hover:bg-blue-700 text-white px-5 py-1.5 rounded text-sm font-medium transition">查询</button>
                            <button id="deviceResetBtn" class="bg-white border border-gray-200 text-gray-600 hover:bg-gray-50 px-5 py-1.5 rounded text-sm font-medium transition">重置</button>
                            <button id="addDeviceBtn" class="bg-brandBlue hover:bg-blue-700 text-white px-4 py-1.5 rounded text-sm font-medium transition flex items-center gap-1.5"><i class="fa-solid fa-plus"></i> 新增设备</button>
                            <button id="exportDeviceBtn" class="bg-white border border-blue-200 text-blue-600 hover:bg-blue-50 px-4 py-1.5 rounded text-sm font-medium transition flex items-center gap-1.5"><i class="fa-solid fa-download"></i> 导出台账</button>
                        </div>
                    </div>

                    <div id="deviceActionFeedback" class="hidden mb-3 rounded-lg border px-3 py-2 text-xs"></div>

                    <div id="addDevicePanel" class="hidden mb-4 rounded-xl border border-blue-100 bg-blue-50/40 p-4 shrink-0">
                        <div class="flex items-start justify-between gap-4 mb-3">
                            <div>
                                <h3 class="text-sm font-bold text-gray-900">新增设备</h3>
                                <p class="text-xs text-gray-500 mt-1">新增后会立即进入台账列表，可参与查询和导出。</p>
                            </div>
                            <button id="closeAddDevicePanel" type="button" class="text-gray-400 hover:text-gray-600"><i class="fa-solid fa-xmark"></i></button>
                        </div>
                        <form id="addDeviceForm" class="grid grid-cols-6 gap-3">
                            <input id="newDeviceCode" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500" placeholder="设备编号，如 EQ-20260529-0001">
                            <input id="newDeviceName" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500" placeholder="设备名称">
                            <input id="newDeviceType" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500" placeholder="设备类型">
                            <input id="newDeviceModel" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500" placeholder="规格型号">
                            <input id="newDeviceArea" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500" placeholder="所属区域">
                            <input id="newDeviceDept" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500" placeholder="使用部门">
                            <select id="newDeviceStatus" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500">
                                <option value="运行中">运行中</option>
                                <option value="检修中">检修中</option>
                                <option value="异常">异常</option>
                                <option value="停用">停用</option>
                            </select>
                            <input id="newDeviceLastRepair" type="date" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500">
                            <input id="newDeviceNextMaintenance" type="date" class="rounded-lg border border-gray-200 bg-white px-3 py-2 text-xs outline-none focus:border-blue-500">
                            <div class="col-span-3 flex gap-2">
                                <button type="submit" class="rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white hover:bg-blue-700 transition">保存设备</button>
                                <button id="clearAddDeviceForm" type="button" class="rounded-lg border border-gray-200 bg-white px-4 py-2 text-xs text-gray-600 hover:bg-gray-50 transition">清空</button>
                            </div>
                        </form>
                    </div>

                    <div class="flex space-x-6 text-sm font-bold border-b border-gray-100 pb-3 mb-4 shrink-0" id="device-status-tabs">
                        <button data-device-filter="全部" class="device-tab text-brandBlue border-b-2 border-brandBlue pb-3 -mb-3" aria-pressed="true">全部设备</button>
                        <button data-device-filter="关键" class="device-tab text-gray-500 hover:text-gray-800 font-normal pb-3 -mb-3" aria-pressed="false">关键设备</button>
                        <button data-device-filter="运行中" class="device-tab text-gray-500 hover:text-gray-800 font-normal pb-3 -mb-3" aria-pressed="false">在运行</button>
                        <button data-device-filter="检修中" class="device-tab text-gray-500 hover:text-gray-800 font-normal pb-3 -mb-3" aria-pressed="false">检修中</button>
                        <button data-device-filter="停用" class="device-tab text-gray-500 hover:text-gray-800 font-normal pb-3 -mb-3" aria-pressed="false">停用</button>
                    </div>

                    <div class="flex-1 overflow-x-auto">
                        <table id="device-table" class="min-w-full custom-table whitespace-nowrap">
                            <tr>
                                <th>设备编号</th>
                                <th>设备名称</th>
                                <th>设备类型</th>
                                <th>规格型号</th>
                                <th>所属区域</th>
                                <th>使用部门</th>
                                <th>运行状态</th>
                                <th>最近检修</th>
                                <th>下次保养</th>
                                <th>操作</th>
                            </tr>
                        </table>
                    </div>

                    <div class="flex justify-between items-center mt-4 shrink-0 text-sm text-gray-500">
                        <div id="device-table-total">共 -- 条</div>
                        <div class="flex items-center space-x-2">
                            <button class="w-7 h-7 flex items-center justify-center border border-gray-200 rounded text-gray-400 bg-white"><i class="fa-solid fa-angle-left"></i></button>
                            <button class="w-7 h-7 flex items-center justify-center border border-brandBlue bg-brandBlue text-white rounded">1</button>
                            <button class="w-7 h-7 flex items-center justify-center border border-gray-200 rounded text-gray-400 bg-white"><i class="fa-solid fa-angle-right"></i></button>
                            
                            <div class="relative w-24 ml-2">
                                <select class="w-full border border-gray-200 rounded py-1 px-3 appearance-none bg-white text-gray-600 outline-none"><option>10 条/页</option></select>
                                <i class="fa-solid fa-angle-down absolute right-2 top-2 text-gray-400 text-xs pointer-events-none"></i>
                            </div>
                            
                            <span class="ml-2">跳至</span>
                            <input type="text" class="w-10 border border-gray-200 rounded py-1 text-center outline-none" value="1">
                            <span>页</span>
                        </div>
                    </div>
                </div>

                <div class="grid grid-cols-3 gap-4 h-64 shrink-0">
                    <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-4 flex flex-col relative">
                        <div class="flex justify-between items-center mb-1">
                            <h3 class="font-bold text-gray-800 text-sm">设备状态概览 <span class="text-gray-400 font-normal text-xs">(当前)</span></h3>
                            <span id="device-status-trend-basis" class="text-[10px] text-gray-400">依据台账状态</span>
                        </div>
                        <div id="chart-status-trend" class="flex-1 w-full mt-2"></div>
                    </div>
                    <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-4 flex flex-col relative">
                        <div class="flex justify-between items-center mb-1">
                            <h3 class="font-bold text-gray-800 text-sm">设备类型分布</h3>
                            <span id="device-type-basis" class="text-[10px] text-gray-400">依据设备类型</span>
                        </div>
                        <div id="chart-type-pie" class="flex-1 w-full mt-2"></div>
                    </div>
                    <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-4 flex flex-col relative">
                        <div class="flex justify-between items-center mb-1">
                            <h3 class="font-bold text-gray-800 text-sm">保养到期分布 <span class="text-gray-400 font-normal text-xs">(未来30天)</span></h3>
                            <span id="device-expire-basis" class="text-[10px] text-gray-400">依据保养计划</span>
                        </div>
                        <div id="chart-expire-bar" class="flex-1 w-full mt-2"></div>
                    </div>
                </div>

            </div>

            <div class="w-[450px] bg-white rounded-xl shadow-sm border border-gray-100 flex flex-col shrink-0 overflow-hidden relative">
                <div class="flex border-b border-gray-100 shrink-0 bg-white">
                    <div class="text-center py-3.5 px-6 text-sm font-bold text-brandBlue border-b-2 border-brandBlue bg-white">设备详情</div>
                </div>
                <div id="deviceDetailPanel" class="flex flex-1 flex-col items-center justify-center gap-3 p-8 text-center text-gray-400">
                    <i class="fa-solid fa-server text-4xl text-gray-300"></i>
                    <h2 class="text-base font-bold text-gray-600">暂未选择设备</h2>
                    <p class="text-xs leading-5">从左侧真实设备台账中选择一条记录后，可查看已登记的基础档案。</p>
                </div>
            </div>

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
import legacy_interactive_js from '@/legacy/scripts/interactive.js?raw'

const router = useRouter()
let cleanupLegacyNavigation: (() => void) | undefined

const legacyScripts = [
  { name: "cdn-compat.js", source: legacy_cdn_compat_js },
  { name: "chart-data.js", source: legacy_chart_data_js },
  { name: "api-interface.js", source: legacy_api_interface_js },
  { name: "UserDevicesCompleteView-inline-4.js", source: "tailwind.config = {\r\n            theme: {\r\n                extend: {\r\n                    colors: {\r\n                        primary: '#16428c', \r\n                        secondary: '#3b82f6', \r\n                        bgGray: '#f0f2f5',\r\n                        brandBlue: '#2563eb',\r\n                    }\r\n                }\r\n            }\r\n        }" },
  { name: "UserDevicesCompleteView-inline-5.js", source: "document.addEventListener('DOMContentLoaded', async function() {\r\n            const chartData = window.MaintenanceChartData;\r\n            try {\r\n                await chartData.refresh();\r\n            } catch (error) {\r\n                console.warn('Failed to refresh device ledger:', error);\r\n            }\r\n            const statusTrend = chartData.deviceStatusTrend();\r\n            const typeDistribution = chartData.deviceTypeDistribution();\r\n            const maintenance = chartData.maintenanceBuckets();\r\n            const totalDevices = chartData.devices.length;\r\n            const typeColors = ['#3b82f6', '#60a5fa', '#f59e0b', '#fcd34d', '#10b981', '#a78bfa', '#94a3b8'];\r\n            const maxMaintenance = Math.max(...maintenance.values, 1);\r\n            const byId = id => document.getElementById(id);\r\n            const setText = (id, value) => { const el = byId(id); if (el) el.textContent = value; };\r\n            const statusIncludes = keyword => chartData.devices.filter(device => device.status.includes(keyword));\r\n            const runningDevices = statusIncludes('运行');\r\n            const repairingDevices = statusIncludes('检修');\r\n            const abnormalDevices = chartData.devices.filter(device => device.status.includes('异常') || device.status.includes('停用'));\r\n            const dueMaintenanceDevices = chartData.devices.filter(device => device.nextMaintenanceDays <= 15);\r\n\r\n            setText('device-total-count', totalDevices.toLocaleString('zh-CN'));\r\n            setText('device-running-count', runningDevices.length.toLocaleString('zh-CN'));\r\n            setText('device-repairing-count', repairingDevices.length.toLocaleString('zh-CN'));\r\n            setText('device-abnormal-count', abnormalDevices.length.toLocaleString('zh-CN'));\r\n            setText('device-maintenance-count', dueMaintenanceDevices.length.toLocaleString('zh-CN'));\r\n            setText('device-total-basis', `设备档案共 ${totalDevices} 台`);\r\n            setText('device-running-basis', `状态包含“运行”共 ${runningDevices.length} 台`);\r\n            setText('device-repairing-basis', `状态包含“检修”共 ${repairingDevices.length} 台`);\r\n            setText('device-abnormal-basis', `异常/停用状态共 ${abnormalDevices.length} 台`);\r\n            setText('device-maintenance-basis', `nextMaintenanceDays <= 15 共 ${dueMaintenanceDevices.length} 台`);\r\n            setText('device-table-total', `共 ${totalDevices} 条`);\r\n            setText('device-status-trend-basis', `依据 ${totalDevices} 台状态变更`);\r\n            setText('device-type-basis', `按 ${typeDistribution.length} 类设备统计`);\r\n            setText('device-expire-basis', `未来30天保养 ${maintenance.values.reduce((sum, value) => sum + value, 0)} 台次`);\r\n\r\n            const deviceRows = Array.from(document.querySelectorAll('#device-table tr')).slice(1);\r\n            const deviceTabs = Array.from(document.querySelectorAll('[data-device-filter]'));\r\n            const isKeyDevice = text => /高压水泵|空压机|配电柜/.test(text);\r\n            function applyDeviceFilter(filter) {\r\n                let visibleCount = 0;\r\n                deviceRows.forEach(row => {\r\n                    const rowText = row.textContent || '';\r\n                    const visible = filter === '全部'\r\n                        || (filter === '关键' && isKeyDevice(rowText))\r\n                        || rowText.includes(filter);\r\n                    row.style.display = visible ? '' : 'none';\r\n                    if (visible) visibleCount += 1;\r\n                });\r\n                deviceTabs.forEach(tab => {\r\n                    const active = tab.dataset.deviceFilter === filter;\r\n                    tab.setAttribute('aria-pressed', active ? 'true' : 'false');\r\n                    tab.classList.toggle('text-brandBlue', active);\r\n                    tab.classList.toggle('border-b-2', active);\r\n                    tab.classList.toggle('border-brandBlue', active);\r\n                    tab.classList.toggle('text-gray-500', !active);\r\n                    tab.classList.toggle('font-normal', !active);\r\n                });\r\n                setText('device-table-total', `共 ${visibleCount} 条 / 台账 ${totalDevices} 台`);\r\n            }\r\n            deviceTabs.forEach(tab => {\r\n                tab.addEventListener('click', event => {\r\n                    event.preventDefault();\r\n                    event.stopPropagation();\r\n                    applyDeviceFilter(tab.dataset.deviceFilter);\r\n                });\r\n            });\r\n            applyDeviceFilter('全部');\r\n\r\n            const filterState = { tab: '全部' };\r\n            const feedback = byId('deviceActionFeedback');\r\n            const keywordInput = byId('deviceKeywordInput');\r\n            const typeFilter = byId('deviceTypeFilter');\r\n            const areaFilter = byId('deviceAreaFilter');\r\n            const statusFilter = byId('deviceStatusFilter');\r\n            const deptFilter = byId('deviceDeptFilter');\r\n            const queryBtn = byId('deviceQueryBtn');\r\n            const resetBtn = byId('deviceResetBtn');\r\n            const addBtn = byId('addDeviceBtn');\r\n            const exportBtn = byId('exportDeviceBtn');\r\n            const addPanel = byId('addDevicePanel');\r\n            const addForm = byId('addDeviceForm');\r\n            const table = byId('device-table');\r\n\r\n            function escapeCsv(value) {\r\n                const text = String(value ?? '');\r\n                return /[\",\\n]/.test(text) ? `\"${text.replace(/\"/g, '\"\"')}\"` : text;\r\n            }\r\n\r\n            function escapeHtml(value) {\r\n                return String(value ?? '').replace(/[&<>\"']/g, char => ({\r\n                    '&': '&amp;',\r\n                    '<': '&lt;',\r\n                    '>': '&gt;',\r\n                    '\"': '&quot;',\r\n                    \"'\": '&#39;'\r\n                }[char]));\r\n            }\r\n\r\n            function showFeedback(message, type = 'info') {\r\n                if (!feedback) return;\r\n                feedback.textContent = message || '';\r\n                feedback.classList.toggle('hidden', !message);\r\n                feedback.className = `mb-3 rounded-lg border px-3 py-2 text-xs ${message ? '' : 'hidden'} ${\r\n                    type === 'error'\r\n                        ? 'border-red-100 bg-red-50 text-red-600'\r\n                        : type === 'success'\r\n                            ? 'border-green-100 bg-green-50 text-green-700'\r\n                            : 'border-blue-100 bg-blue-50 text-blue-700'\r\n                }`;\r\n            }\r\n\r\n            function statusBadge(status) {\r\n                if (String(status).includes('检修')) return 'text-orange-500 border-orange-200 bg-orange-50';\r\n                if (String(status).includes('异常')) return 'text-red-600 border-red-200 bg-red-50';\r\n                if (String(status).includes('停用')) return 'text-gray-500 border-gray-200 bg-gray-50';\r\n                return 'text-green-600 border-green-200 bg-green-50';\r\n            }\r\n\r\n            function buildDeviceRow(device) {\r\n                const row = document.createElement('tr');\r\n                row.dataset.localDevice = device.local ? '1' : '0';\r\n                row.innerHTML = `\r\n                    <td class=\"text-brandBlue cursor-pointer hover:underline\">${escapeHtml(device.code)}</td>\r\n                    <td class=\"font-medium text-gray-800\">${escapeHtml(device.name)}</td>\r\n                    <td>${escapeHtml(device.type)}</td>\r\n                    <td>${escapeHtml(device.model)}</td>\r\n                    <td>${escapeHtml(device.area)}</td>\r\n                    <td>${escapeHtml(device.dept)}</td>\r\n                    <td><span class=\"${statusBadge(device.status)} border px-2 py-0.5 rounded text-xs\">${escapeHtml(device.status)}</span></td>\r\n                    <td class=\"text-gray-500 text-xs\">${escapeHtml(device.lastRepair || '--')}</td>\r\n                    <td class=\"text-gray-500 text-xs\">${escapeHtml(device.nextMaintenance || '--')}</td>\r\n                    <td class=\"text-brandBlue text-xs space-x-2\">\r\n                        <button type=\"button\" data-device-action=\"view\" class=\"text-blue-500 hover:underline px-1\">查看</button>\r\n                        <button type=\"button\" data-device-action=\"edit\" class=\"text-blue-500 hover:underline px-1\">编辑</button>\r\n                        <button type=\"button\" data-device-action=\"history\" class=\"text-blue-500 hover:underline px-1\">履历</button>\r\n                    </td>\r\n                `;\r\n                return row;\r\n            }\r\n\r\n            function renderRemoteDevices() {\r\n                getRows().forEach(row => row.remove());\r\n                chartData.devices.forEach(device => {\r\n                    table.tBodies[0]?.appendChild(buildDeviceRow(device));\r\n                });\r\n            }\r\n\r\n            function renderDeviceDetail(device) {\r\n                const panel = byId('deviceDetailPanel');\r\n                if (!panel) return;\r\n                if (!device) {\r\n                    panel.className = 'flex flex-1 flex-col items-center justify-center gap-3 p-8 text-center text-gray-400';\r\n                    panel.innerHTML = `\r\n                        <i class=\"fa-solid fa-server text-4xl text-gray-300\"></i>\r\n                        <h2 class=\"text-base font-bold text-gray-600\">暂未选择设备</h2>\r\n                        <p class=\"text-xs leading-5\">从左侧真实设备台账中选择一条记录后，可查看已登记的基础档案。</p>\r\n                    `;\r\n                    return;\r\n                }\r\n                panel.className = 'flex-1 overflow-y-auto p-5';\r\n                panel.innerHTML = `\r\n                    <div class=\"flex items-start justify-between gap-3\">\r\n                        <div>\r\n                            <p class=\"text-xs font-bold text-blue-600\">DEVICE PROFILE</p>\r\n                            <h2 class=\"mt-2 text-xl font-bold text-gray-800\">${escapeHtml(device.name)}</h2>\r\n                            <p class=\"mt-1 text-xs text-gray-400\">${escapeHtml(device.code)}</p>\r\n                        </div>\r\n                        <span class=\"${statusBadge(device.status)} rounded-full border px-3 py-1 text-xs font-bold\">${escapeHtml(device.status)}</span>\r\n                    </div>\r\n                    <div class=\"mt-5 grid grid-cols-2 gap-3 text-xs\">\r\n                        <div class=\"rounded-lg border border-gray-100 bg-gray-50 p-3\"><span class=\"text-gray-400\">设备类型</span><b class=\"mt-1 block text-gray-700\">${escapeHtml(device.type)}</b></div>\r\n                        <div class=\"rounded-lg border border-gray-100 bg-gray-50 p-3\"><span class=\"text-gray-400\">规格型号</span><b class=\"mt-1 block text-gray-700\">${escapeHtml(device.model)}</b></div>\r\n                        <div class=\"rounded-lg border border-gray-100 bg-gray-50 p-3\"><span class=\"text-gray-400\">所属区域</span><b class=\"mt-1 block text-gray-700\">${escapeHtml(device.area)}</b></div>\r\n                        <div class=\"rounded-lg border border-gray-100 bg-gray-50 p-3\"><span class=\"text-gray-400\">使用部门</span><b class=\"mt-1 block text-gray-700\">${escapeHtml(device.dept)}</b></div>\r\n                    </div>\r\n                    <div class=\"mt-5 rounded-lg border border-dashed border-gray-200 p-4 text-xs leading-5 text-gray-400\">\r\n                        当前接口仅返回设备基础档案。检修履历、保养计划和附件将在对应后端数据可用后显示。\r\n                    </div>\r\n                `;\r\n            }\r\n\r\n            function normalizeText(value) {\r\n                return String(value || '').trim().toLowerCase();\r\n            }\r\n\r\n            function getRows() {\r\n                return Array.from(document.querySelectorAll('#device-table tr')).slice(1);\r\n            }\r\n\r\n            function getRowData(row) {\r\n                const cells = Array.from(row.children);\r\n                return {\r\n                    code: cells[0]?.textContent.trim() || '',\r\n                    name: cells[1]?.textContent.trim() || '',\r\n                    type: cells[2]?.textContent.trim() || '',\r\n                    model: cells[3]?.textContent.trim() || '',\r\n                    area: cells[4]?.textContent.trim() || '',\r\n                    dept: cells[5]?.textContent.trim() || '',\r\n                    status: cells[6]?.textContent.trim() || '',\r\n                    lastRepair: cells[7]?.textContent.trim() || '',\r\n                    nextMaintenance: cells[8]?.textContent.trim() || '',\r\n                    text: row.textContent || ''\r\n                };\r\n            }\r\n\r\n            function isKeyDeviceText(text) {\r\n                return /高压水泵|空压机|配电柜|主变|断路器/.test(text);\r\n            }\r\n\r\n            function fillSelect(select, values) {\r\n                if (!select) return;\r\n                const current = select.value;\r\n                select.innerHTML = '<option value=\"\">请选择</option>' + values\r\n                    .filter(Boolean)\r\n                    .sort((a, b) => a.localeCompare(b, 'zh-CN'))\r\n                    .map(value => `<option value=\"${value}\">${value}</option>`)\r\n                    .join('');\r\n                if (values.includes(current)) select.value = current;\r\n            }\r\n\r\n            function refreshFilterOptions() {\r\n                const rows = getRows().map(getRowData);\r\n                fillSelect(typeFilter, [...new Set(rows.map(row => row.type))]);\r\n                fillSelect(areaFilter, [...new Set(rows.map(row => row.area))]);\r\n                fillSelect(statusFilter, [...new Set(rows.map(row => row.status))]);\r\n                fillSelect(deptFilter, [...new Set(rows.map(row => row.dept))]);\r\n            }\r\n\r\n            function updateSummaryFromRows() {\r\n                const rows = getRows().map(getRowData);\r\n                const running = rows.filter(row => row.status.includes('运行')).length;\r\n                const repairing = rows.filter(row => row.status.includes('检修')).length;\r\n                const abnormal = rows.filter(row => row.status.includes('异常') || row.status.includes('停用')).length;\r\n                const due = rows.filter(row => {\r\n                    if (!row.nextMaintenance || row.nextMaintenance === '--') return false;\r\n                    const days = Math.ceil((new Date(row.nextMaintenance) - new Date()) / 86400000);\r\n                    return days >= 0 && days <= 15;\r\n                }).length;\r\n                setText('device-total-count', rows.length.toLocaleString('zh-CN'));\r\n                setText('device-running-count', running.toLocaleString('zh-CN'));\r\n                setText('device-repairing-count', repairing.toLocaleString('zh-CN'));\r\n                setText('device-abnormal-count', abnormal.toLocaleString('zh-CN'));\r\n                setText('device-maintenance-count', due.toLocaleString('zh-CN'));\r\n                setText('device-total-basis', `设备档案共 ${rows.length} 台，数据来自后端`);\r\n                setText('device-running-basis', `状态包含“运行”共 ${running} 台`);\r\n                setText('device-repairing-basis', `状态包含“检修”共 ${repairing} 台`);\r\n                setText('device-abnormal-basis', `异常/停用状态共 ${abnormal} 台`);\r\n                setText('device-maintenance-basis', `15 天内保养计划共 ${due} 台`);\r\n            }\r\n\r\n            function updateFilterChrome() {\r\n                [keywordInput, typeFilter, areaFilter, statusFilter, deptFilter].forEach(el => {\r\n                    if (!el) return;\r\n                    el.classList.toggle('filter-active', Boolean(el.value && String(el.value).trim()));\r\n                });\r\n            }\r\n\r\n            function applyAdvancedFilter() {\r\n                const keyword = normalizeText(keywordInput?.value);\r\n                let visibleCount = 0;\r\n                getRows().forEach(row => {\r\n                    const data = getRowData(row);\r\n                    const tabMatch = filterState.tab === '全部'\r\n                        || (filterState.tab === '关键' && isKeyDeviceText(data.text))\r\n                        || data.status.includes(filterState.tab);\r\n                    const keywordMatch = !keyword || normalizeText(`${data.code} ${data.name} ${data.model}`).includes(keyword);\r\n                    const typeMatch = !typeFilter?.value || data.type === typeFilter.value;\r\n                    const areaMatch = !areaFilter?.value || data.area === areaFilter.value;\r\n                    const statusMatch = !statusFilter?.value || data.status === statusFilter.value;\r\n                    const deptMatch = !deptFilter?.value || data.dept === deptFilter.value;\r\n                    const visible = tabMatch && keywordMatch && typeMatch && areaMatch && statusMatch && deptMatch;\r\n                    row.style.display = visible ? '' : 'none';\r\n                    row.classList.toggle('bg-blue-50/30', visible && visibleCount === 0);\r\n                    if (visible) visibleCount += 1;\r\n                });\r\n                deviceTabs.forEach(tab => {\r\n                    const active = tab.dataset.deviceFilter === filterState.tab;\r\n                    tab.setAttribute('aria-pressed', active ? 'true' : 'false');\r\n                    tab.classList.toggle('text-brandBlue', active);\r\n                    tab.classList.toggle('border-b-2', active);\r\n                    tab.classList.toggle('border-brandBlue', active);\r\n                    tab.classList.toggle('text-gray-500', !active);\r\n                    tab.classList.toggle('font-normal', !active);\r\n                });\r\n                setText('device-table-total', `共 ${visibleCount} 条 / 台账 ${getRows().length} 台`);\r\n                updateFilterChrome();\r\n                showFeedback(visibleCount ? `已筛选出 ${visibleCount} 台设备。` : '未找到符合条件的设备。', visibleCount ? 'info' : 'error');\r\n            }\r\n\r\n            function collectNewDevice() {\r\n                return {\r\n                    code: byId('newDeviceCode').value.trim() || `EQ-${new Date().toISOString().slice(0, 10).replace(/-/g, '')}-${String(Date.now()).slice(-4)}`,\r\n                    name: byId('newDeviceName').value.trim(),\r\n                    type: byId('newDeviceType').value.trim(),\r\n                    model: byId('newDeviceModel').value.trim() || '--',\r\n                    area: byId('newDeviceArea').value.trim(),\r\n                    dept: byId('newDeviceDept').value.trim(),\r\n                    status: byId('newDeviceStatus').value,\r\n                    lastRepair: byId('newDeviceLastRepair').value || '--',\r\n                    nextMaintenance: byId('newDeviceNextMaintenance').value || '--',\r\n                    createdAt: new Date().toISOString()\r\n                };\r\n            }\r\n\r\n            function clearAddForm() {\r\n                addForm.reset();\r\n                ['newDeviceName', 'newDeviceType', 'newDeviceArea', 'newDeviceDept'].forEach(id => byId(id).classList.remove('filter-active'));\r\n            }\r\n\r\n            function exportVisibleRows() {\r\n                const visibleRows = getRows().filter(row => row.style.display !== 'none').map(getRowData);\r\n                if (!visibleRows.length) {\r\n                    showFeedback('当前没有可导出的设备。', 'error');\r\n                    return;\r\n                }\r\n                const header = ['设备编号', '设备名称', '设备类型', '规格型号', '所属区域', '使用部门', '运行状态', '最近检修', '下次保养'];\r\n                const csv = [header, ...visibleRows.map(row => [row.code, row.name, row.type, row.model, row.area, row.dept, row.status, row.lastRepair, row.nextMaintenance])]\r\n                    .map(cols => cols.map(escapeCsv).join(','))\r\n                    .join('\\n');\r\n                const blob = new Blob(['\\ufeff' + csv], { type: 'text/csv;charset=utf-8;' });\r\n                const link = document.createElement('a');\r\n                link.href = URL.createObjectURL(blob);\r\n                link.download = `设备台账_${new Date().toISOString().slice(0, 10)}.csv`;\r\n                document.body.appendChild(link);\r\n                link.click();\r\n                link.remove();\r\n                URL.revokeObjectURL(link.href);\r\n                showFeedback(`已导出 ${visibleRows.length} 条设备台账。`, 'success');\r\n            }\r\n\r\n            renderRemoteDevices();\r\n            renderDeviceDetail(null);\r\n            refreshFilterOptions();\r\n            updateSummaryFromRows();\r\n            applyAdvancedFilter();\r\n            addBtn?.classList.add('hidden');\r\n            addPanel?.classList.add('hidden');\r\n\r\n            deviceTabs.forEach(tab => {\r\n                tab.addEventListener('click', () => {\r\n                    filterState.tab = tab.dataset.deviceFilter;\r\n                    applyAdvancedFilter();\r\n                });\r\n            });\r\n            queryBtn?.addEventListener('click', applyAdvancedFilter);\r\n            keywordInput?.addEventListener('keydown', event => {\r\n                if (event.key === 'Enter') applyAdvancedFilter();\r\n            });\r\n            [typeFilter, areaFilter, statusFilter, deptFilter].forEach(select => {\r\n                select?.addEventListener('change', applyAdvancedFilter);\r\n            });\r\n            resetBtn?.addEventListener('click', () => {\r\n                filterState.tab = '全部';\r\n                keywordInput.value = '';\r\n                typeFilter.value = '';\r\n                areaFilter.value = '';\r\n                statusFilter.value = '';\r\n                deptFilter.value = '';\r\n                showFeedback('');\r\n                applyAdvancedFilter();\r\n            });\r\n            addBtn?.addEventListener('click', () => {\r\n                addPanel.classList.toggle('hidden');\r\n                if (!addPanel.classList.contains('hidden')) byId('newDeviceName').focus();\r\n            });\r\n            byId('closeAddDevicePanel')?.addEventListener('click', () => addPanel.classList.add('hidden'));\r\n            byId('clearAddDeviceForm')?.addEventListener('click', clearAddForm);\r\n            addForm?.addEventListener('submit', async event => {\r\n                event.preventDefault();\r\n                const device = collectNewDevice();\r\n                const required = [\r\n                    ['newDeviceName', device.name],\r\n                    ['newDeviceType', device.type],\r\n                    ['newDeviceArea', device.area],\r\n                    ['newDeviceDept', device.dept]\r\n                ];\r\n                const missing = required.filter(([, value]) => !value);\r\n                required.forEach(([id, value]) => byId(id).classList.toggle('filter-active', !value));\r\n                if (missing.length) {\r\n                    showFeedback('请补全设备名称、类型、区域和使用部门。', 'error');\r\n                    byId(missing[0][0]).focus();\r\n                    return;\r\n                }\r\n                try {\r\n                    await window.MaintenanceApi.createDevice({\r\n                        deviceCode: device.code,\r\n                        deviceName: device.name,\r\n                        deviceModel: device.model,\r\n                        category: device.type,\r\n                        manufacturer: device.area,\r\n                        description: `使用部门：${device.dept}`\r\n                    });\r\n                    await chartData.refresh();\r\n                    renderRemoteDevices();\r\n                    refreshFilterOptions();\r\n                    updateSummaryFromRows();\r\n                    clearAddForm();\r\n                    addPanel.classList.add('hidden');\r\n                    filterState.tab = '全部';\r\n                    showFeedback(`已新增设备「${device.name}」。`, 'success');\r\n                    applyAdvancedFilter();\r\n                } catch (error) {\r\n                    showFeedback(error.message || '新增失败，请在管理员端新增设备。', 'error');\r\n                }\r\n            });\r\n            exportBtn?.addEventListener('click', exportVisibleRows);\r\n\r\n            table?.addEventListener('click', event => {\r\n                const action = event.target.closest('[data-device-action]');\r\n                const row = event.target.closest('tr');\r\n                if (!row || row.rowIndex === 0) return;\r\n                if (action) event.preventDefault();\r\n                const data = getRowData(row);\r\n                showFeedback(`已选择设备：${data.name}（${data.code}）。`, 'info');\r\n                getRows().forEach(item => item.classList.remove('bg-blue-50/30'));\r\n                row.classList.add('bg-blue-50/30');\r\n                renderDeviceDetail(chartData.devices.find(device => device.code === data.code) || null);\r\n            });\r\n\r\n            // ---- 1. 设备状态趋势 (折线图) ----\r\n            var trendChart = echarts.init(document.getElementById('chart-status-trend'));\r\n            trendChart.setOption({\r\n                tooltip: { trigger: 'axis', textStyle: { fontSize: 10 } },\r\n                grid: { left: '3%', right: '4%', bottom: '5%', top: '25%', containLabel: true },\r\n                legend: { data: [{name:'运行中', icon:'circle'}, {name:'检修中', icon:'circle'}, {name:'异常', icon:'circle'}], itemWidth: 6, itemHeight: 6, textStyle: { fontSize: 10, color: '#64748b' }, top: 0, right: 0 },\r\n                xAxis: { type: 'category', boundaryGap: false, data: statusTrend.days, axisLine: { lineStyle: { color: '#e2e8f0' } }, axisLabel: { color: '#64748b', fontSize: 10 }, axisTick:{show:false} },\r\n                yAxis: { type: 'value', min: 0, max: Math.max(totalDevices + 4, 10), interval: 2, splitLine: { lineStyle: { type: 'dashed', color: '#f1f5f9' } }, axisLabel: { color: '#64748b', fontSize: 10 } },\r\n                series: [\r\n                    { name: '运行中', type: 'line', smooth: false, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#10b981' }, lineStyle: {width: 2}, data: statusTrend.running, label: {show:true, position:'top', fontSize:9, color:'#475569'} },\r\n                    { name: '检修中', type: 'line', smooth: false, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#f97316' }, lineStyle: {width: 2}, data: statusTrend.repairing, label: {show:true, position:'top', fontSize:9, color:'#475569'} },\r\n                    { name: '异常', type: 'line', smooth: false, symbol: 'circle', symbolSize: 6, itemStyle: { color: '#ef4444' }, lineStyle: {width: 2}, data: statusTrend.abnormal, label: {show:false} }\r\n                ]\r\n            });\r\n\r\n            // ---- 2. 设备类型分布 (环形图) ----\r\n            var pieChart = echarts.init(document.getElementById('chart-type-pie'));\r\n            pieChart.setOption({\r\n                tooltip: { trigger: 'item', textStyle: { fontSize: 10 } },\r\n                legend: { top: 'center', right: '0%', orient: 'vertical', icon: 'circle', itemWidth: 6, itemHeight: 6, textStyle: { fontSize: 10, color: '#475569' } },\r\n                series: [{\r\n                    type: 'pie', radius: ['50%', '75%'], center: ['30%', '50%'], avoidLabelOverlap: false,\r\n                    label: { show: true, position: 'center', formatter: `总数\\n{c|${totalDevices}台}`, rich: { c: { fontSize: 14, fontWeight: 'bold', color: '#1e293b', paddingTop: 4 } }, fontSize: 10, color: '#64748b' },\r\n                    labelLine: { show: false },\r\n                    data: typeDistribution.map((item, index) => ({\r\n                        value: item.value,\r\n                        name: `${item.name}      ${item.value} (${Math.round((item.value / Math.max(totalDevices, 1)) * 100)}%)`,\r\n                        itemStyle: { color: typeColors[index % typeColors.length] }\r\n                    }))\r\n                }]\r\n            });\r\n\r\n            // ---- 3. 保养到期分布 (柱状图) ----\r\n            var barChart = echarts.init(document.getElementById('chart-expire-bar'));\r\n            barChart.setOption({\r\n                tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, textStyle: { fontSize: 10 } },\r\n                grid: { left: '3%', right: '4%', bottom: '5%', top: '20%', containLabel: true },\r\n                legend: { data: [{name:'到期数量 (台)', icon:'rect'}], itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 10, color: '#64748b' }, top: 0, right: 0 },\r\n                xAxis: { type: 'category', data: maintenance.labels, axisLine: { show: false }, axisTick: { show: false }, axisLabel: { color: '#64748b', fontSize: 10 } },\r\n                yAxis: { type: 'value', min: 0, max: maxMaintenance + 2, interval: 1, splitLine: { lineStyle: { type: 'dashed', color: '#f1f5f9' } }, axisLabel: { color: '#64748b', fontSize: 10 } },\r\n                series: [{\r\n                    name: '到期数量 (台)', type: 'bar', barWidth: '40%',\r\n                    itemStyle: { color: '#3b82f6', borderRadius: [2, 2, 0, 0] },\r\n                    data: maintenance.values,\r\n                    label: { show: true, position: 'top', fontSize: 10, color: '#334155', fontWeight: 'bold' }\r\n                }]\r\n            });\r\n\r\n            // 窗口调整时重绘图表\r\n            window.addEventListener('resize', function() {\r\n                trendChart.resize(); pieChart.resize(); barChart.resize();\r\n            });\r\n        });" },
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
        ::-webkit-scrollbar-thumb { background: #cbd5e1; border-radius: 4px; }
        ::-webkit-scrollbar-track { background: transparent; }
        
        /* 表格样式 */
        .custom-table th { background-color: #f8fafc; color: #64748b; font-weight: 600; text-align: left; padding: 12px 16px; font-size: 13px; border-bottom: 1px solid #e2e8f0; }
        .custom-table td { padding: 12px 16px; font-size: 13px; color: #334155; border-bottom: 1px solid #f1f5f9; }
        .custom-table tr:hover td { background-color: #f8fafc; }
        
        /* 侧边栏生命周期进度条连线 */
        .lifecycle-line { position: absolute; top: 12px; left: 50%; width: 100%; height: 2px; background-color: #e2e8f0; z-index: 0; }
        .lifecycle-line.active { background-color: #2563eb; }
        
        /* 侧边栏记录时间轴连线 */
        .record-line::before {
            content: ''; position: absolute; left: 3px; top: 16px; bottom: -8px; width: 2px; background-color: #e2e8f0; z-index: 0;
        }
        .record-item:last-child .record-line::before { display: none; }
        .filter-active { box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.08); border-color: #2563eb !important; }
</style>
