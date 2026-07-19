(function () {
  const MAX_SIZE = 10 * 1024 * 1024;
  const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

  function validateImage(file) {
    if (!file) return { ok: false, message: '请先选择设备或故障现场图片' };
    if (!ACCEPTED_TYPES.includes(file.type)) {
      return { ok: false, message: '图片格式不支持，请上传 JPG / PNG / WEBP 文件' };
    }
    if (file.size > MAX_SIZE) {
      return { ok: false, message: '图片文件过大，请上传不超过 10MB 的图片' };
    }
    return { ok: true, message: '' };
  }

  function recognizeByName(fileName) {
    const name = String(fileName || '').toLowerCase();
    if (/transformer|main-transformer|变压器|主变/.test(name)) {
      return {
        deviceType: '主变压器',
        faultFeature: '油温异常',
        abnormalFeatures: ['表面油渍', '温度告警指示', '散热区域异常'],
        recommendedKeywords: ['主变压器', '油温异常', '冷却系统检查'],
        confidence: 92,
        matchedKnowledgeId: 'kb-transformer-temp'
      };
    }
    if (/breaker|断路器|switch/.test(name)) {
      return {
        deviceType: '断路器',
        faultFeature: '拒动风险',
        abnormalFeatures: ['机构位置异常', '操作机构疑似卡涩', '控制回路需复核'],
        recommendedKeywords: ['断路器', '拒动', '操作机构'],
        confidence: 89,
        matchedKnowledgeId: 'kb-breaker-refusal'
      };
    }
    if (/pump|泵|水泵/.test(name)) {
      return {
        deviceType: '水泵',
        faultFeature: '振动异常',
        abnormalFeatures: ['轴承座区域异常', '联轴器需复核', '基础振动疑似偏高'],
        recommendedKeywords: ['水泵', '振动异常', '轴承'],
        confidence: 87,
        matchedKnowledgeId: 'kb-pump-vibration'
      };
    }
    return {
      deviceType: '电气设备',
      faultFeature: '外观异常检查',
      abnormalFeatures: ['外观状态异常', '连接部位需复核', '绝缘状态需检测'],
      recommendedKeywords: ['电缆', '绝缘老化', '外观异常检查'],
      confidence: 81,
      matchedKnowledgeId: 'kb-cable-insulation'
    };
  }

  function wait(ms) {
    return new Promise(resolve => setTimeout(resolve, ms));
  }

  async function recognize(file, onStep) {
    const validation = validateImage(file);
    if (!validation.ok) {
      const error = new Error(validation.message);
      error.code = 'IMAGE_VALIDATION_ERROR';
      throw error;
    }

    const steps = ['上传完成', '图像识别中', '特征提取中', '匹配知识库'];
    for (let index = 0; index < steps.length; index += 1) {
      if (typeof onStep === 'function') onStep(index, steps[index]);
      await wait(index === 0 ? 260 : 420);
    }

    // Replace this block with a real AI endpoint call when backend vision recognition is available.
    return recognizeByName(file.name);
  }

  window.ImageRecognitionService = {
    validateImage,
    recognize
  };
})();
