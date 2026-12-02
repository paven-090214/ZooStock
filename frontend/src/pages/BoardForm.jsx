import { useCallback, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api } from '../lib/api'
import { useResource } from '../hooks/useResource'
import { ResourceState } from '../components/ui'

const MAX_TITLE = 100
const MAX_CONTENT = 5000

function Editor({ initial, boardId }) {
  const navigate = useNavigate()
  const [title, setTitle] = useState(initial?.title ?? '')
  const [content, setContent] = useState(initial?.content ?? '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const valid =
    title.trim().length > 0 &&
    title.trim().length <= MAX_TITLE &&
    content.trim().length > 0 &&
    content.length <= MAX_CONTENT

  async function submit(event) {
    event.preventDefault()
    if (!valid || busy) return
    setBusy(true)
    setError('')
    try {
      const post = await api(boardId ? `/board/${boardId}` : '/board', {
        method: boardId ? 'PUT' : 'POST',
        auth: true,
        body: { title: title.trim(), content },
      })
      navigate(`/board/${post.boardId}`, { replace: true })
    } catch (failure) {
      setError(failure.message)
      setBusy(false)
    }
  }

  return (
    <form className="panel board-editor" onSubmit={submit}>
      <label className="field">
        제목
        <input
          value={title}
          onChange={(event) => setTitle(event.target.value)}
          maxLength={MAX_TITLE}
          placeholder="제목을 입력하세요"
          required
          disabled={busy}
        />
      </label>
      <label className="field">
        내용
        <textarea
          value={content}
          onChange={(event) => setContent(event.target.value)}
          maxLength={MAX_CONTENT}
          rows={12}
          placeholder="내용을 입력하세요"
          required
          disabled={busy}
        />
        <small className="field-count">
          {content.length} / {MAX_CONTENT}자
        </small>
      </label>
      {error && (
        <p className="notice error" role="alert">
          {error}
        </p>
      )}
      <div className="board-actions">
        <Link className="button secondary" to={boardId ? `/board/${boardId}` : '/board'}>
          취소
        </Link>
        <button type="submit" className="button" disabled={!valid || busy}>
          {busy ? '저장 중…' : boardId ? '수정하기' : '등록하기'}
        </button>
      </div>
    </form>
  )
}

export default function BoardForm({ edit = false }) {
  const { id } = useParams()
  const loader = useCallback(
    (signal) => (edit ? api(`/board/${id}`, { signal }) : Promise.resolve(null)),
    [edit, id],
  )
  const resource = useResource(`board:form:${edit ? id : 'new'}`, loader)

  return (
    <>
      <Link className="breadcrumb" to={edit ? `/board/${id}` : '/board'}>
        ← {edit ? '글로 돌아가기' : '게시판'}
      </Link>
      <div className="page-heading">
        <div>
          <span className="eyebrow">{edit ? 'EDIT POST' : 'NEW POST'}</span>
          <h1>
            {edit ? '글 수정' : '글쓰기'}
            <span className="heading-dot">.</span>
          </h1>
        </div>
      </div>
      {edit ? (
        <>
          <ResourceState resource={resource} />
          {resource.data && <Editor key={id} initial={resource.data} boardId={id} />}
        </>
      ) : (
        <Editor />
      )}
    </>
  )
}
