(function () {
  const riskOrder = { high: 3, medium: 2, low: 1 };

  function normalize(value) {
    return String(value || '').trim().toLowerCase();
  }

  function riskLabel(level) {
    return { high: '高', medium: '中', low: '低' }[level] || level || '未知';
  }

  function riskValue(label) {
    const value = normalize(label);
    if (!value || value === 'all' || value === '全部') return '';
    if (value === '高' || value === 'high') return 'high';
    if (value === '中' || value === 'medium') return 'medium';
    if (value === '低' || value === 'low') return 'low';
    return value;
  }

  function splitQuery(query) {
    const text = normalize(query);
    if (!text) return [];
    const tokens = text
      .split(/[\s,，、;；/|]+/)
      .map(item => item.trim())
      .filter(Boolean);
    if (tokens.length) return [...new Set(tokens.concat(text))];
    return [text];
  }

  function matchItem(item, query) {
    const text = normalize(query);
    const haystack = normalize([
      item.title,
      item.category,
      item.deviceType,
      item.faultType,
      item.phenomenon,
      ...(item.keywords || []),
      ...(item.causes || []),
      ...(item.troubleshootingSteps || []),
      ...(item.solutions || []),
      ...(item.relatedOrders || [])
    ].join(' '));
    const queryTokens = splitQuery(query);
    const matchedKeywords = [];
    let score = 0;
    let exact = false;

    (item.keywords || []).forEach(keyword => {
      const key = normalize(keyword);
      if (!key) return;
      if (text && text.includes(key)) {
        matchedKeywords.push(keyword);
        score += 32;
        exact = true;
      } else if (key && text && key.includes(text)) {
        matchedKeywords.push(keyword);
        score += 24;
      } else if (haystack.includes(key) && queryTokens.some(token => key.includes(token) || token.includes(key))) {
        matchedKeywords.push(keyword);
        score += 12;
      }
    });

    queryTokens.forEach(token => {
      if (!token) return;
      if (haystack.includes(token)) {
        score += token.length > 4 ? 14 : 8;
        if (!matchedKeywords.includes(token)) matchedKeywords.push(token);
      }
    });

    if (normalize(item.title).includes(text) && text) {
      score += 36;
      exact = true;
    }
    if ((item.relatedOrders || []).some(order => normalize(order) === text)) {
      score += 48;
      exact = true;
    }
    if (!score) {
      score = riskOrder[item.riskLevel] || 1;
    }

    return {
      item,
      score,
      exact,
      matchedKeywords: [...new Set(matchedKeywords)].slice(0, 6)
    };
  }

  function applyFilters(items, filters = {}) {
    const deviceType = normalize(filters.deviceType);
    const faultType = normalize(filters.faultType);
    const riskLevel = riskValue(filters.riskLevel);
    return items.filter(item => {
      const deviceOk = !deviceType || deviceType === 'all' || deviceType === '全部' || normalize(item.deviceType) === deviceType;
      const faultOk = !faultType || faultType === 'all' || faultType === '全部' || normalize(item.faultType) === faultType;
      const riskOk = !riskLevel || item.riskLevel === riskLevel;
      return deviceOk && faultOk && riskOk;
    });
  }

  function searchKnowledge(query, filters = {}) {
    const allItems = window.KnowledgeBaseData?.getItems
      ? window.KnowledgeBaseData.getItems()
      : ((window.KnowledgeBaseData && window.KnowledgeBaseData.items) || []);
    const filtered = applyFilters(allItems, filters);
    const base = filtered.length ? filtered : allItems;
    const ranked = base
      .map(item => matchItem(item, query))
      .sort((a, b) => b.score - a.score || riskOrder[b.item.riskLevel] - riskOrder[a.item.riskLevel]);
    const hasExactMatch = ranked.some(result => result.exact && result.score >= 32);
    const maxScore = Math.max(...ranked.map(result => result.score), 1);
    const results = ranked.map(result => ({
      ...result,
      scorePercent: Math.max(35, Math.min(99, Math.round((result.score / maxScore) * 96)))
    }));
    return {
      query: String(query || '').trim(),
      filters,
      results,
      hasExactMatch,
      matchedId: results[0] ? results[0].item.id : '',
      highlight: results[0] && results[0].matchedKeywords[0] ? results[0].matchedKeywords[0] : String(query || '').trim()
    };
  }

  function semanticSuggestions(query) {
    const text = normalize(query);
    if (/油温|温度|变压器|过热/.test(text)) {
      return ['变压器油温升高', '散热片温差', '油位异常', '温升告警', '红外点检异常'];
    }
    if (/配电柜|开关|母排|端子|温升/.test(text)) {
      return ['接线端子松动', '母排接头温升', '红外测温复核', '负载电流偏高', '柜内散热不足'];
    }
    if (/泵|振动|轴承/.test(text)) {
      return ['水泵振动异常', '联轴器不对中', '轴承磨损', '汽蚀检查', '地脚螺栓松动'];
    }
    if (/冷却塔|风机|电流|噪声/.test(text)) {
      return ['冷却塔风机电流偏高', '皮带张力异常', '轴承润滑不足', '填料堵塞', '换热效率下降'];
    }
    return ['水泵振动异常', '变压器油温升高', '冷却塔风机电流偏高', '电机启动电流冲击', '工单 WO-20260528-0019'];
  }

  function buildKnowledgeUrl(options = {}) {
    const params = new URLSearchParams();
    Object.entries(options).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') params.set(key, String(value));
    });
    return `ai知识库.html?${params.toString()}#knowledgeSearchResultSection`;
  }

  window.KnowledgeSearchService = {
    searchKnowledge,
    semanticSuggestions,
    buildKnowledgeUrl,
    riskLabel
  };
})();
