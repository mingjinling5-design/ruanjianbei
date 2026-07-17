(function () {
  'use strict';
  let chart = null;

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  async function loadGraph() {
    const container = document.getElementById('knowledgeGraphChart');
    const meta = document.getElementById('knowledgeGraphMeta');
    if (!container || !window.MaintenanceApi || !window.echarts) return;
    try {
      const keyword = document.getElementById('knowledgeGraphKeyword')?.value.trim() || '';
      const graph = unwrap(await window.MaintenanceApi.getKnowledgeGraph({ limit: 200, ...(keyword ? { keyword } : {}) })) || {};
      const nodes = Array.isArray(graph.nodes) ? graph.nodes : [];
      const edges = Array.isArray(graph.edges) ? graph.edges : [];
      const categories = ['DOCUMENT', 'DEVICE', 'FAULT', 'COMPONENT', 'ACTION'].map(name => ({ name }));
      const categoryIndex = Object.fromEntries(categories.map((item, index) => [item.name, index]));
      chart = chart || echarts.init(container);
      chart.setOption({
        tooltip: { formatter: params => params.dataType === 'edge' ? params.data.name : `${params.data.categoryName || ''}<br>${params.data.name}` },
        legend: [{ data: categories.map(item => item.name), top: 0 }],
        series: [{
          type: 'graph',
          layout: 'force',
          roam: true,
          draggable: true,
          force: { repulsion: 130, edgeLength: [70, 150], gravity: 0.08 },
          categories,
          label: { show: true, position: 'right', fontSize: 10 },
          edgeLabel: { show: true, formatter: '{c}', fontSize: 9 },
          lineStyle: { color: 'source', curveness: 0.12, opacity: 0.65 },
          data: nodes.map(node => ({
            id: String(node.id),
            name: node.name,
            category: categoryIndex[node.type] ?? 0,
            categoryName: node.type,
            documentId: node.documentId,
            value: node.confidence,
            symbolSize: node.type === 'DOCUMENT' ? 34 : node.type === 'FAULT' ? 28 : 20
          })),
          links: edges.map(edge => ({
            source: String(edge.source), target: String(edge.target), name: edge.predicate, value: edge.predicate
          }))
        }]
      }, true);
      chart.off('click');
      chart.on('click', params => {
        if (params.dataType === 'node' && params.data.documentId) location.href = `/user/knowledge-detail?id=${encodeURIComponent(params.data.documentId)}`;
      });
      if (meta) meta.textContent = `后端知识图谱：${nodes.length} 个实体，${edges.length} 条关系。拖动节点可查看故障—部件—措施路径。`;
    } catch (error) {
      if (meta) meta.textContent = `知识图谱加载失败：${error.message || error}`;
    }
  }

  function voiceInput() {
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    const input = document.getElementById('knowledgeChatInput');
    if (!Recognition || !input) {
      if (input) input.placeholder = '当前浏览器不支持语音识别，请键盘输入';
      return;
    }
    const recognition = new Recognition();
    recognition.lang = 'zh-CN';
    recognition.interimResults = false;
    input.placeholder = '正在听取设备问题...';
    recognition.onresult = event => {
      input.value = event.results[0][0].transcript;
      input.placeholder = '请输入设备问题、故障现象或工单编号...';
      input.focus();
    };
    recognition.onerror = () => { input.placeholder = '语音识别失败，请重试或键盘输入'; };
    recognition.start();
  }

  function init() {
    setTimeout(loadGraph, 500);
    document.getElementById('refreshKnowledgeGraphBtn')?.addEventListener('click', loadGraph);
    document.getElementById('knowledgeGraphKeyword')?.addEventListener('keydown', event => { if (event.key === 'Enter') loadGraph(); });
    document.getElementById('knowledgeVoiceBtn')?.addEventListener('click', voiceInput);
    window.addEventListener('resize', () => chart?.resize());
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
