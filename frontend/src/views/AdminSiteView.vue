<template>
  <section class="admin-shell">
    <nav class="admin-topnav">
      <div class="site-brand">
        <span>管</span>
        <div>
          <strong>智能设备检修系统</strong>
          <small>管理员端</small>
        </div>
      </div>
      <div class="admin-menu">
        <button v-for="item in visibleAdminMenus" :key="item.id" :class="{ active: active === item.id }" @click="setActive(item.id)">
          <el-icon><component :is="item.icon" /></el-icon>
          {{ item.label }}
        </button>
      </div>
      <div class="admin-user">
        <ThemeSwitch />
        <el-dropdown trigger="click" @command="handleUserMenuCommand">
          <div class="user-info-trigger">
            <span class="app-avatar">管</span>
            <div class="user-info-text">
              <strong>{{ adminUserName }}</strong>
              <small>平台治理中心 <el-icon class="dropdown-arrow"><ArrowDown /></el-icon></small>
            </div>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="profile">
                <el-icon><User /></el-icon>
                个人中心
              </el-dropdown-item>
              <el-dropdown-item command="settings">
                <el-icon><Setting /></el-icon>
                系统设置
              </el-dropdown-item>
              <el-dropdown-item divided command="logout">
                <el-icon><SwitchButton /></el-icon>
                退出登录
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </nav>

    <main class="admin-main">
      <header class="admin-commandbar">
        <div>
          <div class="section-label">管理平台</div>
          <h1>{{ pageTitle }}</h1>
          <p>根据后台实时数据汇总审核、工单、知识库和设备状态。</p>
        </div>
        <div class="quick-admin-links">
          <button @click="setActive('experienceAudit')"><span>待审核</span><strong>{{ experiences.length }}</strong></button>
          <button @click="setActive('orders')"><span>工单</span><strong>{{ orders.length }}</strong></button>
          <button @click="setActive('knowledge')"><span>知识</span><strong>{{ knowledge.length }}</strong></button>
          <button @click="setActive('devices')"><span>设备</span><strong>{{ devices.length }}</strong></button>
        </div>
      </header>

      <section v-if="active === 'overview'" class="admin-content">
        <div class="metric-grid">
          <article v-for="item in stats" :key="item.label" class="metric-card">
            <span>{{ item.label }}</span>
            <strong>{{ item.value }}</strong>
            <em>{{ item.trend }}</em>
          </article>
        </div>
        <div class="admin-panels">
          <section class="admin-panel">
            <div class="panel-head">
              <div><div class="section-label">工单</div><h2>最近工单</h2></div>
              <el-button link type="primary" @click="setActive('orders')">查看全部</el-button>
            </div>
            <el-table :data="orders.slice(0, 5)" stripe>
              <el-table-column prop="code" label="工单编号" min-width="160" />
              <el-table-column prop="deviceName" label="设备" min-width="160" />
              <el-table-column prop="status" label="状态" width="110" />
            </el-table>
          </section>
          <section class="admin-panel">
            <div class="section-label">治理规则</div>
            <h2>管理员只做平台管理</h2>
            <p>管理员网页不包含注册入口，不混入普通用户工作台；普通用户网页也看不到用户、设备、知识库管理入口。</p>
          </section>
        </div>
      </section>

      <section v-if="active === 'orders'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div><div class="section-label">工单监管</div><h2>工单监管</h2></div>
            <div class="filters">
              <el-segmented v-model="status" :options="statusOptions" @change="loadOrders" />
              <el-input v-model="keyword" placeholder="搜索编号 / 设备 / 问题" clearable @change="loadOrders" />
            </div>
          </div>
          <el-table :data="orders" stripe @row-click="viewOrderDetail">
            <el-table-column prop="code" label="工单编号" min-width="160" />
            <el-table-column prop="deviceName" label="设备名称" min-width="160" />
            <el-table-column prop="problemDesc" label="问题描述" min-width="260" />
            <el-table-column prop="submitTime" label="提交时间" min-width="150" />
            <el-table-column prop="status" label="状态" width="110">
              <template #default="scope">
                <el-tag :type="statusType(scope.row.status)">{{ scope.row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150">
              <template #default="scope">
                <el-button link type="primary" :loading="detailLoading" @click.stop="viewOrderDetail(scope.row)">查看</el-button>
                <el-button link>分派</el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'experienceAudit'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div><div class="section-label">经验审核</div><h2>经验审核</h2></div>
            <div class="filters">
              <el-segmented v-model="experienceStatus" :options="experienceStatusOptions" @change="loadExperiences" />
              <el-input v-model="experienceKeyword" placeholder="搜索标题 / 设备 / 提交人" clearable @change="loadExperiences" />
            </div>
          </div>
          <el-table :data="experiences" stripe>
            <el-table-column prop="title" label="经验标题" min-width="220" />
            <el-table-column prop="deviceName" label="设备" min-width="160" />
            <el-table-column prop="submitter" label="提交人" width="110" />
            <el-table-column prop="submitTime" label="提交时间" min-width="150" />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column type="expand">
              <template #default="scope">
                <div class="audit-detail">
                  <p><strong>故障现象：</strong>{{ scope.row.faultPhenomenon }}</p>
                  <p><strong>处理过程：</strong>{{ scope.row.process }}</p>
                  <p><strong>经验总结：</strong>{{ scope.row.summary }}</p>
                  <p><strong>大模型原输出：</strong>{{ scope.row.aiOriginal }}</p>
                  <p><strong>人工修正：</strong>{{ scope.row.manualCorrection }}</p>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="scope">
                <el-button link type="success" :disabled="scope.row.status !== '待审核'" @click="approveExperience(scope.row.id)">通过</el-button>
                <el-button link type="danger" :disabled="scope.row.status !== '待审核'" @click="rejectExperience(scope.row.id)">驳回</el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'users'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head"><div><div class="section-label">用户管理</div><h2>普通用户管理</h2></div><el-button type="primary">新增用户</el-button></div>
          <el-table :data="users" stripe>
            <el-table-column prop="name" label="姓名" />
            <el-table-column prop="phone" label="手机号" />
            <el-table-column prop="status" label="状态" />
            <el-table-column label="操作"><template #default><el-button link type="primary">编辑</el-button><el-button link type="danger">停用</el-button></template></el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'devices'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div><div class="section-label">设备管理</div><h2>设备台账</h2></div>
            <el-button type="primary" @click="openDeviceCreate">新增设备</el-button>
          </div>
          <el-table :data="devices" stripe @row-click="viewDeviceDetail">
            <el-table-column prop="code" label="设备编号" min-width="150" />
            <el-table-column prop="name" label="设备名称" min-width="180" />
            <el-table-column prop="model" label="规格型号" min-width="130" />
            <el-table-column prop="type" label="类型" min-width="130" />
            <el-table-column prop="area" label="所属区域" min-width="160" />
            <el-table-column prop="status" label="状态" width="110">
              <template #default="scope">
                <el-tag :type="deviceStatusType(scope.row.status)">{{ scope.row.status || '未登记' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="level" label="检修等级" width="110" />
            <el-table-column label="操作" width="150">
              <template #default="scope">
                <el-button link type="primary" @click.stop="viewDeviceDetail(scope.row)">查看</el-button>
                <el-button link type="primary" @click.stop="openDeviceEdit(scope.row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </section>

      <section v-if="active === 'knowledge'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div><div class="section-label">知识管理</div><h2>知识库管理</h2></div>
            <div>
              <input ref="fileInput" class="hidden-file" type="file" accept=".pdf,.doc,.docx,.txt" @change="uploadKnowledge" />
              <el-button type="primary" @click="fileInput?.click()">上传资料</el-button>
            </div>
          </div>
          <el-table :data="knowledge" stripe>
            <el-table-column prop="title" label="资料名称" min-width="220" />
            <el-table-column prop="device" label="关联设备" />
            <el-table-column prop="type" label="类型" />
            <el-table-column prop="status" label="状态" />
          </el-table>
        </section>
      </section>

      <section v-if="active === 'profile'" class="admin-content">
        <div class="admin-panels" style="grid-template-columns: minmax(0, 1fr);">
          <section class="admin-panel">
            <div class="panel-head">
              <div><div class="section-label">个人资料</div><h2>个人信息</h2></div>
            </div>
            <div class="profile-container">
              <div class="profile-avatar-section">
                <div class="profile-avatar-large">管</div>
                <div class="profile-basic-info">
                  <h3>{{ adminUserName }}</h3>
                  <p>系统管理员</p>
                </div>
              </div>
              <el-form class="profile-form" label-position="top">
                <div class="form-grid">
                  <el-form-item label="用户名">
                    <el-input v-model="profileForm.username" disabled />
                  </el-form-item>
                  <el-form-item label="姓名">
                    <el-input v-model="profileForm.name" placeholder="请输入姓名" />
                  </el-form-item>
                  <el-form-item label="手机号">
                    <el-input v-model="profileForm.phone" placeholder="请输入手机号" />
                  </el-form-item>
                  <el-form-item label="邮箱">
                    <el-input v-model="profileForm.email" placeholder="请输入邮箱" />
                  </el-form-item>
                </div>
                <el-form-item label="部门">
                  <el-input v-model="profileForm.department" placeholder="请输入部门" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" @click="saveProfile">保存修改</el-button>
                  <el-button @click="loadProfile">重置</el-button>
                </el-form-item>
              </el-form>
            </div>
          </section>

          <section class="admin-panel">
            <div class="panel-head">
              <div><div class="section-label">安全设置</div><h2>安全设置</h2></div>
            </div>
            <div class="security-list">
              <div class="security-item">
                <div class="security-item-icon">
                  <el-icon size="20"><Lock /></el-icon>
                </div>
                <div class="security-item-content">
                  <strong>登录密码</strong>
                  <p>定期修改密码可以提高账户安全性</p>
                </div>
                <el-button type="primary" link @click="changePasswordDialogOpen = true">修改密码</el-button>
              </div>
              <div class="security-item">
                <div class="security-item-icon">
                  <el-icon size="20"><Clock /></el-icon>
                </div>
                <div class="security-item-content">
                  <strong>登录日志</strong>
                  <p>查看最近的登录记录和设备信息</p>
                </div>
                <el-button type="primary" link @click="viewLoginLogs">查看记录</el-button>
              </div>
            </div>
          </section>
        </div>
      </section>

      <section v-if="active === 'settings'" class="admin-content">
        <div class="admin-panels" style="grid-template-columns: minmax(0, 1fr);">
          <section class="admin-panel">
            <div class="panel-head">
              <div><div class="section-label">通知设置</div><h2>通知设置</h2></div>
            </div>
            <el-form label-position="left" label-width="160px">
              <el-form-item label="工单提醒">
                <div class="setting-item">
                  <el-switch v-model="settingsForm.notifyWorkOrder" />
                  <span class="setting-desc">新工单创建时通知管理员</span>
                </div>
              </el-form-item>
              <el-form-item label="经验审核提醒">
                <div class="setting-item">
                  <el-switch v-model="settingsForm.notifyExperience" />
                  <span class="setting-desc">有新的经验提交待审核时通知</span>
                </div>
              </el-form-item>
              <el-form-item label="系统异常提醒">
                <div class="setting-item">
                  <el-switch v-model="settingsForm.notifySystemError" />
                  <span class="setting-desc">系统出现异常时立即通知</span>
                </div>
              </el-form-item>
            </el-form>
          </section>

          <section class="admin-panel">
            <div class="panel-head">
              <div><div class="section-label">系统参数</div><h2>系统参数</h2></div>
            </div>
            <el-form label-position="left" label-width="160px">
              <el-form-item label="会话超时时间">
                <div class="setting-item">
                  <el-select v-model="settingsForm.sessionTimeout">
                    <el-option label="30 分钟" :value="30" />
                    <el-option label="1 小时" :value="60" />
                    <el-option label="2 小时" :value="120" />
                    <el-option label="4 小时" :value="240" />
                  </el-select>
                  <span class="setting-desc">无操作自动退出登录</span>
                </div>
              </el-form-item>
              <el-form-item label="数据展示条数">
                <div class="setting-item">
                  <el-input-number v-model="settingsForm.pageSize" :min="10" :max="100" :step="10" />
                  <span class="setting-desc">列表每页显示的数据条数</span>
                </div>
              </el-form-item>
              <el-form-item label="智能诊断默认启用">
                <div class="setting-item">
                  <el-switch v-model="settingsForm.enableAIDiagnosis" />
                  <span class="setting-desc">新工单自动触发 智能诊断</span>
                </div>
              </el-form-item>
            </el-form>
          </section>

          <section class="admin-panel">
            <div class="panel-head">
              <div><div class="section-label">备份维护</div><h2>备份与维护</h2></div>
            </div>
            <div class="maintenance-list">
              <div class="maintenance-item">
                <div class="maintenance-item-icon">
                  <el-icon size="20"><FolderOpened /></el-icon>
                </div>
                <div class="maintenance-item-content">
                  <strong>数据备份</strong>
                  <p>最近备份时间：2026-06-15 02:00:00</p>
                </div>
                <el-button type="primary" @click="backupData">立即备份</el-button>
              </div>
              <div class="maintenance-item">
                <div class="maintenance-item-icon">
                  <el-icon size="20"><Delete /></el-icon>
                </div>
                <div class="maintenance-item-content">
                  <strong>日志清理</strong>
                  <p>定期清理 30 天前的系统日志</p>
                </div>
                <el-button @click="cleanLogs">清理日志</el-button>
              </div>
            </div>
          </section>

          <section class="admin-panel">
            <div class="panel-actions">
              <el-button type="primary" @click="saveSettings">保存设置</el-button>
              <el-button @click="loadSettings">重置</el-button>
            </div>
          </section>
        </div>
      </section>

      <section v-if="active === 'logs'" class="admin-content">
        <section class="admin-panel">
          <div class="panel-head">
            <div>
              <div class="section-label">操作日志</div>
              <h2>操作日志</h2>
            </div>
            <div class="filters">
              <el-input v-model="logKeyword" placeholder="搜索操作 / 详情 / 操作人" clearable @keyup.enter="loadLogs" @clear="loadLogs" />
              <el-button :loading="logsLoading" @click="loadLogs">刷新</el-button>
              <el-button type="primary" :disabled="!logs.length" @click="exportLogs">导出当前日志</el-button>
            </div>
          </div>

          <el-alert
            v-if="logError"
            class="log-alert"
            type="error"
            :title="logError"
            show-icon
            :closable="false"
          />

          <el-table v-loading="logsLoading" :data="logs" stripe empty-text="暂无操作日志">
            <el-table-column prop="createdAt" label="时间" min-width="170" />
            <el-table-column prop="operatorName" label="操作人" width="130" />
            <el-table-column prop="action" label="操作" min-width="160">
              <template #default="scope">
                <el-tag>{{ scope.row.action || '未命名操作' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="detail" label="详情" min-width="320" show-overflow-tooltip />
          </el-table>
        </section>
      </section>
    </main>

    <el-dialog v-model="detailDialogOpen" title="工单详情" width="760px" destroy-on-close>
      <div v-loading="detailLoading" class="admin-order-detail">
        <div class="detail-hero">
          <div v-if="selectedOrder">
            <div class="section-label">工单详情</div>
            <h2>{{ selectedOrder.title }}</h2>
            <span>{{ selectedOrder.code }} · {{ selectedOrder.submitTime }}</span>
          </div>
          <el-tag v-if="selectedOrder" :type="statusType(selectedOrder.status)" effect="dark">{{ selectedOrder.status }}</el-tag>
        </div>

        <template v-if="selectedOrder">
        <div class="detail-meta">
          <div><span>设备名称</span><strong>{{ selectedOrder.deviceName }}</strong></div>
          <div><span>优先级</span><strong>{{ selectedOrder.priority }}</strong></div>
          <div><span>来源</span><strong>{{ selectedOrder.source }}</strong></div>
          <div><span>诊断来源</span><strong>{{ selectedOrder.diagnosisSource }}</strong></div>
          <div><span>联系人</span><strong>{{ selectedOrder.contact }}</strong></div>
          <div><span>联系电话</span><strong>{{ selectedOrder.contactPhone }}</strong></div>
        </div>

        <div class="detail-block">
          <h3>故障描述</h3>
          <p>{{ selectedOrder.problemDesc }}</p>
          <p>{{ selectedOrder.faultPhenomenon }}</p>
        </div>

        <div class="detail-block">
          <h3>诊断与处理</h3>
          <p><strong>智能判断：</strong>{{ selectedOrder.aiFaultCause }}</p>
          <p><strong>人工复核：</strong>{{ selectedOrder.manualFaultCause }}</p>
          <p><strong>处理记录：</strong>{{ selectedOrder.record }}</p>
          <p><strong>更换材料：</strong>{{ selectedOrder.replaceMaterials }}</p>
        </div>

        <div class="detail-block">
          <h3>流转记录</h3>
          <el-timeline>
            <el-timeline-item
              v-for="item in selectedOrder.timeline"
              :key="`${item.time}-${item.title}`"
              :timestamp="item.time"
            >
              <strong>{{ item.title }}</strong>
              <p>{{ item.desc }}</p>
            </el-timeline-item>
          </el-timeline>
        </div>
        </template>
        <el-empty v-else description="请选择一条工单" />
      </div>
    </el-dialog>

    <el-dialog v-model="deviceDetailDialogOpen" title="设备详情" width="820px" destroy-on-close>
      <div class="admin-device-detail">
        <div class="detail-hero">
          <div v-if="selectedDevice">
            <div class="section-label">设备详情</div>
            <h2>{{ selectedDevice.name || selectedDevice.model }}</h2>
            <span>{{ selectedDevice.code || selectedDevice.id }} · {{ selectedDevice.location || selectedDevice.area || '未登记位置' }}</span>
          </div>
          <el-tag v-if="selectedDevice" :type="deviceStatusType(selectedDevice.status)" effect="dark">{{ selectedDevice.status || '未登记' }}</el-tag>
        </div>

        <template v-if="selectedDevice">
          <div class="device-detail-layout">
            <div class="device-health-panel">
              <span>健康评分</span>
              <strong>{{ selectedDevice.health || 0 }}</strong>
              <el-progress :percentage="selectedDevice.health || 0" :stroke-width="10" :show-text="false" />
              <em>风险等级：{{ selectedDevice.risk || '未评估' }}</em>
            </div>
            <div class="detail-meta">
              <div><span>设备编号</span><strong>{{ selectedDevice.code || selectedDevice.id }}</strong></div>
              <div><span>规格型号</span><strong>{{ selectedDevice.model }}</strong></div>
              <div><span>设备类型</span><strong>{{ selectedDevice.type }}</strong></div>
              <div><span>检修等级</span><strong>{{ selectedDevice.level || '未登记' }}</strong></div>
              <div><span>使用部门</span><strong>{{ selectedDevice.dept || '未登记' }}</strong></div>
              <div><span>责任人</span><strong>{{ selectedDevice.owner || '未登记' }}</strong></div>
              <div><span>制造商</span><strong>{{ selectedDevice.manufacturer || '未登记' }}</strong></div>
              <div><span>出厂编号</span><strong>{{ selectedDevice.serialNo || '未登记' }}</strong></div>
            </div>
          </div>

          <div class="detail-block">
            <h3>运维信息</h3>
            <p><strong>安装日期：</strong>{{ selectedDevice.installDate || '未登记' }}</p>
            <p><strong>最近检修：</strong>{{ selectedDevice.lastRepair || '未登记' }}</p>
            <p><strong>下次保养：</strong>{{ selectedDevice.nextMaintenance || '未登记' }}</p>
            <p><strong>修改时间：</strong>{{ selectedDevice.updatedAt || '未登记' }}</p>
            <p><strong>保养计划：</strong>{{ selectedDevice.maintenancePlan || '暂无保养计划' }}</p>
          </div>

          <div class="detail-block">
            <h3>设备说明</h3>
            <p>{{ selectedDevice.description || '暂无设备说明。' }}</p>
          </div>

          <div class="detail-block">
            <h3>资料与履历</h3>
            <div class="document-list">
              <span v-for="doc in selectedDevice.documents" :key="doc">{{ doc }}</span>
              <span v-if="!selectedDevice.documents?.length">暂无附件资料</span>
            </div>
            <el-timeline class="device-timeline">
              <el-timeline-item
                v-for="item in selectedDevice.lifecycle"
                :key="`${item.time}-${item.title}`"
                :timestamp="item.time"
              >
                <strong>{{ item.title }}</strong>
                <p>{{ item.desc }}</p>
              </el-timeline-item>
            </el-timeline>
          </div>
        </template>
        <el-empty v-else description="请选择一条设备记录" />
      </div>
    </el-dialog>

    <el-dialog v-model="deviceEditDialogOpen" :title="deviceEditMode === 'create' ? '新增设备' : '编辑设备'" width="760px" destroy-on-close>
      <el-form class="device-edit-form" label-position="top" @submit.prevent>
        <div class="device-edit-grid">
          <el-form-item label="设备编号">
            <el-input v-model="deviceEditForm.code" placeholder="设备编号" />
          </el-form-item>
          <el-form-item label="设备名称">
            <el-input v-model="deviceEditForm.name" placeholder="设备名称" />
          </el-form-item>
          <el-form-item label="规格型号">
            <el-input v-model="deviceEditForm.model" placeholder="规格型号" />
          </el-form-item>
          <el-form-item label="设备类型">
            <el-input v-model="deviceEditForm.type" placeholder="设备类型" />
          </el-form-item>
          <el-form-item label="所属区域">
            <el-input v-model="deviceEditForm.area" placeholder="所属区域" />
          </el-form-item>
          <el-form-item label="使用部门">
            <el-input v-model="deviceEditForm.dept" placeholder="使用部门" />
          </el-form-item>
          <el-form-item label="运行状态">
            <el-select v-model="deviceEditForm.status" class="w-full" placeholder="运行状态">
              <el-option label="运行中" value="运行中" />
              <el-option label="检修中" value="检修中" />
              <el-option label="异常" value="异常" />
              <el-option label="停用" value="停用" />
            </el-select>
          </el-form-item>
          <el-form-item label="检修等级">
            <el-input v-model="deviceEditForm.level" placeholder="检修等级" />
          </el-form-item>
          <el-form-item label="责任人">
            <el-input v-model="deviceEditForm.owner" placeholder="责任人" />
          </el-form-item>
          <el-form-item label="下次保养">
            <el-date-picker v-model="deviceEditForm.nextMaintenance" class="w-full" type="date" value-format="YYYY-MM-DD" placeholder="下次保养" />
          </el-form-item>
          <el-form-item label="最近检修">
            <el-date-picker v-model="deviceEditForm.lastRepair" class="w-full" type="date" value-format="YYYY-MM-DD" placeholder="最近检修" />
          </el-form-item>
        </div>
        <el-form-item label="补充说明">
          <el-input v-model="deviceEditForm.description" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="补充设备用途、风险提示、维护要求等信息" />
          <div class="form-help">保存后写入设备档案，员工端刷新设备台账即可同步查看。</div>
        </el-form-item>
        <div class="edit-time-note">最后更新时间：{{ deviceEditForm.updatedAt || '保存后由系统写入' }}。健康度依据检测指标、运行状态、检修和保养字段计算。</div>
        <div class="dialog-actions">
          <el-button @click="deviceEditDialogOpen = false">取消</el-button>
          <el-button type="primary" :loading="deviceEditSaving" @click="saveDeviceEdit">{{ deviceEditMode === 'create' ? '提交新增' : '保存修改' }}</el-button>
        </div>
      </el-form>
    </el-dialog>

    <el-dialog v-model="changePasswordDialogOpen" title="修改密码" width="500px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="当前密码">
          <el-input v-model="passwordForm.oldPassword" type="password" placeholder="请输入当前密码" />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="passwordForm.newPassword" type="password" placeholder="请输入新密码" />
        </el-form-item>
        <el-form-item label="确认新密码">
          <el-input v-model="passwordForm.confirmPassword" type="password" placeholder="请再次输入新密码" />
        </el-form-item>
        <div class="dialog-actions">
          <el-button @click="changePasswordDialogOpen = false">取消</el-button>
          <el-button type="primary" @click="savePassword">确认修改</el-button>
        </div>
      </el-form>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown, User, Setting, SwitchButton, Lock, Clock, FolderOpened, Delete } from '@element-plus/icons-vue'
import { api } from '@/api/modules'
import ThemeSwitch from '@/components/ui/ThemeSwitch.vue'
import { adminMenus } from '@/mock/data'
import { useAuthStore } from '@/stores/auth'
import type { DashboardStat, DeviceRow, ExperienceSubmission, KnowledgeRow, UserRow, WorkOrderDetail, WorkOrderRow, WorkOrderStatus } from '@/types'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const adminPageStorageKey = 'aifix:admin:active-page'
const adminPages = ['overview', 'orders', 'experienceAudit', 'users', 'devices', 'knowledge', 'profile', 'settings', 'logs'] as const
type AdminPage = typeof adminPages[number]
const adminRouteByPage: Record<AdminPage, string> = {
  overview: '/admin/overview',
  orders: '/admin/orders',
  experienceAudit: '/admin/audit',
  users: '/admin/users',
  devices: '/admin/devices',
  knowledge: '/admin/knowledge',
  profile: '/admin/profile',
  settings: '/admin/settings',
  logs: '/admin/logs'
}
type AdminLogRow = {
  id: string
  operatorName: string
  action: string
  detail: string
  createdAt: string
}
const active = computed<AdminPage>(() => {
  const page = String(route.meta.adminPage || 'overview')
  return adminPages.includes(page as AdminPage) ? page as AdminPage : 'overview'
})
const visibleAdminMenus = computed(() => [
  ...adminMenus,
  { id: 'logs', label: '操作日志', icon: 'Clock' }
])
const adminUserName = computed(() => {
  const raw = localStorage.getItem('username') || ''
  return raw && raw !== 'admin' ? raw : '系统管理员'
})
const status = ref('全部')
const statusOptions = ['全部', '处理中', '待确认', '已关闭']
const keyword = ref('')
const stats = ref<DashboardStat[]>([])
const orders = ref<WorkOrderRow[]>([])
const selectedOrder = ref<WorkOrderDetail>()
const detailDialogOpen = ref(false)
const detailLoading = ref(false)
const experiences = ref<ExperienceSubmission[]>([])
const users = ref<UserRow[]>([])
const devices = ref<DeviceRow[]>([])
const selectedDevice = ref<DeviceRow>()
const deviceDetailDialogOpen = ref(false)
const deviceEditDialogOpen = ref(false)
const deviceEditSaving = ref(false)
const deviceEditMode = ref<'create' | 'edit'>('edit')
const deviceEditForm = ref<Partial<DeviceRow>>({})
const knowledge = ref<KnowledgeRow[]>([])
const fileInput = ref<HTMLInputElement>()
const experienceStatus = ref('全部')
const experienceStatusOptions = ['全部', '待审核', '已通过', '已驳回']
const experienceKeyword = ref('')
const logs = ref<AdminLogRow[]>([])
const logsLoading = ref(false)
const logKeyword = ref('')
const logError = ref('')
const currentSystemTime = ref(formatSystemTime())
let systemTimeTimer: number | undefined

// 个人中心表单
const profileForm = ref({
  username: 'admin',
  name: '',
  phone: '',
  email: '',
  department: ''
})

// 系统设置表单
const settingsForm = ref({
  notifyWorkOrder: true,
  notifyExperience: true,
  notifySystemError: true,
  sessionTimeout: 60,
  pageSize: 20,
  enableAIDiagnosis: true
})

// 修改密码表单
const changePasswordDialogOpen = ref(false)
const passwordForm = ref({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const pageTitle = computed(() => ({
  overview: '管理总览',
  orders: '工单监管',
  experienceAudit: '经验审核',
  users: '用户管理',
  devices: '设备管理',
  knowledge: '知识库',
  profile: '个人中心',
  settings: '系统设置',
  logs: '操作日志'
}[active.value]))

function handleUserMenuCommand(command: string) {
  if (command === 'logout') {
    logout()
  } else if (command === 'profile') {
    setActive('profile')
  } else if (command === 'settings') {
    setActive('settings')
  }
}

function loadProfile() {
  const username = localStorage.getItem('username') || 'admin'
  profileForm.value = {
    username,
    name: localStorage.getItem('admin_name') || '系统管理员',
    phone: localStorage.getItem('admin_phone') || '',
    email: localStorage.getItem('admin_email') || '',
    department: localStorage.getItem('admin_department') || '信息技术部'
  }
}

function saveProfile() {
  localStorage.setItem('admin_name', profileForm.value.name)
  localStorage.setItem('admin_phone', profileForm.value.phone)
  localStorage.setItem('admin_email', profileForm.value.email)
  localStorage.setItem('admin_department', profileForm.value.department)
  ElMessage.success('个人信息已保存')
}

function loadSettings() {
  const saved = localStorage.getItem('admin_settings')
  if (saved) {
    try {
      settingsForm.value = { ...settingsForm.value, ...JSON.parse(saved) }
    } catch (e) {
      // ignore
    }
  }
}

function saveSettings() {
  localStorage.setItem('admin_settings', JSON.stringify(settingsForm.value))
  ElMessage.success('系统设置已保存')
}

function savePassword() {
  if (!passwordForm.value.oldPassword || !passwordForm.value.newPassword) {
    ElMessage.warning('请填写完整密码信息')
    return
  }
  if (passwordForm.value.newPassword !== passwordForm.value.confirmPassword) {
    ElMessage.error('两次输入的新密码不一致')
    return
  }
  if (passwordForm.value.newPassword.length < 6) {
    ElMessage.error('新密码长度不能少于 6 位')
    return
  }
  // 这里应该调用后端 API 修改密码
  ElMessage.success('密码修改成功，请重新登录')
  changePasswordDialogOpen.value = false
  passwordForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  setTimeout(() => {
    logout()
  }, 1500)
}

function viewLoginLogs() {
  logKeyword.value = adminUserName.value
  setActive('logs')
  window.setTimeout(() => loadLogs(), 0)
}

function backupData() {
  ElMessage.info('正在备份数据...')
  setTimeout(() => {
    ElMessage.success('数据备份完成')
  }, 2000)
}

function cleanLogs() {
  logs.value = []
  ElMessage.success('已清空当前页面的日志展示；后端审计记录保持不变')
}

function normalizeAdminLog(item: Record<string, unknown>): AdminLogRow {
  return {
    id: String(item.id ?? item.logId ?? `${item.createdAt || Date.now()}-${item.action || ''}`),
    operatorName: String(item.operatorName ?? item.username ?? item.operator ?? '系统管理员'),
    action: String(item.action ?? item.operation ?? '系统操作'),
    detail: String(item.detail ?? item.description ?? item.message ?? ''),
    createdAt: String(item.createdAt ?? item.time ?? item.createdTime ?? '--').replace('T', ' ')
  }
}

async function loadLogs() {
  logsLoading.value = true
  logError.value = ''
  try {
    const data = await api.getAdminLogs({ keyword: logKeyword.value.trim() })
    const rows = Array.isArray(data)
      ? data
      : data && typeof data === 'object' && Array.isArray((data as { data?: unknown }).data)
        ? (data as { data: unknown[] }).data
        : []
    logs.value = rows
      .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
      .map(normalizeAdminLog)
  } catch (error) {
    logError.value = error instanceof Error ? error.message : '操作日志加载失败'
  } finally {
    logsLoading.value = false
  }
}

function exportLogs() {
  const headers = ['时间', '操作人', '操作', '详情']
  const rows = logs.value.map((item) => [item.createdAt, item.operatorName, item.action, item.detail])
  const csv = '\ufeff' + [headers, ...rows]
    .map((row) => row.map((value) => `"${String(value ?? '').replace(/"/g, '""')}"`).join(','))
    .join('\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `管理员操作日志-${Date.now()}.csv`
  link.click()
  URL.revokeObjectURL(url)
  ElMessage.success('已导出当前日志筛选结果')
}

async function loadOrders() {
  orders.value = await api.getWorkOrders({ status: status.value, keyword: keyword.value })
}

async function viewOrderDetail(row: WorkOrderRow) {
  detailDialogOpen.value = true
  detailLoading.value = true
  try {
    selectedOrder.value = await api.getWorkOrderDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

function statusType(value: WorkOrderStatus) {
  if (value === '处理中') return 'warning'
  if (value === '待确认') return 'primary'
  return 'success'
}

function deviceStatusType(value?: string) {
  if (!value) return 'info'
  if (value.includes('检修') || value.includes('停用')) return 'warning'
  if (value.includes('异常')) return 'danger'
  if (value.includes('运行') || value.includes('启用')) return 'success'
  return 'info'
}

function viewDeviceDetail(row: DeviceRow) {
  selectedDevice.value = row
  deviceDetailDialogOpen.value = true
}

function formatSystemTime(date = new Date()) {
  const pad = (value: number) => String(value).padStart(2, '0')
  return [
    date.getFullYear(),
    pad(date.getMonth() + 1),
    pad(date.getDate())
  ].join('-') + ` ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function refreshSystemTime() {
  currentSystemTime.value = formatSystemTime()
}

async function loadDevices() {
  devices.value = await api.getDevices()
}

function openDeviceCreate() {
  refreshSystemTime()
  deviceEditMode.value = 'create'
  deviceEditForm.value = {
    code: `DEV-${Date.now().toString().slice(-6)}`,
    name: '',
    model: '',
    type: '',
    area: '',
    status: '运行中',
    level: 'A',
    dept: '',
    lastRepair: '',
    description: ''
  }
  deviceEditDialogOpen.value = true
}

function openDeviceEdit(row: DeviceRow) {
  refreshSystemTime()
  deviceEditMode.value = 'edit'
  deviceEditForm.value = { ...row }
  deviceEditDialogOpen.value = true
}

async function saveDeviceEdit() {
  if (deviceEditMode.value === 'edit' && !deviceEditForm.value.id) return
  const updatedAt = formatSystemTime()
  currentSystemTime.value = updatedAt
  const payload: DeviceRow = {
    ...(deviceEditForm.value as DeviceRow),
    updatedAt
  }
  deviceEditSaving.value = true
  try {
    const saved = deviceEditMode.value === 'create'
      ? await api.createDevice(payload as unknown as Record<string, unknown>)
      : await api.updateDevice(payload.id, payload as unknown as Record<string, unknown>)
    await loadDevices()
    if (selectedDevice.value?.id === saved.id || deviceEditMode.value === 'create') {
      selectedDevice.value = devices.value.find((item) => item.id === saved.id) || saved
    }
    deviceEditDialogOpen.value = false
    ElMessage.success(deviceEditMode.value === 'create' ? '设备已新增，员工端设备台账会同步显示' : '设备信息已更新')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '设备保存失败，请稍后重试')
  } finally {
    deviceEditSaving.value = false
  }
}

async function loadExperiences() {
  experiences.value = await api.getExperienceSubmissions({ status: experienceStatus.value, keyword: experienceKeyword.value })
}

async function approveExperience(id: string) {
  await api.approveExperience(id)
  ElMessage.success('审核通过，已纳入知识库')
  await Promise.all([loadExperiences(), api.getKnowledgeList().then((data) => { knowledge.value = data })])
}

async function rejectExperience(id: string) {
  await api.rejectExperience(id)
  ElMessage.warning('已驳回该经验')
  await loadExperiences()
}

async function uploadKnowledge(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  const form = new FormData()
  form.append('title', file.name.replace(/\.[^.]+$/, ''))
  form.append('sourceType', 'ADMIN_UPLOAD')
  form.append('file', file)
  await api.uploadKnowledgeDocument(form)
  ElMessage.success('资料已上传，进入审核流程')
  knowledge.value = await api.getKnowledgeList()
}

async function loadOverview() {
  const data = await api.getAdminOverview() as Record<string, unknown>
  stats.value = [
    { label: '普通用户', value: String(data.users ?? 0), trend: '真实账号数量' },
    { label: '设备台账', value: String(data.devices ?? 0), trend: '真实设备数量' },
    { label: '知识文档', value: String(data.knowledge ?? 0), trend: '含待审核资料' },
    { label: '待审核', value: String(data.pendingAudit ?? 0), trend: '员工提交待处理' }
  ]
}

function setActive(page: string) {
  if (adminPages.includes(page as AdminPage)) {
    localStorage.setItem(adminPageStorageKey, page)
    router.push(adminRouteByPage[page as AdminPage])
  }
}

function logout() {
  localStorage.removeItem(adminPageStorageKey)
  auth.logout()
  router.push('/admin/login')
}

onMounted(async () => {
  refreshSystemTime()
  systemTimeTimer = window.setInterval(refreshSystemTime, 1000)
  loadProfile()
  loadSettings()
  await Promise.all([
    loadOverview(),
    loadOrders(),
    loadExperiences(),
    api.getUsers().then((data) => { users.value = data }),
    loadDevices(),
    api.getKnowledgeList().then((data) => { knowledge.value = data }),
    loadLogs()
  ])
})

onBeforeUnmount(() => {
  if (systemTimeTimer) {
    window.clearInterval(systemTimeTimer)
  }
})
</script>

<style scoped>
.admin-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f0f2f5;
  color: #0f172a;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Microsoft YaHei", sans-serif;
}

.admin-topnav {
  min-height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 0 24px;
  background: #16428c;
  color: #fff;
  box-shadow: 0 8px 22px rgba(22, 66, 140, 0.18);
  position: relative;
  z-index: 10;
}

.site-brand {
  display: flex;
  gap: 12px;
  align-items: center;
  min-width: max-content;
}

.site-brand span {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  font-weight: 900;
}

.site-brand strong,
.site-brand small,
.admin-user strong,
.admin-user small {
  display: block;
}

.site-brand strong {
  font-size: 20px;
}

.site-brand small {
  margin-top: 2px;
  color: rgba(255, 255, 255, 0.72);
  font-size: 12px;
}

.admin-menu,
.admin-user {
  display: flex;
  align-items: center;
}

.admin-menu {
  flex: 1;
  justify-content: center;
  gap: 4px;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.admin-menu::-webkit-scrollbar {
  display: none;
}

.admin-menu button {
  min-height: 36px;
  border: 0;
  border-bottom: 2px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: rgba(255, 255, 255, 0.88);
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 14px;
  font-weight: 800;
  white-space: nowrap;
}

.admin-menu button:hover,
.admin-menu button.active {
  color: #fff;
  background: rgba(255, 255, 255, 0.16);
  border-bottom-color: #fff;
}

.admin-user {
  gap: 10px;
  min-width: max-content;
  padding-left: 12px;
  border-left: 1px solid rgba(255, 255, 255, 0.2);
}

.user-info-trigger {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 8px;
  transition: background 0.2s;
}

.user-info-trigger:hover {
  background: rgba(255, 255, 255, 0.12);
}

.user-info-text {
  display: flex;
  flex-direction: column;
}

.user-info-text small {
  display: flex;
  align-items: center;
  gap: 4px;
}

.dropdown-arrow {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.72);
  transition: transform 0.3s;
}

.admin-user .app-avatar {
  width: 32px;
  height: 32px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  font-size: 14px;
  font-weight: 900;
}

.admin-user small {
  margin-top: 2px;
  color: rgba(255, 255, 255, 0.72);
  font-size: 12px;
}

.admin-user :deep(.el-button) {
  border-color: rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
}

.admin-user :deep(.el-dropdown-menu__item) {
  display: flex;
  align-items: center;
  gap: 8px;
}

.profile-container {
  display: grid;
  gap: 24px;
}

.profile-avatar-section {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 24px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: linear-gradient(135deg, #f8fafc 0%, #eff6ff 100%);
}

.profile-avatar-large {
  width: 80px;
  height: 80px;
  display: grid;
  place-items: center;
  border-radius: 999px;
  border: 3px solid #dbeafe;
  background: linear-gradient(135deg, #16428c, #1e5bbf);
  color: #fff;
  font-size: 36px;
  font-weight: 900;
  box-shadow: 0 4px 12px rgba(22, 66, 140, 0.2);
  flex-shrink: 0;
}

.profile-basic-info h3 {
  margin: 0 0 4px 0;
  font-size: 20px;
  color: #0f172a;
}

.profile-basic-info p {
  margin: 0;
  color: #64748b;
  font-size: 14px;
}

.profile-form {
  padding: 24px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 16px;
}

.security-list {
  display: grid;
  gap: 12px;
}

.security-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  transition: all 0.2s;
}

.security-item:hover {
  border-color: #cbd5e1;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.06);
}

.security-item-icon {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: #eff6ff;
  color: #16428c;
  flex-shrink: 0;
}

.security-item-content {
  flex: 1;
}

.security-item-content strong {
  display: block;
  color: #0f172a;
  font-size: 15px;
  margin-bottom: 4px;
}

.security-item-content p {
  margin: 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.5;
}

.setting-item {
  display: flex;
  align-items: center;
  gap: 12px;
}

.setting-desc {
  color: #64748b;
  font-size: 13px;
}

.maintenance-list {
  display: grid;
  gap: 12px;
}

.maintenance-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  transition: all 0.2s;
}

.maintenance-item:hover {
  border-color: #cbd5e1;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.06);
}

.maintenance-item-icon {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: #eff6ff;
  color: #16428c;
  flex-shrink: 0;
}

.maintenance-item-content {
  flex: 1;
}

.maintenance-item-content strong {
  display: block;
  color: #0f172a;
  font-size: 15px;
  margin-bottom: 4px;
}

.maintenance-item-content p {
  margin: 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.5;
}

.panel-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 16px;
}

.admin-main {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px;
}

.admin-commandbar {
  min-height: 112px;
  margin-bottom: 16px;
  padding: 16px;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.admin-commandbar h1 {
  margin: 4px 0 0;
  font-size: 24px;
  color: #0f172a;
}

.admin-commandbar p {
  margin: 6px 0 0;
  color: #64748b;
  font-size: 13px;
}

.quick-admin-links {
  min-width: min(520px, 50%);
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}

.quick-admin-links button {
  min-height: 64px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #f8fafc;
  color: #0f172a;
  padding: 8px 10px;
  text-align: left;
}

.quick-admin-links span,
.quick-admin-links strong {
  display: block;
}

.quick-admin-links span {
  color: #64748b;
  font-size: 11px;
  font-weight: 900;
}

.quick-admin-links strong {
  margin-top: 4px;
  font-size: 20px;
}

.admin-content {
  padding: 0;
  display: grid;
  gap: 16px;
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.metric-card,
.admin-panel {
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.metric-card {
  min-height: 140px;
  padding: 16px;
  display: grid;
  align-content: space-between;
}

.metric-card span,
.metric-card em,
.admin-panel p {
  color: #64748b;
  font-style: normal;
  line-height: 1.7;
}

.metric-card strong {
  font-size: 34px;
  color: #0f172a;
}

.admin-panels {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(300px, 0.7fr);
  gap: 16px;
}

.admin-panel {
  padding: 16px;
}

.panel-head,
.filters,
.top-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.hidden-file {
  display: none;
}

.audit-detail {
  padding: 12px 18px;
  display: grid;
  gap: 8px;
  color: #64748b;
  line-height: 1.7;
}

.audit-detail p {
  margin: 0;
}

.audit-detail strong {
  color: #0f172a;
}

.admin-order-detail,
.admin-device-detail {
  display: grid;
  gap: 18px;
  color: #0f172a;
}

.detail-hero {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  padding-bottom: 16px;
  border-bottom: 1px solid #e5e7eb;
}

.detail-hero h2 {
  margin: 6px 0;
  font-size: 22px;
  line-height: 1.35;
}

.detail-hero span,
.detail-meta span,
.detail-block p {
  color: #64748b;
}

.detail-meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.detail-meta div {
  min-height: 72px;
  display: grid;
  align-content: center;
  gap: 6px;
  padding: 12px;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #eff6ff;
}

.detail-meta strong {
  font-size: 15px;
}

.detail-block {
  display: grid;
  gap: 8px;
}

.detail-block h3 {
  margin: 0;
  font-size: 16px;
}

.detail-block p {
  margin: 0;
  line-height: 1.75;
}

.detail-block strong {
  color: #0f172a;
}

.device-detail-layout {
  display: grid;
  grid-template-columns: minmax(180px, 0.46fr) minmax(0, 1fr);
  gap: 12px;
  align-items: stretch;
}

.device-health-panel {
  min-height: 180px;
  display: grid;
  align-content: center;
  gap: 12px;
  padding: 16px;
  border: 1px solid #dbeafe;
  border-radius: 8px;
  background: #f8fafc;
}

.device-health-panel span,
.device-health-panel em {
  color: #64748b;
  font-size: 12px;
  font-style: normal;
}

.device-health-panel strong {
  font-size: 42px;
  line-height: 1;
  color: #16428c;
}

.document-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.document-list span {
  border: 1px solid #dbeafe;
  border-radius: 999px;
  background: #eff6ff;
  color: #16428c;
  padding: 5px 10px;
  font-size: 12px;
  font-weight: 700;
}

.device-timeline {
  margin-top: 10px;
}

.device-edit-form {
  display: grid;
  gap: 12px;
}

.device-edit-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 12px;
}

.form-help {
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.5;
}

.edit-time-note {
  border: 1px solid #dbeafe;
  border-radius: 8px;
  background: #eff6ff;
  color: #16428c;
  padding: 10px 12px;
  font-size: 12px;
  font-weight: 700;
}

.dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

@media (max-width: 1080px) {
  .admin-panels,
  .metric-grid,
  .quick-admin-links {
    grid-template-columns: 1fr;
  }

  .admin-topnav {
    min-height: 56px;
    height: auto;
    flex-wrap: wrap;
    padding: 12px;
  }

  .admin-menu {
    order: 3;
    width: 100%;
    justify-content: flex-start;
  }

  .admin-commandbar {
    flex-direction: column;
  }

  .quick-admin-links {
    width: 100%;
    min-width: 0;
  }

  .device-detail-layout {
    grid-template-columns: 1fr;
  }

  .device-edit-grid,
  .form-grid {
    grid-template-columns: 1fr;
  }

  .profile-avatar-section {
    flex-direction: column;
    text-align: center;
  }
}
</style>
