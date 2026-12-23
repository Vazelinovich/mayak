// Плагин «Маяк» для DeepSeek Harness: уведомления на телефон и ответы с телефона.
// Канал: ntfy.sh, mayak-<код> (компьютер -> телефон), mayak-<код>-reply (телефон -> компьютер).

export const name = 'mayak'
export const inject = ['tools']

const DEFAULT_SERVER = 'https://ntfy.sh'

function normServer(value) {
  return String(value || DEFAULT_SERVER).replace(/\/+$/, '')
}

function formatTokens(n) {
  if (n >= 1e9) return (n / 1e9).toFixed(1).replace('.', ',') + 'B'
  if (n >= 1e6) return (n / 1e6).toFixed(0) + 'M'
  if (n >= 1e3) return (n / 1e3).toFixed(0) + 'K'
  return String(n)
}

export function apply(ctx, config = {}) {
  const server = normServer(config.server)
  const defaultCode = String(config.code || '').trim()

  const codeOf = (args) => String((args && args.code) || defaultCode).trim()

  async function post(topic, title, message, priority, tags) {
    const body = { topic, title: title || '', message: message || '', priority: Number(priority) || 3 }
    if (Array.isArray(tags) && tags.length) body.tags = tags
    const res = await fetch(server + '/', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json; charset=utf-8' },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(20000),
    })
    if (!res.ok) throw new Error('ntfy HTTP ' + res.status)
    let data = {}
    try { data = await res.json() } catch { /* ntfy may return empty body */ }
    return data
  }

  async function getReplies(code, since) {
    const url = server + '/' + encodeURIComponent('mayak-' + code + '-reply') + '/json?poll=1&since=' + encodeURIComponent(String(since || 'all'))
    const res = await fetch(url, { signal: AbortSignal.timeout(20000) })
    if (!res.ok) throw new Error('ntfy HTTP ' + res.status)
    const text = await res.text()
    const lines = text.split('\n').filter((l) => l.trim().length > 0)
    return lines.map((l) => { try { return JSON.parse(l) } catch { return null } }).filter(Boolean)
  }

  const txt = (s) => [{ type: 'text', text: s }]

  ctx.effect(() => ctx.tools.register({
    name: 'mayak_send',
    description: 'Send a notification to the user\'s Mayak phone app. Use for questions that need the user (priority 5, tags ["question"]), errors (tags ["rotating_light"]) and short status messages (priority 2-3, tags ["robot"]). Returns delivery details.',
    parameters: {
      type: 'object',
      properties: {
        title: { type: 'string', description: 'Short title, e.g. "Нужны данные" or "Готово".' },
        message: { type: 'string', description: 'Message text shown on the phone.' },
        priority: { type: 'integer', description: '1 (quiet stats) to 5 (urgent question). Default 3.' },
        tags: { type: 'array', items: { type: 'string' }, description: 'Optional ntfy tags, e.g. ["question"], ["robot"], ["rotating_light"], ["stats"].' },
        code: { type: 'string', description: 'Optional connection code; defaults to the code configured for the plugin.' },
      },
      required: ['title', 'message'],
      additionalProperties: false,
    },
    output: {
      schema: { type: 'object', properties: { ok: { type: 'boolean' }, id: { type: 'string' }, topic: { type: 'string' } } },
      render: (args, value) => txt('Отправлено на телефон: ' + (value && value.topic || '') + ' (id ' + (value && value.id || '?') + ')'),
    },
    execute: async (args) => {
      const code = codeOf(args)
      if (!code) throw new Error('Не задан код подключения: укажите его в настройках плагина (config.code) или параметром code.')
      const data = await post('mayak-' + code, args.title, args.message, args.priority || 3, args.tags)
      return { ok: true, id: data.id || '', topic: 'mayak-' + code }
    },
  }))

  ctx.effect(() => ctx.tools.register({
    name: 'mayak_replies',
    description: 'Read messages the user sent from the phone (Mayak reply channel). Returns new messages since the last check (or since a given time in seconds). Use before answering the user after they mention writing from the phone.',
    parameters: {
      type: 'object',
      properties: {
        since: { type: 'string', description: 'Optional lower bound: "all", or a Unix time in seconds, or a message id. Default: only new ones since the previous call.' },
        code: { type: 'string', description: 'Optional connection code; defaults to the plugin code.' },
      },
      additionalProperties: false,
    },
    output: {
      schema: { type: 'object' },
      render: (args, value) => txt('Ответов с телефона: ' + ((value && value.messages && value.messages.length) || 0)),
    },
    execute: async (args) => {
      const code = codeOf(args || {})
      if (!code) throw new Error('Не задан код подключения.')
      const since = (args && args.since) ? String(args.since) : 'all'
      const all = await getReplies(code, since)
      globalThis.__mayakSeen = globalThis.__mayakSeen || {}
      const key = server + '|' + code
      const seen = globalThis.__mayakSeen[key] || new Set()
      if ((args && args.since) || !globalThis.__mayakSeen[key]) {
        const out = all.map((m) => ({ id: m.id, time: m.time, message: m.message || '', title: m.title || '' })).slice(-30)
        for (const m of all) seen.add(m.id)
        globalThis.__mayakSeen[key] = seen
        return { messages: out }
      }
      const fresh = all.filter((m) => !seen.has(m.id))
      for (const m of fresh) seen.add(m.id)
      globalThis.__mayakSeen[key] = seen
      return { messages: fresh.map((m) => ({ id: m.id, time: m.time, message: m.message || '', title: m.title || '' })).slice(-30) }
    },
  }))

  ctx.effect(() => ctx.tools.register({
    name: 'mayak_stats',
    description: 'Compute the current session statistics (context usage %, turns, steps, tokens, cache hit %) from the session log and send them to the Mayak phone app as a quiet "stats" message. Always use this instead of guessing numbers.',
    parameters: {
      type: 'object',
      properties: {
        code: { type: 'string', description: 'Optional connection code; defaults to the plugin code.' },
      },
      additionalProperties: false,
    },
    output: {
      schema: { type: 'object' },
      render: (args, value) => txt('Статистика отправлена: ' + JSON.stringify(value && value.stats || {})),
    },
    execute: async (args, exec) => {
      const code = codeOf(args || {})
      if (!code) throw new Error('Не задан код подключения.')
      const agent = exec && exec.agent
      const sessions = ctx.get('sessions')
      const meter = ctx.get('tokenMeter')
      const session = agent && sessions ? sessions.get(agent.id) : undefined
      const stats = { ctx: -1, turns: 0, steps: 0, tokens: '0', cache: -1 }
      if (session) {
        try {
          if (meter) {
            const cp = meter.contextPressure(session) || {}
            if (cp.contextWindow && typeof cp.pressureTokens === 'number') {
              stats.ctx = Math.max(0, Math.min(100, Math.round((cp.pressureTokens / cp.contextWindow) * 100)))
            }
          }
        } catch { /* ignore */ }
        let input = 0, output = 0, cacheRead = 0
        try {
          for (const e of session.ownEvents()) {
            if (e.type === 'turn/start') stats.turns++
            else if (e.type === 'step/start') stats.steps++
            else if (e.type === 'assistant/message' && e.data && e.data.usage) {
              const u = e.data.usage
              input += u.inputTokens || 0
              output += u.outputTokens || 0
              cacheRead += u.cacheReadTokens || 0
            }
          }
        } catch { /* ignore */ }
        stats.tokens = formatTokens(input + output)
        if (input > 0) stats.cache = Math.min(100, Math.round((cacheRead / input) * 100))
      }
      const payload = { ctx: stats.ctx, turns: stats.turns, steps: stats.steps, tokens: stats.tokens, cache: stats.cache }
      const data = await post('mayak-' + code, 'stats', JSON.stringify(payload), 1, ['stats'])
      return { ok: true, id: data.id || '', stats: payload }
    },
  }))
}