const QUESTION_WORD_PATTERN = /请问|如何|怎么|怎样|为什么|为何|是否|能不能|可以|应该|该|请|帮我|帮/g
const PUNCTUATION_PATTERN = /[?？!！。，“”‘’、,.;；:：()[\]{}<>《》…\s|/\\]+/g
const CJK_RUN_PATTERN = /[\u4e00-\u9fff]+/g
const ACTION_WORDS = [
  '安装', '更换', '拆卸', '拆除', '拆装', '检查', '检测', '调整', '调节', '校准',
  '清洗', '清洁', '加注', '添加', '紧固', '拧紧', '松开', '润滑', '维护', '保养',
  '维修', '测量', '设置', '排查', '处理', '修复', '启动', '停机', '断电', '接线'
]

export function escapeHtml(value: unknown): string {
  return String(value ?? '').replace(/[&<>"']/g, (char) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
  })[char] as string)
}

function escapeRegExp(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

/**
 * 从自然语言问题中提取可用于原文定位的词：
 * 既保留完整短语，也补充中文动作词和动作两侧的对象词，避免“如何检查火花塞？”无法命中“火花塞”。
 */
export function highlightTerms(query: unknown): string[] {
  const raw = String(query ?? '').trim()
  if (!raw) return []

  const normalized = raw.replace(PUNCTUATION_PATTERN, ' ').replace(/\s+/g, ' ').trim()
  const terms = new Set<string>()
  if (normalized.length >= 2) terms.add(normalized)

  const runs = normalized.match(CJK_RUN_PATTERN) || []
  for (const run of runs) {
    if (run.length < 2) continue
    terms.add(run)
    const semantic = run.replace(QUESTION_WORD_PATTERN, '')
    if (semantic.length >= 2) terms.add(semantic)
    for (const action of ACTION_WORDS) {
      const actionIndex = semantic.indexOf(action)
      if (actionIndex < 0) continue
      terms.add(action)
      const before = semantic.slice(0, actionIndex)
      const after = semantic.slice(actionIndex + action.length)
      if (before.length >= 2) terms.add(before.slice(-4))
      if (after.length >= 2) terms.add(after.slice(0, 4))
    }
    // 对没有明显动作词的中文名词短语保留尾部 2~4 字，覆盖常见部件名。
    for (let length = 2; length <= Math.min(4, semantic.length); length += 1) {
      terms.add(semantic.slice(-length))
    }
  }

  return Array.from(terms)
    .map((term) => term.trim())
    .filter((term) => term.length >= 2)
    .sort((left, right) => right.length - left.length)
    .slice(0, 12)
}

export function highlightHtml(value: unknown, query: unknown, className: string): string {
  const escaped = escapeHtml(value)
  const patterns = highlightTerms(query)
    .map((term) => escapeRegExp(escapeHtml(term)))
    .filter(Boolean)
  if (!patterns.length) return escaped
  return escaped.replace(new RegExp(`(${patterns.join('|')})`, 'gi'), `<mark class="${className}">$1</mark>`)
}
