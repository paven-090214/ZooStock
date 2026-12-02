package ZooStock.zoostock_backend.community;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<CommentEntity, Long> {

    public List<CommentEntity> findByBoardIdOrderByCreatedAtAscCommentIdAsc(Long boardId);

    public Long countByBoardId(Long boardId);
}
