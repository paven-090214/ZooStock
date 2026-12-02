package ZooStock.zoostock_backend.chat;

import ZooStock.zoostock_backend.chat.dto.ChatResponse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatRepository extends JpaRepository<ChatEntity, Long> {

    public List<ChatEntity> findTop50ByOrderBySentAtDesc();

}
