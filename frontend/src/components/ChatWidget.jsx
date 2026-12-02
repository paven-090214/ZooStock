import { useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router'
import { Client } from '@stomp/stompjs'
import { useAuth } from '../auth/auth'
import { api } from '../lib/api'

// 백엔드 VARCHAR(255)와 같은 최대 길이.
const MAX_LENGTH = 255
// 화면에 남겨 둘 최대 메시지 수. 오래 켜 둬도 목록이 끝없이 커지지 않게 한다.
const KEEP = 200

const timeText = (value) =>
  value
    ? new Intl.DateTimeFormat('ko-KR', {
        hour: '2-digit',
        minute: '2-digit',
        timeZone: 'Asia/Seoul',
      }).format(new Date(value))
    : ''

// 응답에 chatId가 없어서, 보낸 사람·내용·시각을 묶어 같은 메시지인지 판단한다.
// (지난 메시지 조회와 실시간 수신이 겹칠 때 중복을 막는 용도)
const signature = (chat) => `${chat.sentAt}|${chat.memberName}|${chat.content}`

function merge(previous, incoming) {
  const seen = new Set(previous.map(signature))
  const added = incoming.filter((chat) => !seen.has(signature(chat)))
  if (added.length === 0) return previous
  return [...previous, ...added]
    .sort((a, b) => new Date(a.sentAt) - new Date(b.sentAt))
    .slice(-KEEP)
}

// 개발 서버는 vite 프록시가, 배포 서버는 Nginx가 /ws를 Spring으로 넘긴다.
const socketUrl = () =>
  `${window.location.protocol === 'https:' ? 'wss' : 'ws'}://${window.location.host}/ws`

export default function ChatWidget() {
  const { token, member } = useAuth()
  const location = useLocation()
  const [open, setOpen] = useState(false)
  // 처음 열 때 연결하고, 그 뒤로는 닫아도 연결을 유지해 안 읽은 메시지 수를 센다.
  const [started, setStarted] = useState(false)
  const [messages, setMessages] = useState([])
  const [status, setStatus] = useState('idle') // idle | connecting | online | offline
  const [loadError, setLoadError] = useState(null)
  const [unread, setUnread] = useState(0)
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)
  const [sendError, setSendError] = useState(null)
  const listRef = useRef(null)
  const inputRef = useRef(null)
  const buttonRef = useRef(null)
  // 구독 콜백 안에서 "지금 창이 열려 있는지"를 읽으려고 ref에 따로 둔다.
  const openRef = useRef(open)
  useEffect(() => {
    openRef.current = open
  }, [open])

  // 실시간 연결 + 지난 메시지 조회
  useEffect(() => {
    if (!started) return undefined
    const controller = new AbortController()
    async function loadHistory() {
      try {
        const list = await api('/chat', { signal: controller.signal })
        setMessages((previous) => merge(previous, Array.isArray(list) ? list : []))
        setLoadError(null)
      } catch (error) {
        if (error.name !== 'AbortError') setLoadError(error.message)
      }
    }
    const client = new Client({
      brokerURL: socketUrl(),
      reconnectDelay: 5000,
      onConnect: () => {
        setStatus('online')
        // 구독을 먼저 하고 지난 메시지를 불러와야 그 사이에 온 메시지를 놓치지 않는다.
        client.subscribe('/topic/chat', (frame) => {
          try {
            const chat = JSON.parse(frame.body)
            setMessages((previous) => merge(previous, [chat]))
            if (!openRef.current) setUnread((count) => count + 1)
          } catch {
            /* 형식이 다른 메시지는 무시한다. */
          }
        })
        // 재연결된 경우 끊겨 있던 동안의 메시지도 다시 채운다.
        loadHistory()
      },
      onWebSocketClose: () => setStatus('offline'),
      onStompError: () => setStatus('offline'),
    })
    client.activate()
    // 실시간 연결이 안 되더라도 지난 메시지는 보여 준다.
    loadHistory()
    return () => {
      controller.abort()
      client.deactivate()
    }
  }, [started])

  // 새 메시지가 오면 맨 아래로 스크롤
  useEffect(() => {
    if (open && listRef.current) listRef.current.scrollTop = listRef.current.scrollHeight
  }, [messages, open])

  // 창을 열면 입력칸에 포커스, Esc로 닫기
  useEffect(() => {
    if (!open) return undefined
    inputRef.current?.focus()
    function onKey(event) {
      if (event.key === 'Escape') {
        setOpen(false)
        buttonRef.current?.focus()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open])

  function toggle() {
    // 처음 여는 순간 연결을 시작한다.
    if (!started) {
      setStarted(true)
      setStatus('connecting')
    }
    setUnread(0)
    setOpen((value) => !value)
  }

  async function send(event) {
    event.preventDefault()
    const content = draft.trim()
    if (!content || content.length > MAX_LENGTH || sending) return
    setSending(true)
    setSendError(null)
    try {
      // 보낸 사람은 서버가 JWT로 정한다. 내용만 보낸다.
      const chat = await api('/chat', { method: 'POST', auth: true, body: { content } })
      setDraft('')
      // 실시간 연결이 끊겨 있으면 방송을 못 받으니 응답으로 바로 추가한다.
      if (chat && typeof chat === 'object') setMessages((previous) => merge(previous, [chat]))
    } catch (error) {
      setSendError(error.message)
    } finally {
      setSending(false)
      inputRef.current?.focus()
    }
  }

  const myName = member?.memberName
  const tooLong = draft.length > MAX_LENGTH
  const statusText =
    status === 'online' ? '실시간' : status === 'connecting' ? '연결 중…' : '연결 끊김 · 재시도 중'

  return (
    <div className="chat-widget">
      {open && (
        <section className="chat-panel" id="chat-panel" aria-label="전체 채팅">
          <header className="chat-header">
            <div>
              <h2>전체 채팅</h2>
              <span className={`chat-status ${status}`}>
                <span className="chat-dot" aria-hidden="true" />
                {statusText}
              </span>
            </div>
            <button
              type="button"
              className="chat-close"
              onClick={() => {
                setOpen(false)
                buttonRef.current?.focus()
              }}
              aria-label="채팅 닫기"
            >
              ×
            </button>
          </header>
          <ol className="chat-list" ref={listRef} aria-live="polite" aria-label="채팅 메시지">
            {loadError && <li className="chat-empty error">{loadError}</li>}
            {!loadError && messages.length === 0 && (
              <li className="chat-empty">아직 메시지가 없어요. 첫 인사를 남겨 보세요!</li>
            )}
            {messages.map((chat, index) => {
              const mine = Boolean(myName) && chat.memberName === myName
              const previous = messages[index - 1]
              // 같은 사람이 이어서 보낸 메시지는 이름을 한 번만 보여 준다.
              const sameSender = previous && previous.memberName === chat.memberName
              return (
                <li key={signature(chat)} className={`chat-item ${mine ? 'mine' : ''}`}>
                  {!mine && !sameSender && <span className="chat-name">{chat.memberName}</span>}
                  <div className="chat-row">
                    <p className="chat-bubble">{chat.content}</p>
                    <time dateTime={chat.sentAt}>{timeText(chat.sentAt)}</time>
                  </div>
                </li>
              )
            })}
          </ol>
          {token ? (
            <form className="chat-form" onSubmit={send}>
              <label className="sr-only" htmlFor="chat-input">
                메시지
              </label>
              <input
                id="chat-input"
                ref={inputRef}
                value={draft}
                onChange={(event) => {
                  setDraft(event.target.value)
                  setSendError(null)
                }}
                placeholder="메시지를 입력하세요"
                autoComplete="off"
                disabled={sending}
              />
              <button
                type="submit"
                className="button small"
                disabled={!draft.trim() || tooLong || sending}
              >
                {sending ? '전송 중' : '보내기'}
              </button>
              {(sendError || tooLong || draft.length > MAX_LENGTH - 30) && (
                <p className={`chat-hint ${sendError || tooLong ? 'error' : ''}`} role="status">
                  {sendError || `${draft.length} / ${MAX_LENGTH}자`}
                </p>
              )}
            </form>
          ) : (
            <p className="chat-guest">
              <Link to="/login" state={{ from: location.pathname }}>
                로그인
              </Link>
              하면 채팅에 참여할 수 있어요.
            </p>
          )}
        </section>
      )}
      <button
        ref={buttonRef}
        type="button"
        className={`chat-fab ${open ? 'open' : ''}`}
        onClick={toggle}
        aria-expanded={open}
        aria-controls="chat-panel"
        aria-label={open ? '채팅 닫기' : unread ? `채팅 열기, 새 메시지 ${unread}개` : '채팅 열기'}
      >
        {open ? (
          <span aria-hidden="true">×</span>
        ) : (
          <svg viewBox="0 0 24 24" width="24" height="24" aria-hidden="true">
            <path
              d="M4 5.5A2.5 2.5 0 0 1 6.5 3h11A2.5 2.5 0 0 1 20 5.5v8a2.5 2.5 0 0 1-2.5 2.5H10l-4.2 3.6c-.5.4-1.3.1-1.3-.6V16A2.5 2.5 0 0 1 4 13.5z"
              fill="currentColor"
            />
          </svg>
        )}
        {!open && unread > 0 && <span className="chat-badge">{unread > 99 ? '99+' : unread}</span>}
      </button>
    </div>
  )
}
