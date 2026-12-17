// 轻量 Markdown 渲染器（仅支持种子内容所需的语法子集）
function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

export function renderMarkdown(md: string): string {
  let text = escapeHtml(md)

  // 围栏代码块
  text = text.replace(/```(\w*)\n([\s\S]*?)```/g, (_m, _lang, code) => {
    return `<pre class="code-block"><code>${code.trim()}</code></pre>`
  })

  // 行内代码（在代码块之后处理，避免冲突）
  text = text.replace(/`([^`\n]+)`/g, '<code class="inline-code">$1</code>')

  // 标题
  text = text.replace(/^### (.*)$/gm, '<h4>$1</h4>')
  text = text.replace(/^## (.*)$/gm, '<h3>$1</h3>')
  text = text.replace(/^# (.*)$/gm, '<h2>$1</h2>')

  // 粗体
  text = text.replace(/\*\*([^*\n]+)\*\*/g, '<strong>$1</strong>')

  // 无序列表
  text = text.replace(/^[-*] (.*)$/gm, '<li>$1</li>')
  text = text.replace(/(<li>[\s\S]*?<\/li>)(?!\s*<li>)/g, '<ul>$1</ul>')

  // 有序列表
  text = text.replace(/^\d+\. (.*)$/gm, '<li>$1</li>')

  // 段落：把连续非块级元素行包裹成 <p>
  text = text
    .split(/\n{2,}/)
    .map((block) => {
      const trimmed = block.trim()
      if (!trimmed) return ''
      if (/^<(h\d|ul|pre|ol)/.test(trimmed)) return trimmed
      return `<p>${trimmed.replace(/\n/g, '<br/>')}</p>`
    })
    .join('\n')

  return text
}
