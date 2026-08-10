import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import Chat from './Chat'

const apiMocks = vi.hoisted(() => ({
  askChatQuestion: vi.fn(),
  createChatSession: vi.fn(),
  deleteChatSession: vi.fn(),
  getChatIndexStatus: vi.fn(),
  getChatSession: vi.fn(),
  getJobs: vi.fn(),
  listChatSessions: vi.fn(),
  prepareChatIndex: vi.fn(),
}))

vi.mock('../components/AppLayout', () => ({
  default: ({ children }) => <main>{children}</main>,
}))

vi.mock('../api/jobs', () => ({
  getJobs: apiMocks.getJobs,
}))

vi.mock('../api/chat', () => ({
  askChatQuestion: apiMocks.askChatQuestion,
  createChatSession: apiMocks.createChatSession,
  deleteChatSession: apiMocks.deleteChatSession,
  getChatIndexStatus: apiMocks.getChatIndexStatus,
  getChatSession: apiMocks.getChatSession,
  listChatSessions: apiMocks.listChatSessions,
  prepareChatIndex: apiMocks.prepareChatIndex,
}))

function response(data) {
  return Promise.resolve({ data })
}

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

function readyStatus(overrides = {}) {
  return {
    status: 'READY',
    message: 'Candidate knowledge is ready.',
    indexedResumeCount: 2,
    eligibleResumeCount: 2,
    totalResumeCount: 2,
    staleChunkCount: 0,
    failedChunkCount: 0,
    partialResumeCount: 0,
    unindexedResumeCount: 0,
    ...overrides,
  }
}

function setupDefaultMocks(status = readyStatus()) {
  apiMocks.getJobs.mockResolvedValue({ data: [{ id: 1, title: 'Backend Engineer' }] })
  apiMocks.getChatIndexStatus.mockResolvedValue({ data: status })
  apiMocks.listChatSessions.mockResolvedValue({ data: [] })
  apiMocks.getChatSession.mockResolvedValue({ data: { messages: [] } })
}

beforeEach(() => {
  Object.values(apiMocks).forEach((mock) => mock.mockReset())
  Element.prototype.scrollIntoView = vi.fn()
})

afterEach(() => {
  cleanup()
})

describe('Chat', () => {
  test('enables questions when candidate knowledge is ready without exposing embedding internals', async () => {
    setupDefaultMocks()

    render(<Chat />)

    expect(await screen.findByRole('heading', { name: 'Recruitment Chat' })).toBeInTheDocument()
    await screen.findByText('Candidate knowledge is ready.')
    expect(screen.getByText('2/2 resumes ready')).toBeInTheDocument()
    expect(screen.getByRole('textbox', { name: 'Ask about candidates' })).toBeEnabled()
    expect(screen.getByRole('button', { name: 'Send question' })).toBeDisabled()
    expect(screen.queryByText(/embedding|768|gemini/i)).not.toBeInTheDocument()
  })

  test('blocks questions for unavailable knowledge states and explains the next action', async () => {
    setupDefaultMocks(readyStatus({ status: 'STALE', message: 'Candidate knowledge is stale.', staleChunkCount: 2 }))

    render(<Chat />)

    await screen.findByText('Candidate knowledge is stale.')
    expect(screen.getByRole('textbox', { name: 'Ask about candidates' })).toBeDisabled()
    expect(screen.getByText('Prepare candidate knowledge before asking.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Prepare candidate knowledge' })).toBeEnabled()
  })

  test('shows partial knowledge as answerable but visibly incomplete', async () => {
    setupDefaultMocks(readyStatus({ status: 'PARTIAL', message: 'Candidate knowledge is partially ready.', indexedResumeCount: 1, eligibleResumeCount: 2, partialResumeCount: 1 }))

    render(<Chat />)

    await screen.findByText('Candidate knowledge is partially ready.')
    expect(screen.getByText('1/2 resumes ready - 1 partial')).toBeInTheDocument()
    expect(screen.getByRole('textbox', { name: 'Ask about candidates' })).toBeEnabled()
  })

  test('ignores stale job-load responses after switching jobs', async () => {
    const user = userEvent.setup()
    const jobOneStatus = deferred()
    const jobOneSessions = deferred()
    apiMocks.getJobs.mockResolvedValue({ data: [{ id: 1, title: 'Backend Engineer' }, { id: 2, title: 'Data Engineer' }] })
    apiMocks.getChatIndexStatus.mockImplementation((jobId) => {
      if (String(jobId) === '1') return jobOneStatus.promise
      return response(readyStatus({ message: 'Data role knowledge is ready.' }))
    })
    apiMocks.listChatSessions.mockImplementation((jobId) => {
      if (String(jobId) === '1') return jobOneSessions.promise
      return response([{ id: 22, title: 'New Session', updatedAt: null }])
    })
    apiMocks.getChatSession.mockResolvedValue({ data: { messages: [{ id: 220, role: 'ASSISTANT', content: 'Fresh job answer', sources: [], createdAt: null }] } })

    render(<Chat />)

    const jobSelect = await screen.findByLabelText('Job')
    await user.selectOptions(jobSelect, '2')
    jobOneStatus.resolve({ data: readyStatus({ message: 'Old role knowledge is ready.' }) })
    jobOneSessions.resolve({ data: [{ id: 11, title: 'Old Session', updatedAt: null }] })

    await screen.findByText('Data role knowledge is ready.')
    expect(screen.getByText('New Session')).toBeInTheDocument()
    expect(screen.getByText('Fresh job answer')).toBeInTheDocument()
    expect(screen.queryByText('Old Session')).not.toBeInTheDocument()
    expect(screen.queryByText('Old role knowledge is ready.')).not.toBeInTheDocument()
  })

  test('deletes a conversation through an accessible icon button', async () => {
    const user = userEvent.setup()
    apiMocks.getJobs.mockResolvedValue({ data: [{ id: 1, title: 'Backend Engineer' }] })
    apiMocks.getChatIndexStatus.mockResolvedValue({ data: readyStatus() })
    apiMocks.listChatSessions.mockResolvedValue({ data: [{ id: 7, title: 'Screening chat', updatedAt: null }] })
    apiMocks.getChatSession.mockResolvedValue({ data: { messages: [] } })
    apiMocks.deleteChatSession.mockResolvedValue({ data: null })

    render(<Chat />)

    await screen.findByText('Screening chat')
    await user.click(screen.getByRole('button', { name: 'Delete conversation Screening chat' }))

    await waitFor(() => expect(apiMocks.deleteChatSession).toHaveBeenCalledWith('1', 7))
    expect(screen.queryByText('Screening chat')).not.toBeInTheDocument()
  })

  test('submits with Enter, preserves Shift Enter, and enforces the 2000 character limit', async () => {
    const user = userEvent.setup()
    setupDefaultMocks()
    apiMocks.askChatQuestion.mockResolvedValue({
      data: {
        sessionId: 9,
        userMessage: { id: 1, role: 'USER', content: 'Which candidate is strongest?', sources: [], createdAt: null },
        assistantMessage: { id: 2, role: 'ASSISTANT', content: 'Avery is strongest.', sources: [{ chunkId: 4, candidateName: 'Avery', resumeFileName: 'avery.pdf', excerpt: 'Relevant Java and Spring work.' }], createdAt: null },
      },
    })

    render(<Chat />)

    const question = await screen.findByRole('textbox', { name: 'Ask about candidates' })
    await user.type(question, 'Line one{Shift>}{Enter}{/Shift}Line two')
    expect(question).toHaveValue('Line one\nLine two')
    await user.clear(question)
    fireEvent.change(question, { target: { value: 'x'.repeat(2005) } })
    expect(screen.getByText('2000/2000')).toBeInTheDocument()
    await user.clear(question)
    await user.type(question, 'Which candidate is strongest?')
    await user.keyboard('{Enter}')

    await waitFor(() => expect(apiMocks.askChatQuestion).toHaveBeenCalledWith('1', { sessionId: null, question: 'Which candidate is strongest?' }))
    expect(await screen.findByText('Avery is strongest.')).toBeInTheDocument()
    const sources = screen.getByText('Sources').closest('details')
    expect(within(sources).getByText('Avery - avery.pdf')).toBeInTheDocument()
  })
})