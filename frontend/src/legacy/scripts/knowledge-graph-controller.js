(function () {
  'use strict';

  var chart = null;
  var requestSerial = 0;
  var activeNodeId = null;
  var selectedNodeId = null;

  var TYPE_LABELS = {
    DOCUMENT: '文档',
    DEVICE: '设备',
    FAULT: '故障',
    COMPONENT: '部件',
    ACTION: '动作'
  };

  var PREDICATE_LABELS = {
    APPLIES_TO: '适用设备',
    DESCRIBES: '描述故障',
    RELATED_COMPONENT: '相关部件',
    RECOMMENDS_ACTION: '推荐动作',
    MENTIONS: '提及部件',
    CONTAINS_ACTION: '包含动作'
  };

  function unwrap(response) {
    return response && Object.prototype.hasOwnProperty.call(response, 'data') ? response.data : response;
  }

  function typeLabel(type) {
    return TYPE_LABELS[String(type || '').toUpperCase()] || '实体';
  }

  function predicateLabel(predicate) {
    return PREDICATE_LABELS[String(predicate || '').toUpperCase()] || '关系';
  }

  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function (character) {
      return {
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
      }[character];
    });
  }

  function confidenceLabel(value) {
    var confidence = Number(value);
    return Number.isFinite(confidence) ? Math.round(confidence * 100) + '%' : '—';
  }

  function setState(state, message) {
    var stateElement = document.getElementById('knowledgeGraphState');
    var chartElement = document.getElementById('knowledgeGraphChart');
    if (chartElement) chartElement.setAttribute('aria-busy', state === 'loading' ? 'true' : 'false');
    if (!stateElement) return;
    stateElement.textContent = message;
    stateElement.classList.toggle('hidden', state === 'ready');
    stateElement.dataset.state = state;
  }

  function documentTitles(data) {
    var titles = Array.isArray(data && data.documentTitles) ? data.documentTitles : [];
    if (!titles.length && data && data.documentTitle) titles = [data.documentTitle];
    return titles.filter(Boolean);
  }

  function nodeTooltip(node) {
    var titles = documentTitles(node);
    return '<div style="min-width:210px;line-height:1.8">' +
      '<div style="font-weight:700;color:#20201d">' + escapeHtml(node.name || '未命名实体') + '</div>' +
      '<div>类型：' + escapeHtml(typeLabel(node.type)) + '</div>' +
      '<div>置信度：' + escapeHtml(confidenceLabel(node.confidence)) + '</div>' +
      '<div>所属文档：' + escapeHtml(titles.length ? titles.join('、') : '暂无') + '</div>' +
      '</div>';
  }

  function edgeTooltip(edge) {
    var titles = Array.isArray(edge && edge.documentTitles) ? edge.documentTitles.filter(Boolean) : [];
    return '<div style="min-width:180px;line-height:1.8">' +
      '<div style="font-weight:700;color:#20201d">关系：' + escapeHtml(predicateLabel(edge.predicate)) + '</div>' +
      '<div>来源文档：' + escapeHtml(titles.length ? titles.join('、') : '暂无') + '</div>' +
      '</div>';
  }

  function isAdjacent(edge) {
    if (!edge) return false;
    var focus = activeNodeId || selectedNodeId;
    return Boolean(focus && (String(edge.source) === focus || String(edge.target) === focus));
  }

  function updateEdgeLabels() {
    if (!chart) return;
    var hasFocus = Boolean(activeNodeId || selectedNodeId);
    chart.setOption({
      series: [{
        edgeLabel: {
          show: hasFocus,
          formatter: function (params) {
            return isAdjacent(params && params.data) ? predicateLabel(params.data.predicate) : '';
          }
        }
      }]
    });
  }

  function navigateToDocument(node) {
    var documentId = node && (node.documentId || (Array.isArray(node.documentIds) ? node.documentIds[0] : null));
    if (!documentId || typeof window.LegacyVueNavigate !== 'function') return;
    window.LegacyVueNavigate('knowledge-detail.html?id=' + encodeURIComponent(documentId));
  }

  function disposeChart() {
    requestSerial += 1;
    activeNodeId = null;
    selectedNodeId = null;
    if (chart) {
      chart.dispose();
      chart = null;
    }
    if (window.KnowledgeGraphController && window.KnowledgeGraphController.dispose === disposeChart) {
      delete window.KnowledgeGraphController;
    }
  }

  async function loadGraph() {
    var container = document.getElementById('knowledgeGraphChart');
    if (!container || !window.MaintenanceApi || !window.echarts) return;

    var serial = ++requestSerial;
    setState('loading', '正在加载已审核文档的真实知识关系……');
    try {
      var keywordElement = document.getElementById('knowledgeGraphKeyword');
      var keyword = keywordElement && keywordElement.value ? keywordElement.value.trim() : '';
      var request = { limit: 200 };
      if (keyword) request.keyword = keyword;
      var graph = unwrap(await window.MaintenanceApi.getKnowledgeGraph(request)) || {};
      if (serial !== requestSerial) return;

      var nodes = Array.isArray(graph.nodes) ? graph.nodes : [];
      var edges = Array.isArray(graph.edges) ? graph.edges : [];
      if (!nodes.length) {
        if (chart) chart.clear();
        setState('empty', '暂无可展示的已审核知识关系，请先审核并解析知识文档。');
        var emptyMeta = document.getElementById('knowledgeGraphMeta');
        if (emptyMeta) emptyMeta.textContent = '当前没有符合条件的真实图谱实体或关系。';
        return;
      }

      var degree = new Map();
      edges.forEach(function (edge) {
        var source = String(edge.source);
        var target = String(edge.target);
        degree.set(source, (degree.get(source) || 0) + 1);
        degree.set(target, (degree.get(target) || 0) + 1);
      });

      var nodeData = nodes.map(function (node) {
        var id = String(node.id);
        var name = node.name || node.normalizedName || '未命名实体';
        var size = Math.min(27, 18 + Math.min(9, (degree.get(id) || 0) * 1.5));
        return {
          id: id,
          name: name,
          type: node.type,
          typeLabel: typeLabel(node.type),
          documentId: node.documentId,
          documentIds: node.documentIds,
          documentTitle: node.documentTitle,
          documentTitles: node.documentTitles,
          confidence: node.confidence,
          sourceEntityCount: node.sourceEntityCount,
          symbol: 'circle',
          symbolSize: size,
          itemStyle: {
            color: '#fafaf7',
            borderColor: '#888881',
            borderWidth: 1.2
          }
        };
      });

      var linkData = edges.map(function (edge) {
        return {
          id: String(edge.id || (edge.source + '|' + edge.target + '|' + edge.predicate)),
          source: String(edge.source),
          target: String(edge.target),
          predicate: edge.predicate,
          predicateLabel: predicateLabel(edge.predicate),
          documentTitles: edge.documentTitles,
          confidence: edge.confidence
        };
      });

      chart = chart || window.echarts.init(container);
      chart.setOption({
        backgroundColor: '#fbfbf9',
        animationDuration: 350,
        animationDurationUpdate: 450,
        tooltip: {
          trigger: 'item',
          confine: true,
          backgroundColor: 'rgba(255,255,255,.97)',
          borderColor: '#d6d6cf',
          borderWidth: 1,
          textStyle: { color: '#363631', fontSize: 12 },
          formatter: function (params) {
            return params.dataType === 'edge' ? edgeTooltip(params.data) : nodeTooltip(params.data);
          }
        },
        series: [{
          type: 'graph',
          layout: 'force',
          roam: true,
          draggable: true,
          symbol: 'circle',
          force: {
            repulsion: 180,
            edgeLength: [90, 165],
            gravity: 0.06,
            friction: 0.2
          },
          data: nodeData,
          links: linkData,
          label: {
            show: true,
            position: 'right',
            distance: 7,
            color: '#4d4d47',
            fontSize: 11,
            formatter: function (params) {
              return params.data.name;
            }
          },
          edgeLabel: {
            show: false,
            color: '#66665f',
            fontSize: 10,
            backgroundColor: 'rgba(255,255,255,.9)',
            padding: [2, 4],
            borderRadius: 2
          },
          lineStyle: {
            color: '#c5c5bf',
            width: 1,
            opacity: 0.62,
            curveness: 0.06
          },
          itemStyle: {
            color: '#fafaf7',
            borderColor: '#888881',
            borderWidth: 1.2
          },
          emphasis: {
            focus: 'adjacency',
            itemStyle: {
              color: '#ffffff',
              borderColor: '#343430',
              borderWidth: 1.6
            },
            lineStyle: {
              color: '#76766f',
              opacity: 0.9,
              width: 1.2
            },
            label: {
              color: '#20201d',
              fontWeight: 'bold'
            }
          }
        }]
      }, true);

      chart.off('click');
      chart.off('mouseover');
      chart.off('mouseout');
      chart.off('globalout');
      chart.on('mouseover', function (params) {
        if (params.dataType !== 'node') return;
        activeNodeId = String(params.data.id);
        updateEdgeLabels();
      });
      chart.on('mouseout', function (params) {
        if (params.dataType !== 'node') return;
        activeNodeId = null;
        updateEdgeLabels();
      });
      chart.on('globalout', function () {
        activeNodeId = null;
        updateEdgeLabels();
      });
      chart.on('click', function (params) {
        if (params.dataType === 'node') {
          selectedNodeId = String(params.data.id);
          activeNodeId = selectedNodeId;
          updateEdgeLabels();
          navigateToDocument(params.data);
        } else if (params.dataType !== 'edge') {
          selectedNodeId = null;
          activeNodeId = null;
          updateEdgeLabels();
        }
      });

      var meta = document.getElementById('knowledgeGraphMeta');
      if (meta) {
        var availableNodes = Number(graph.availableNodes || nodes.length);
        var availableEdges = Number(graph.availableEdges || edges.length);
        meta.textContent = '真实图谱 · ' + nodes.length + ' 个聚合实体 · ' + edges.length +
          ' 条关系（可见总量 ' + availableNodes + ' / ' + availableEdges + '）';
      }
      setState('ready', '');
    } catch (error) {
      if (serial !== requestSerial) return;
      if (chart) chart.clear();
      var message = error && error.message ? error.message : String(error);
      setState('error', '知识图谱加载失败，请稍后重试。');
      var metaElement = document.getElementById('knowledgeGraphMeta');
      if (metaElement) metaElement.textContent = '图谱数据请求失败：' + message;
    }
  }

  function voiceInput() {
    var Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    var input = document.getElementById('knowledgeChatInput');
    if (!Recognition || !input) {
      if (input) input.placeholder = '当前浏览器不支持语音识别，请键盘输入';
      return;
    }
    var recognition = new Recognition();
    recognition.lang = 'zh-CN';
    recognition.interimResults = false;
    recognition.onresult = function (event) {
      input.value = event.results[0][0].transcript;
      input.placeholder = '请输入设备问题、故障现象或工单编号……';
      input.focus();
    };
    recognition.onerror = function () {
      input.placeholder = '语音识别失败，请重试或键盘输入';
    };
    recognition.start();
  }

  function init() {
    window.KnowledgeGraphController = {
      load: loadGraph,
      dispose: disposeChart
    };
    document.getElementById('refreshKnowledgeGraphBtn')?.addEventListener('click', function () {
      void loadGraph();
    });
    document.getElementById('knowledgeGraphKeyword')?.addEventListener('keydown', function (event) {
      if (event.key === 'Enter') void loadGraph();
    });
    document.getElementById('knowledgeVoiceBtn')?.addEventListener('click', voiceInput);
    window.addEventListener('resize', function () {
      if (chart) chart.resize();
    });
    window.setTimeout(function () {
      void loadGraph();
    }, 250);
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
