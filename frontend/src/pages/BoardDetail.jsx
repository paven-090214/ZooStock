import { useCallback, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { isAdminMember, useAuth } from '../auth/auth'
import { api } from '../lib/api'
import { dateTime, points } from '../lib/format'
import { useResource } from '../hooks/useResource'
import { ResourceState } from '../components/ui'

const MAX_COMMENT = 500

// JWT의 sub 클레임이 memberUid다.
function memberUidOf(token) {
  try {
    return Number(JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).sub)
  } catch {
    return null
  }
}

function CommentForm({ boardId, parentCommentId, onDone, onCancel, autoFocus = false }) {
  const [content, setContent] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function submit(event) {
    event.preventDefault()
    if (!content.trim() || busy) return
    setBusy(true)
    setError('')
    try {
      await api(`/board/${boardId}/comments`, {
        method: 'POST',
        auth: true,
        body: { content, parentCommentId: parentCommentId ?? null },
      })
      setContent('')
      onDone()
    } catch (failure) {
      setError(failure.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className={`comment-form ${parentCommentId ? 'reply' : ''}`} onSubmit={submit}>
      <textarea
        value={content}
        onChange={(event) => {
          setContent(event.target.value)
          setError('')
        }}
        maxLength={MAX_COMMENT}
        rows={parentCommentId ? 2 : 3}
        placeholder={parentCommentId ? '답글을 입력하세요' : '댓글을 입력하세요'}
        aria-label={parentCommentId ? '답글 내용' : '댓글 내용'}
        autoFocus={autoFocus}
        disabled={busy}
      />
      <div className="comment-form-actions">
        <small>
          {content.length} / {MAX_COMMENT}
        </small>
        {onCancel && (
          <button type="button" className="text-button" onClick={onCancel} disabled={busy}>
            취소
          </button>
        )}
        <button type="submit" className="button small" disabled={!content.trim() || busy}>
          {busy ? '등록 중…' : '등록'}
        </button>
      </div>
      {error && (
        <p className="notice error" role="alert">
          {error}
        </p>
      )}
    </form>
  )
}

function CommentItem({ comment, replies, boardId, myUid, admin, loggedIn, onChanged }) {
  const [replying, setReplying] = useState(false)
  const [error, setError] = useState('')

  async function remove(target) {
    const message =
      target.parentCommentId == null && replies.length
        ? '댓글을 삭제하면 답글도 함께 삭제됩니다. 삭제할까요?'
        : '이 댓글을 삭제할까요?'
    if (!window.confirm(message)) return
    setError('')
    try {
      await api(`/comments/${target.commentId}`, { method: 'DELETE', auth: true })
      onChanged()
    } catch (failure) {
      setError(failure.message)
    }
  }

  const body = (item) => (
    <>
      <div className="comment-head">
        <strong>{item.memberName}</strong>
        {item.memberUid === myUid && <span className="pill mine-pill">나</span>}
        <time dateTime={item.createdAt}>{dateTime(item.createdAt)}</time>
        {(item.memberUid === myUid || admin) && (
          <button type="button" className="text-button" onClick={() => remove(item)}>
            삭제
          </button>
        )}
      </div>
      <p className="comment-content">{item.content}</p>
    </>
  )

  return (
    <li className="comment-item">
      {body(comment)}
      {loggedIn && !replying && (
        <button type="button" className="text-button" onClick={() => setReplying(true)}>
          답글
        </button>
      )}
      {error && (
        <p className="notice error" role="alert">
          {error}
        </p>
      )}
      {(replies.length > 0 || replying) && (
        <ul className="reply-list">
          {replies.map((reply) => (
            <li key={reply.commentId} className="comment-item reply">
              {body(reply)}
            </li>
          ))}
          {replying && (
            <li>
              <CommentForm
                boardId={boardId}
                parentCommentId={comment.commentId}
                autoFocus
                onCancel={() => setReplying(false)}
                onDone={() => {
                  setReplying(false)
                  onChanged()
                }}
              />
            </li>
          )}
        </ul>
      )}
    </li>
  )
}

function Comments({ boardId, myUid, admin, loggedIn }) {
  const location = useLocation()
  const loader = useCallback(
    (signal) => api(`/board/${boardId}/comments`, { signal }),
    [boardId],
  )
  const resource = useResource(`board:comments:${boardId}`, loader)
  const comments = Array.isArray(resource.data) ? resource.data : []
  const roots = comments.filter((comment) => comment.parentCommentId == null)
  const repliesOf = (commentId) =>
    comments.filter((comment) => comment.parentCommentId === commentId)

  return (
    <section className="panel comment-panel" aria-label="댓글">
      <h2>
        댓글 <span>{points(comments.length)}</span>
      </h2>
      {loggedIn ? (
        <CommentForm boardId={boardId} onDone={resource.refresh} />
      ) : (
        <p className="comment-guest">
          <Link to="/login" state={{ from: location.pathname }}>
            로그인
          </Link>
          하면 댓글을 남길 수 있어요.
        </p>
      )}
      <ResourceState
        resource={resource}
        empty={resource.data && comments.length === 0}
        emptyMessage="아직 댓글이 없습니다."
      />
      {roots.length > 0 && (
        <ul className="comment-list">
          {roots.map((comment) => (
            <CommentItem
              key={comment.commentId}
              comment={comment}
              replies={repliesOf(comment.commentId)}
              boardId={boardId}
              myUid={myUid}
              admin={admin}
              loggedIn={loggedIn}
              onChanged={resource.refresh}
            />
          ))}
        </ul>
      )}
    </section>
  )
}

function LikeButton({ boardId, initialCount, loggedIn }) {
  const location = useLocation()
  const navigate = useNavigate()
  const [override, setOverride] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const loader = useCallback(
    (signal) =>
      loggedIn ? api(`/board/${boardId}/like`, { auth: true, signal }) : Promise.resolve(null),
    [boardId, loggedIn],
  )
  const status = useResource(`board:like:${boardId}:${loggedIn}`, loader)
  const like = override ?? status.data ?? { liked: false, likeCount: initialCount }

  async function toggle() {
    if (!loggedIn) {
      navigate('/login', { state: { from: location.pathname } })
      return
    }
    if (busy) return
    setBusy(true)
    setError('')
    try {
      setOverride(await api(`/board/${boardId}/like`, { method: 'POST', auth: true }))
    } catch (failure) {
      setError(failure.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="board-like">
      <button
        type="button"
        className={`like-button ${like.liked ? 'liked' : ''}`}
        onClick={toggle}
        disabled={busy}
        aria-pressed={like.liked}
      >
        {like.liked ? '♥' : '♡'} 좋아요 {points(like.likeCount)}
      </button>
      {error && (
        <p className="notice error" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}

export default function BoardDetail() {
  const { id } = useParams()
  const { token, member } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const validId = /^[1-9]\d*$/.test(id)
  const loader = useCallback(
    async (signal) => {
      if (!validId) throw new Error('올바른 게시글 주소가 아닙니다.')
      return api(`/board/${id}`, { signal })
    },
    [id, validId],
  )
  const resource = useResource(`board:${id}`, loader)
  const post = resource.data
  const myUid = token ? memberUidOf(token) : null
  const admin = isAdminMember(member)
  const mine = post && myUid != null && post.memberUid === myUid

  async function remove() {
    if (!window.confirm('이 글을 삭제할까요? 댓글과 좋아요도 함께 삭제됩니다.')) return
    setError('')
    try {
      await api(`/board/${id}`, { method: 'DELETE', auth: true })
      navigate('/board', { replace: true })
    } catch (failure) {
      setError(failure.message)
    }
  }

  return (
    <>
      <Link className="breadcrumb" to="/board">
        ← 게시판
      </Link>
      <ResourceState resource={resource} />
      {post && (
        <>
          <article className="panel board-article">
            <header>
              <h1>{post.title}</h1>
              <div className="board-meta">
                <strong>{post.memberName}</strong>
                <span>{dateTime(post.boardCreatedAt)}</span>
                <span>조회 {points(post.viewCount)}</span>
              </div>
            </header>
            <p className="board-content">{post.content}</p>
            <footer>
              <LikeButton boardId={id} initialCount={post.likeCount} loggedIn={!!token} />
              {(mine || admin) && (
                <div className="board-actions">
                  {mine && (
                    <Link className="button secondary small" to={`/board/${id}/edit`}>
                      수정
                    </Link>
                  )}
                  <button type="button" className="button secondary small" onClick={remove}>
                    삭제
                  </button>
                </div>
              )}
            </footer>
            {error && (
              <p className="notice error" role="alert">
                {error}
              </p>
            )}
          </article>
          <Comments boardId={id} myUid={myUid} admin={admin} loggedIn={!!token} />
        </>
      )}
    </>
  )
}
