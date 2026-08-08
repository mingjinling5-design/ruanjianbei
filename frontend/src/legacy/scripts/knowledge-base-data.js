(function () {
  let libraries = [];
  let items = [];

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  function normalizeList(value) {
    if (Array.isArray(value)) return value.map(String).map(item => item.trim()).filter(Boolean);
    return String(value || '').split(/[\n,，、;；]+/).map(item => item.trim()).filter(Boolean);
  }

  function parseLibraryId(sourceType) {
    const match = String(sourceType || '').match(/^LIBRARY:(\d+)$/);
    return match ? match[1] : '';
  }

  function parseMetadata(row) {
    if (row.metadata && typeof row.metadata === 'object') return row.metadata;
    if (!row.metadataJson) return {};
    try {
      return JSON.parse(row.metadataJson);
    } catch {
      return {};
    }
  }

  function normalizeLibrary(row = {}) {
    return {
      id: String(row.id || ''),
      name: String(row.name || '未命名知识库'),
      deviceType: String(row.category || row.deviceType || '通用设备'),
      desc: String(row.description || row.desc || ''),
      owner: String(row.owner || '系统维护'),
      sourceType: 'BACKEND',
      itemCount: Number(row.itemCount || 0),
      status: String(row.status || 'ACTIVE')
    };
  }

  function normalizeKnowledgeItem(row = {}) {
    const metadata = parseMetadata(row);
    const libraryId = String(row.libraryId || metadata.knowledgeBaseId || parseLibraryId(row.sourceType) || '');
    const library = libraries.find(item => String(item.id) === libraryId);
    const title = String(row.title || metadata.title || '未命名知识条目');
    return {
      id: String(row.id || ''),
      title,
      category: String(metadata.category || row.sourceType || '知识条目'),
      deviceType: String(metadata.deviceType || '通用设备'),
      faultType: String(metadata.faultType || '经验知识'),
      riskLevel: String(metadata.riskLevel || 'medium'),
      keywords: normalizeList(metadata.keywords || title),
      phenomenon: String(metadata.phenomenon || row.summary || ''),
      causes: normalizeList(metadata.causes),
      troubleshootingSteps: normalizeList(metadata.troubleshootingSteps || metadata.steps),
      solutions: normalizeList(metadata.solutions),
      relatedEquipment: normalizeList(metadata.relatedEquipment),
      relatedOrders: normalizeList(metadata.relatedOrders),
      knowledgeBaseId: libraryId,
      knowledgeBaseName: String(metadata.knowledgeBaseName || library?.name || ''),
      sourceType: 'BACKEND',
      status: String(row.status || row.reviewStatus || 'PENDING'),
      createdAt: row.createdAt || ''
    };
  }

  function buildContent(payload) {
    const sections = [
      ['设备类型', payload.deviceType],
      ['故障分类', payload.faultType],
      ['关键词', normalizeList(payload.keywords).join('、')],
      ['故障现象', payload.phenomenon],
      ['可能原因', normalizeList(payload.causes).join('\n')],
      ['排查步骤', normalizeList(payload.troubleshootingSteps || payload.steps).join('\n')],
      ['处理建议', normalizeList(payload.solutions).join('\n')],
      ['关联工单', normalizeList(payload.relatedOrders).join('、')]
    ];
    return sections.filter(([, value]) => String(value || '').trim()).map(([label, value]) => `${label}：${value}`).join('\n\n');
  }

  async function refreshLibraries() {
    if (!window.MaintenanceApi?.listKnowledgeLibraries) return libraries;
    const response = await window.MaintenanceApi.listKnowledgeLibraries();
    const rows = unwrap(response);
    libraries = Array.isArray(rows) ? rows.map(normalizeLibrary) : [];
    return libraries;
  }

  async function refreshItems() {
    if (!window.MaintenanceApi?.listKnowledge) return items;
    const response = await window.MaintenanceApi.listKnowledge({ reviewStatus: 'APPROVED' });
    const rows = unwrap(response);
    items = Array.isArray(rows) ? rows.map(normalizeKnowledgeItem) : [];
    window.KnowledgeBaseData.items = items;
    return items;
  }

  async function refresh() {
    try {
      await refreshLibraries();
      await refreshItems();
      window.dispatchEvent(new CustomEvent('aifix:knowledge-refreshed'));
    } catch (error) {
      console.warn('[知识库] 后端数据加载失败:', error);
    }
    return { libraries, items };
  }

  async function addLibrary(payload = {}) {
    const response = await window.MaintenanceApi.createKnowledgeLibrary({
      name: payload.name,
      description: payload.description || payload.desc || '',
      category: payload.category || payload.deviceType || '通用设备'
    });
    const created = normalizeLibrary(unwrap(response) || {});
    await refreshLibraries();
    window.dispatchEvent(new CustomEvent('aifix:knowledge-library-added', { detail: created }));
    return created;
  }

  async function addItem(payload = {}) {
    const libraryId = /^\d+$/.test(String(payload.knowledgeBaseId || '')) ? Number(payload.knowledgeBaseId) : undefined;
    const response = await window.MaintenanceApi.createKnowledgeItem({
      title: payload.title,
      libraryId,
      content: buildContent(payload),
      ...payload
    });
    const created = normalizeKnowledgeItem({ ...payload, ...(unwrap(response) || {}) });
    await refreshItems();
    window.dispatchEvent(new CustomEvent('aifix:knowledge-added', { detail: created }));
    return created;
  }

  async function uploadLocalFile(payload = {}) {
    const response = await window.MaintenanceApi.uploadLocalKnowledgeFile(payload);
    const created = normalizeKnowledgeItem(unwrap(response) || {});
    await refreshItems();
    window.dispatchEvent(new CustomEvent('aifix:knowledge-uploaded', { detail: created }));
    return created;
  }

  window.KnowledgeBaseData = {
    items,
    baseItems: [],
    getItems: () => items,
    getLibraries: () => libraries,
    refresh,
    refreshItems,
    refreshLibraries,
    addItem,
    uploadLocalFile,
    addLibrary
  };
})();
