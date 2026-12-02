import { useCallback } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useAuth } from '../auth/auth'
import { api, readPage } from '../lib/api'
import { dateTime, points } from '../lib/format'
import { useResource } from '../hooks/useResource'
import { Pagination, ResourceState } from '../components/ui'

export default function BoardList() {
  const { token } = useAuth()
  const [params, setParams] = useSearchParams()
  const page = Math.max(1, Number.parseInt(params.get('page'), 10) || 1)
  const loader = useCallback(
    async (signal) => readPage(await api(`/board?page=${page}`, { signal })),
    [page],
  )
  const resource = useResource(`board:list:${page}`, loader, 30000)
  const list = resource.data
  const posts = list ? list.items : null
  const changePage = (value) => {
    setParams({ page: String(value) })
    window.scrollTo(0, 0)
  }

  return (
    <>
      <div className="page-heading">
        <div>
          <span className="eyebrow">TALK ABOUT ANIMALS</span>
          <h1>
            게시판<span className="heading-dot">.</span>
          </h1>
          <p>투자 이야기와 동물 이야기를 나눠보세요.</p>
        </div>
        {token ? (
          <Link className="button" to="/board/new">
            글쓰기 ↗
          </Link>
        ) : (
          <Link className="button secondary" to="/login" state={{ from: '/board/new' }}>
            로그인하고 글쓰기
          </Link>
        )}
      </div>
      <div className="list-toolbar">
        <span>
          <strong>{list ? points(list.totalElements) : '—'}</strong>개의 글
          {list?.totalPages > 1 && (
            <small className="toolbar-page">
              {' '}
              · {page} / {list.totalPages} 페이지
            </small>
          )}
        </span>
      </div>
      <div className="panel">
        <ResourceState
          resource={resource}
          empty={posts?.length === 0}
          emptyMessage="아직 글이 없습니다. 첫 글을 남겨보세요!"
        />
        {!!posts?.length && (
          <ul className="board-list">
            {posts.map((post) => (
              <li key={post.boardId}>
                <Link to={`/board/${post.boardId}`} className="board-row">
                  <span className="board-title">
                    <strong>{post.title}</strong>
                    {post.commentCount > 0 && (
                      <span className="board-comment-count" aria-label={`댓글 ${post.commentCount}개`}>
                        [{post.commentCount}]
                      </span>
                    )}
                  </span>
                  <span className="board-meta">
                    <span>{post.memberName}</span>
                    <span>{dateTime(post.boardCreatedAt)}</span>
                    <span>조회 {points(post.viewCount)}</span>
                    <span>♥ {points(post.likeCount)}</span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </div>
      {list && (
        <Pagination
          page={page}
          totalPages={list.totalPages}
          onChange={changePage}
          label="게시글 목록 페이지"
        />
      )}
    </>
  )
}
