export function highlightJson(source: string): string {
  let html = ''
  let index = 0
  while (index < source.length) {
    const char = source[index]
    if (char === '"') {
      let cursor = index + 1
      let content = ''
      while (cursor < source.length && source[cursor] !== '"') {
        if (source[cursor] === '\\' && cursor + 1 < source.length) {
          content += source[cursor] + source[cursor + 1]
          cursor += 2
          continue
        }
        content += source[cursor]
        cursor += 1
      }
      const closed = cursor < source.length
      let lookahead = closed ? cursor + 1 : cursor
      while (lookahead < source.length && /\s/.test(source[lookahead])) {
        lookahead += 1
      }
      const isKey = closed && source[lookahead] === ':'
      html += wrapToken('tok-punct', '"')
      html += wrapToken(isKey ? 'tok-key' : 'tok-string', content)
      if (closed) {
        html += wrapToken('tok-punct', '"')
        index = cursor + 1
      } else {
        index = cursor
      }
      continue
    }
    if ('{}[]:,'.includes(char)) {
      html += wrapToken('tok-punct', char)
      index += 1
      continue
    }
    if (char === '-' || (char >= '0' && char <= '9')) {
      const numberMatch = source.slice(index).match(/^-?\d+(\.\d+)?([eE][+-]?\d+)?/)
      if (numberMatch) {
        html += wrapToken('tok-number', numberMatch[0])
        index += numberMatch[0].length
        continue
      }
    }
    const literalMatch = source.slice(index, index + 5).match(/^(true|false|null)/)
    if (literalMatch) {
      html += wrapToken('tok-bool', literalMatch[0])
      index += literalMatch[0].length
      continue
    }
    html += escapeHtml(char)
    index += 1
  }
  return html
}

export function highlightYaml(source: string): string {
  return source.split('\n').map(highlightYamlLine).join('\n')
}

function highlightYamlLine(line: string): string {
  const commentMatch = line.match(/^(\s*)(#.*)$/)
  if (commentMatch) {
    return commentMatch[1] + wrapToken('tok-comment', commentMatch[2])
  }
  let html = ''
  let rest = line
  const indent = rest.match(/^\s*/)![0]
  html += indent
  rest = rest.slice(indent.length)
  while (rest.startsWith('- ') || rest === '-') {
    html += wrapToken('tok-punct', '-')
    rest = rest.slice(1)
    const gap = rest.match(/^\s*/)![0]
    html += gap
    rest = rest.slice(gap.length)
  }
  const keyMatch = rest.match(/^([^:]+?):(?=\s|$)/)
  if (keyMatch) {
    html += wrapToken('tok-key', keyMatch[1]) + wrapToken('tok-punct', ':')
    rest = rest.slice(keyMatch[0].length)
    const gap = rest.match(/^\s*/)![0]
    html += gap
    rest = rest.slice(gap.length)
  }
  const trailing = rest.match(/\s*$/)![0]
  const scalar = rest.slice(0, rest.length - trailing.length)
  html += highlightYamlScalar(scalar) + trailing
  return html
}

function highlightYamlScalar(scalar: string): string {
  if (scalar === '') {
    return ''
  }
  if (/^-?\d+(\.\d+)?$/.test(scalar)) {
    return wrapToken('tok-number', scalar)
  }
  if (/^(true|false|null)$/.test(scalar)) {
    return wrapToken('tok-bool', scalar)
  }
  const quote = scalar[0]
  if ((quote === '"' || quote === "'") && scalar.length >= 2 && scalar.endsWith(quote)) {
    return (
      wrapToken('tok-punct', quote) +
      wrapToken('tok-string', scalar.slice(1, -1)) +
      wrapToken('tok-punct', quote)
    )
  }
  return wrapToken('tok-string', scalar)
}

function wrapToken(className: string, text: string): string {
  return `<span class="${className}">${escapeHtml(text)}</span>`
}

function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}
