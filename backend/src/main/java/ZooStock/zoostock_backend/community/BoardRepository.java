package ZooStock.zoostock_backend.community;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BoardRepository extends JpaRepository<BoardEntity, Long> {

    // DB에서 바로 +1 해서 동시에 조회해도 조회수가 덮어써지지 않는다. 반환값은 바뀐 행 수
    @Modifying(clearAutomatically = true)
    @Query("UPDATE BoardEntity b SET b.viewCount = b.viewCount + 1 WHERE b.boardId = :boardId")
    int increaseViewCount(Long boardId);
}
