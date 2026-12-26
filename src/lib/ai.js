// AI layer — DevSocio's "AI-native" features (PRD §4).
//
// The browser ALWAYS calls our own serverless proxy at /api/ai, which holds
// the OpenRouter key server-side (see api/ai.js) and enforces auth + rate
// limits. No AI provider key ever ships in the client bundle. Every caller has
// a local fallback so the UI never breaks if the proxy is unavailable.

import { auth } from '../firebase'
import { apiErrorMessage } from './api'

export const aiEnabled = () => true

// Call our serverless proxy (key stays on the server).
async function chatViaProxy(messages, { temperature, maxTokens }) {
  const token = await auth?.currentUser?.getIdToken()
  const res = await fetch('/api/ai', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: JSON.stringify({ messages, temperature, maxTokens }),
  })
  const data = await res.json().catch(() => ({}))
  if (!res.ok) {
    throw new Error(apiErrorMessage(data, res.status, 'AI request failed'))
  }
  if (!data.text) throw new Error('Empty AI response')
  return data.text
}

async function chat(messages, { temperature = 0.7, maxTokens = 500 } = {}) {
  return chatViaProxy(messages, { temperature, maxTokens })
}

// Pull the first JSON object/array out of a model response (handles ```json
// fences and trailing prose) by matching balanced brackets outside strings.
function extractJSON(text) {
  const raw = String(text || '')
  const fenced = raw.match(/```(?:json)?\s*([\s\S]*?)```/i)
  const candidate = (fenced ? fenced[1] : raw).trim()
  const start = candidate.search(/[[{]/)
  if (start === -1) throw new Error('No JSON found in model output')
  const open = candidate[start]
  const close = open === '{' ? '}' : ']'
  let depth = 0
  let inString = false
  let escaped = false
  for (let i = start; i < candidate.length; i++) {
    const ch = candidate[i]
    if (inString) {
      if (escaped) escaped = false
      else if (ch === '\\') escaped = true
      else if (ch === '"') inString = false
      continue
    }
    if (ch === '"') { inString = true; continue }
    if (ch === open) depth++
    else if (ch === close) {
      depth--
      if (depth === 0) {
        return JSON.parse(candidate.slice(start, i + 1))
      }
    }
  }
  throw new Error('Incomplete JSON in model output')
}

// ---------- §4.1 Post analysis (one short, type-aware line) ----------
const POST_DIRECTIVE = {
  'Code Snippet': 'Explain in ONE sentence what this code does and why it is useful.',
  'Project Showcase': 'Rate the project concept out of 10 and give ONE concrete next step.',
  'Idea Post': 'Give a market score out of 10, then ONE strength and ONE risk.',
  'Dev Meme': 'Rate the humor out of 10 in ONE witty line.',
  'Question / Help': 'Give ONE concise first-pass answer or debugging direction.',
  'Opinion / Take': 'Offer ONE thoughtful counter-argument.',
}

export async function analyzePost(type, content) {
  const directive = POST_DIRECTIVE[type] || 'Give one short, useful insight.'
  return chat(
    [
      {
        role: 'system',
        content:
          'You are DevSocio AI, a sharp, friendly assistant for developers. ' +
          'Reply with a single short line (max 30 words). No preamble, no markdown.',
      },
      { role: 'user', content: `Post type: ${type}\n${directive}\n\nPost:\n"""${content}"""` },
    ],
    { temperature: 0.6, maxTokens: 120 },
  )
}

// ---------- §4.1 Idea scoring (structured) ----------
export async function scoreIdea(text) {
  const raw = await chat(
    [
      {
        role: 'system',
        content:
          'You are DevSocio AI, a startup analyst. Score the idea and respond ONLY with ' +
          'minified JSON of shape: {"score":number 0-10 one decimal,"strengths":[3 short strings],' +
          '"weaknesses":[3 short strings],"competitors":[2-3 real product names]}. No prose.',
      },
      { role: 'user', content: `Idea:\n"""${text}"""` },
    ],
    { temperature: 0.5, maxTokens: 400 },
  )
  const obj = extractJSON(raw)
  return {
    score: Math.max(0, Math.min(10, Number(obj.score) || 0)),
    strengths: (obj.strengths || []).slice(0, 3).map(String),
    weaknesses: (obj.weaknesses || []).slice(0, 3).map(String),
    competitors: (obj.competitors || []).slice(0, 3).map(String),
  }
}

// ---------- §4.1 Bio generator ----------
export async function generateBio({ techStack = [], devLevel = 'Builder', lookingForCofounder = false } = {}) {
  const text = await chat(
    [
      {
        role: 'system',
        content:
          'You write punchy developer bios for a dev social network. ' +
          'Max 160 characters, first person, no hashtags, no quotes, one line.',
      },
      {
        role: 'user',
        content:
          `Level: ${devLevel}. Stack: ${techStack.join(', ') || 'generalist'}. ` +
          `${lookingForCofounder ? 'Looking for a co-founder.' : 'Open to collaborations.'}`,
      },
    ],
    { temperature: 0.9, maxTokens: 90 },
  )
  return text.replace(/^["']|["']$/g, '').slice(0, 160)
}
