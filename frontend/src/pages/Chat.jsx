import { useEffect, useMemo, useRef, useState } from 'react'
import { BotMessageSquare, BriefcaseBusiness, ChevronDown, MessageSquarePlus, RefreshCw, Send, Trash2 } from 'lucide-react'
import AppLayout from '../components/AppLayout'
import { Button } from '../components/ui/button'
import { getJobs } from '../api/jobs'
import {
  askChatQuestion,
  createChatSession,
  deleteChatSession,
  getChatIndexStatus,
  getChatSession,
  listChatSessions,
  prepareChatIndex,
} from '../api/chat'
import { cn } from '../lib/utils'

const suggestions = [
  'Who are the strongest candidates for this role?',
  "Compare the top candidates' relevant experience.",
  'Which candidates are missing required skills?',
  'Who has experience with the required technologies?',
  'Summarize the main strengths and gaps.',
]

const answerableStatuses = new Set(['READY', 'PARTIAL'])

function messageFrom(error, fallback) {
  return error?.response?.data?.message || fallback
}

function formatTime(value) {
  if (!value) return ''
  return new Intl.DateTimeFormat(undefined, { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' }).format(new Date(value))
}

function canAsk(indexStatus) {
  return answerableStatuses.has(indexStatus?.status)
}

function knowledgeSummary(indexStatus) {
  if (!indexStatus) return ''
  const indexed = indexStatus.indexedResumeCount ?? 0
  const eligible = indexStatus.eligibleResumeCount ?? indexStatus.totalResumeCount ?? 0
  const stale = indexStatus.staleChunkCount || 0
  const failed = indexStatus.failedChunkCount || 0
  const parts = [`${indexed}/${eligible} resumes ready`]
  if (indexStatus.partialResumeCount) parts.push(`${indexStatus.partialResumeCount} partial`)
  if (indexStatus.unindexedResumeCount) parts.push(`${indexStatus.unindexedResumeCount} not prepared`)
  if (failed) parts.push(`${failed} failed chunks`)
  if (stale) parts.push('refresh recommended')
  return parts.join(' - ')
}

function knowledgeTone(status) {
  if (status === 'READY') return 'text-emerald-300'
  if (status === 'PARTIAL') return 'text-amber-300'
  if (status === 'STALE' || status === 'FAILED') return 'text-red-300'
  return 'text-muted-foreground'
}

function prepareDisabledReason(selectedJobId, preparing, indexStatus) {
  if (!selectedJobId) return 'Select a job first.'
  if (preparing || indexStatus?.status === 'INDEXING') return 'Candidate knowledge is already being prepared.'
  if (indexStatus?.status === 'EMPTY') return 'Upload resumes before preparing candidate knowledge.'
  return ''
}

function sendDisabledReason(selectedJobId, readyToAsk, sending) {
  if (!selectedJobId) return 'Select a job first.'
  if (sending) return 'The assistant is already answering.'
  if (!readyToAsk) return 'Prepare candidate knowledge before asking.'
  return ''
}

export default function Chat() {
  const [jobs, setJobs] = useState([])
  const [selectedJobId, setSelectedJobId] = useState('')
  const [indexStatus, setIndexStatus] = useState(null)
  const [sessions, setSessions] = useState([])
  const [activeSessionId, setActiveSessionId] = useState(null)
  const [messages, setMessages] = useState([])
  const [question, setQuestion] = useState('')
  const [loading, setLoading] = useState(true)
  const [preparing, setPreparing] = useState(false)
  const [sending, setSending] = useState(false)
  const [error, setError] = useState('')
  const bottomRef = useRef(null)
  const loadRequestRef = useRef(0)
  const prepareInFlightRef = useRef(false)
  const sendInFlightRef = useRef(false)
  const skipSessionLoadRef = useRef(null)

  const selectedJob = useMemo(() => jobs.find((job) => String(job.id) === String(selectedJobId)), [jobs, selectedJobId])
  const readyToAsk = canAsk(indexStatus)
  const prepareReason = prepareDisabledReason(selectedJobId, preparing, indexStatus)
  const sendReason = sendDisabledReason(selectedJobId, readyToAsk, sending)

  useEffect(() => {
    let active = true
    getJobs()
      .then((response) => {
        if (!active) return
        const jobList = response.data || []
        setJobs(jobList)
        setSelectedJobId(jobList[0]?.id ? String(jobList[0].id) : '')
      })
      .catch((err) => setError(messageFrom(err, 'Jobs could not be loaded.')))
      .finally(() => active && setLoading(false))
    return () => { active = false }
  }, [])

  useEffect(() => {
    if (!selectedJobId) return
    const requestId = loadRequestRef.current + 1
    loadRequestRef.current = requestId

    Promise.all([getChatIndexStatus(selectedJobId), listChatSessions(selectedJobId)])
      .then(([statusResponse, sessionsResponse]) => {
        if (loadRequestRef.current !== requestId) return
        setIndexStatus(statusResponse.data)
        const loadedSessions = sessionsResponse.data || []
        setSessions(loadedSessions)
        if (loadedSessions[0]?.id) setActiveSessionId(loadedSessions[0].id)
      })
      .catch((err) => {
        if (loadRequestRef.current === requestId) setError(messageFrom(err, 'Chat could not be loaded.'))
      })
  }, [selectedJobId])

  useEffect(() => {
    if (!selectedJobId || !activeSessionId) return
    if (String(skipSessionLoadRef.current) === String(activeSessionId)) {
      skipSessionLoadRef.current = null
      return
    }
    const requestId = loadRequestRef.current
    getChatSession(selectedJobId, activeSessionId)
      .then((response) => {
        if (loadRequestRef.current === requestId) setMessages(response.data?.messages || [])
      })
      .catch((err) => {
        if (loadRequestRef.current === requestId) setError(messageFrom(err, 'This conversation is no longer available.'))
      })
  }, [selectedJobId, activeSessionId])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages, sending])

  async function handlePrepare() {
    if (!selectedJobId || prepareReason || prepareInFlightRef.current) return
    prepareInFlightRef.current = true
    setPreparing(true)
    setError('')
    try {
      await prepareChatIndex(selectedJobId)
      const status = await getChatIndexStatus(selectedJobId)
      setIndexStatus(status.data)
    } catch (err) {
      setError(messageFrom(err, 'Some resumes could not be prepared. You can retry.'))
    } finally {
      prepareInFlightRef.current = false
      setPreparing(false)
    }
  }

  async function handleNewSession() {
    if (!selectedJobId) return
    setError('')
    try {
      const response = await createChatSession(selectedJobId, {})
      const session = response.data.session
      setSessions((current) => [session, ...current])
      setActiveSessionId(session.id)
      setMessages([])
    } catch (err) {
      setError(messageFrom(err, 'A new conversation could not be created.'))
    }
  }

  async function handleDeleteSession(id) {
    if (!selectedJobId || !id) return
    setError('')
    try {
      await deleteChatSession(selectedJobId, id)
      setSessions((current) => current.filter((session) => session.id !== id))
      if (activeSessionId === id) {
        setActiveSessionId(null)
        setMessages([])
      }
    } catch (err) {
      setError(messageFrom(err, 'This conversation is no longer available.'))
    }
  }

  async function submitQuestion(text = question) {
    const trimmed = text.trim()
    if (!trimmed || !selectedJobId || !readyToAsk || sending || sendInFlightRef.current) return
    sendInFlightRef.current = true
    setSending(true)
    setError('')
    setQuestion('')
    try {
      const response = await askChatQuestion(selectedJobId, { sessionId: activeSessionId, question: trimmed })
      skipSessionLoadRef.current = response.data.sessionId
      setActiveSessionId(response.data.sessionId)
      setMessages((current) => [...current, response.data.userMessage, response.data.assistantMessage])
      const loadedSessions = await listChatSessions(selectedJobId)
      setSessions(loadedSessions.data || [])
    } catch (err) {
      setQuestion(trimmed)
      setError(messageFrom(err, 'The answer could not be generated right now.'))
    } finally {
      sendInFlightRef.current = false
      setSending(false)
    }
  }

  function handleJobChange(event) {
    loadRequestRef.current += 1
    setSelectedJobId(event.target.value)
    setError('')
    setIndexStatus(null)
    setSessions([])
    setActiveSessionId(null)
    setMessages([])
    setSending(false)
    setPreparing(false)
  }

  function handleKeyDown(event) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      submitQuestion()
    }
  }

  return (
    <AppLayout>
      <div className="flex min-h-[calc(100vh-8rem)] flex-col gap-4 lg:flex-row">
        <aside className="w-full border-b border-border pb-4 lg:w-80 lg:border-b-0 lg:border-r lg:pb-0 lg:pr-4">
          <div className="mb-4">
            <h1 className="text-2xl font-semibold text-foreground">Recruitment Chat</h1>
            <p className="mt-1 text-sm text-muted-foreground">Grounded answers from your job, resumes, and saved screening results.</p>
          </div>

          <label className="mb-2 block text-xs font-semibold uppercase tracking-wide text-muted-foreground" htmlFor="chat-job">Job</label>
          <div className="relative">
            <BriefcaseBusiness className="pointer-events-none absolute left-3 top-3 h-4 w-4 text-muted-foreground" />
            <select
              id="chat-job"
              value={selectedJobId}
              onChange={handleJobChange}
              className="h-11 w-full appearance-none rounded border border-border bg-card pl-9 pr-9 text-sm text-foreground outline-none focus:border-blue-400"
            >
              {jobs.map((job) => <option key={job.id} value={job.id}>{job.title}</option>)}
            </select>
            <ChevronDown className="pointer-events-none absolute right-3 top-3 h-4 w-4 text-muted-foreground" />
          </div>

          <div className="mt-4 rounded border border-border bg-card p-3">
            <div className="flex items-center justify-between gap-3">
              <div>
                <p className="text-sm font-medium text-foreground">Knowledge</p>
                <p className="mt-1 text-xs text-muted-foreground" aria-live="polite">{indexStatus?.message || 'Select a job to check candidate knowledge.'}</p>
              </div>
              <Button type="button" size="icon" variant="secondary" onClick={handlePrepare} disabled={Boolean(prepareReason)} title={prepareReason || 'Prepare candidate knowledge'} aria-label="Prepare candidate knowledge">
                <RefreshCw className={cn('h-4 w-4', preparing && 'animate-spin')} />
              </Button>
            </div>
            {indexStatus ? <p className={cn('mt-2 text-xs', knowledgeTone(indexStatus.status))}>{knowledgeSummary(indexStatus)}</p> : null}
            {prepareReason ? <p className="mt-2 text-xs text-muted-foreground">{prepareReason}</p> : null}
          </div>

          <div className="mt-4 flex items-center justify-between gap-3">
            <p className="text-sm font-semibold text-foreground">Conversations</p>
            <Button type="button" size="icon" variant="ghost" onClick={handleNewSession} disabled={!selectedJobId} title="New conversation" aria-label="New conversation">
              <MessageSquarePlus className="h-4 w-4" />
            </Button>
          </div>
          <div className="mt-2 max-h-80 space-y-2 overflow-auto pr-1">
            {sessions.map((session) => (
              <div key={session.id} className={cn('flex items-center gap-2 rounded border px-3 py-2 transition-colors', activeSessionId === session.id ? 'border-blue-400 bg-blue-500/10' : 'border-border bg-card hover:border-slate-600')}>
                <button
                  type="button"
                  onClick={() => setActiveSessionId(session.id)}
                  className="min-w-0 flex-1 text-left outline-none focus-visible:ring-2 focus-visible:ring-blue-400"
                  aria-current={activeSessionId === session.id ? 'true' : undefined}
                >
                  <span className="block truncate text-sm font-medium text-foreground">{session.title}</span>
                  <span className="mt-1 block text-xs text-muted-foreground">{formatTime(session.updatedAt)}</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleDeleteSession(session.id)}
                  className="rounded p-1 text-muted-foreground outline-none transition-colors hover:text-red-300 focus-visible:ring-2 focus-visible:ring-blue-400"
                  aria-label={`Delete conversation ${session.title}`}
                >
                  <Trash2 className="h-3.5 w-3.5" />
                </button>
              </div>
            ))}
            {!sessions.length ? <p className="rounded border border-dashed border-border p-3 text-sm text-muted-foreground">No conversations yet.</p> : null}
          </div>
        </aside>

        <section className="flex min-h-[560px] flex-1 flex-col rounded border border-border bg-card">
          <div className="border-b border-border px-4 py-3">
            <p className="font-medium text-foreground">{selectedJob?.title || 'Recruitment assistant'}</p>
            {error ? <p className="mt-1 text-sm text-red-300" role="alert">{error}</p> : null}
          </div>

          <div className="flex-1 overflow-auto p-4">
            {loading ? <p className="text-sm text-muted-foreground" aria-live="polite">Loading chat...</p> : null}
            {!loading && !jobs.length ? <p className="text-sm text-muted-foreground">Create a job and upload resumes before using recruitment chat.</p> : null}
            {!messages.length && selectedJobId ? (
              <div className="flex h-full flex-col items-center justify-center text-center">
                <BotMessageSquare className="h-10 w-10 text-muted-foreground" />
                <p className="mt-3 font-medium text-foreground">Ask about candidates for this job</p>
                <div className="mt-5 flex max-w-2xl flex-wrap justify-center gap-2">
                  {suggestions.map((item) => (
                    <button key={item} type="button" onClick={() => submitQuestion(item)} disabled={!readyToAsk || sending} className="rounded border border-border bg-secondary px-3 py-2 text-xs text-muted-foreground transition-colors hover:border-slate-500 hover:text-foreground disabled:cursor-not-allowed disabled:opacity-50">
                      {item}
                    </button>
                  ))}
                </div>
              </div>
            ) : null}
            <div className="space-y-4">
              {messages.map((message) => (
                <article key={message.id} className={cn('max-w-3xl rounded border p-3', message.role === 'USER' ? 'ml-auto border-blue-400/40 bg-blue-500/10' : 'border-border bg-slate-950/40')}>
                  <p className="whitespace-pre-wrap text-sm leading-6 text-foreground">{message.content}</p>
                  {message.sources?.length ? (
                    <details className="mt-3">
                      <summary className="cursor-pointer text-xs font-medium text-muted-foreground">Sources</summary>
                      <div className="mt-2 space-y-2">
                        {message.sources.map((source) => (
                          <div key={source.chunkId} className="rounded border border-border bg-background/60 p-2">
                            <p className="text-xs font-medium text-foreground">{source.candidateName} - {source.resumeFileName}</p>
                            <p className="mt-1 text-xs leading-5 text-muted-foreground">{source.excerpt}</p>
                          </div>
                        ))}
                      </div>
                    </details>
                  ) : null}
                  <p className="mt-2 text-[11px] text-muted-foreground">{formatTime(message.createdAt)}</p>
                </article>
              ))}
              {sending ? <p className="text-sm text-muted-foreground" aria-live="polite">Thinking...</p> : null}
              <div ref={bottomRef} />
            </div>
          </div>

          <form className="border-t border-border p-4" onSubmit={(event) => { event.preventDefault(); submitQuestion() }}>
            <label htmlFor="chat-question" className="sr-only">Ask about candidates</label>
            <div className="flex gap-3">
              <textarea
                id="chat-question"
                value={question}
                onChange={(event) => setQuestion(event.target.value.slice(0, 2000))}
                onKeyDown={handleKeyDown}
                placeholder={readyToAsk ? 'Ask about your candidates...' : 'Prepare candidate knowledge before asking.'}
                className="min-h-12 flex-1 resize-none rounded border border-border bg-background px-3 py-3 text-sm text-foreground outline-none focus:border-blue-400"
                disabled={!selectedJobId || !readyToAsk || sending}
                aria-describedby={sendReason ? 'chat-send-disabled-reason' : undefined}
              />
              <Button type="submit" size="icon" disabled={!question.trim() || !selectedJobId || !readyToAsk || sending} title={sendReason || 'Send question'} aria-label="Send question">
                <Send className="h-4 w-4" />
              </Button>
            </div>
            {sendReason ? <p id="chat-send-disabled-reason" className="mt-2 text-xs text-muted-foreground">{sendReason}</p> : null}
            <p className="mt-2 text-xs text-muted-foreground">{question.length}/2000</p>
          </form>
        </section>
      </div>
    </AppLayout>
  )
}
