import { marked } from 'marked'
import DOMPurify from 'dompurify'

const CODE_COPY_BUTTON = '<button class="copilot-code-copy" type="button" aria-label="复制代码"><i class="fa-regular fa-copy" aria-hidden="true"></i></button>'

export function renderMarkdown(text: string): string {
  const html = marked.parse(String(text ?? ''), { async: false, gfm: true, breaks: true })
  return DOMPurify.sanitize(injectCodeCopyButtons(String(html)))
}

const CITATION_PATTERN = /\[(\d+(?:[,，、]\s*\d+)*|\d+\s*[-~至]\s*\d+)\]/g

/** 展开 "[1,3,5]" 或 "[2-4]" 为数字数组；非法输入返回空数组。 */
function expandCitationGroup(group: string): number[] {
  const range = group.trim().match(/^(\d+)\s*[-~至]\s*(\d+)$/)
  if (range) {
    const start = Number(range[1])
    const end = Number(range[2])
    const step = start <= end ? 1 : -1
    const result: number[] = []
    for (let value = start; value !== end + step; value += step) result.push(value)
    return result
  }
  return group
    .split(/[,，、]/)
    .map((part) => Number(part.trim()))
    .filter((number) => Number.isFinite(number))
}

/** 代码块右上角注入"一键复制"按钮（触控屏友好，无需长按选中）。 */
function injectCodeCopyButtons(html: string): string {
  return html.replace(/<pre(?![^>]*class=)[^>]*>/g, '<pre class="copilot-pre">')
    .replace(/<pre class="copilot-pre">/g, `<pre class="copilot-pre">${CODE_COPY_BUTTON}`)
}

/**
 * 带内联引用的 Markdown 渲染：把 [1]、[1,2]、[2-4] 替换为可点击的 <sup> 锚点。
 * 仅当编号落在 references 范围内；越界索引保留原文，避免引用条与正文脱节。
 * hover 提示直接带出对应引用条卡片的标题与页码，与上方引用条呼应。
 * 回答中极少出现代码块/链接（RAG prompt 已禁止），因此不做块级转义。
 */
export function renderMarkdownWithCitations(text: string, references?: unknown[] | null): string {
  const source = String(text ?? '')
  const referenceCount = Array.isArray(references) ? references.length : 0
  if (!referenceCount) return renderMarkdown(source)
  const refs = (Array.isArray(references) ? references : []) as Array<{ title?: string; page?: number | string }>
  const withAnchors = source.replace(CITATION_PATTERN, (match, group) => {
    const valid = expandCitationGroup(String(group)).filter((index) => index >= 1 && index <= referenceCount)
    if (!valid.length) return match
    const hints = valid.map((index) => {
      const ref = refs[index - 1]
      const name = ref?.title || '引用来源'
      const pageText = ref?.page != null ? `第${ref.page} 页` : ''
      return pageText ? `${name} ${pageText}` : name
    }).join('；')
    return `<sup class="copilot-citation" data-cites="${valid.join(',')}" title="${hints}">[${valid.join(',')}]</sup>`
  })
  const html = marked.parse(withAnchors, { async: false, gfm: true, breaks: true })
  return DOMPurify.sanitize(injectCodeCopyButtons(String(html)), { ADD_ATTR: ['data-cites'] })
}
