package ZooStock.zoostock_backend.community;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BoardLikeRepository extends JpaRepository<BoardLikeEntity, Long> {

    public Long countByBoardId(Long boardId);

    public boolean existsByBoardIdAndMemberUid(Long boardId, Long memberUid);

    public Optional<BoardLikeEntity> findByBoardIdAndMemberUid(Long boardId, Long memberUid);
}
