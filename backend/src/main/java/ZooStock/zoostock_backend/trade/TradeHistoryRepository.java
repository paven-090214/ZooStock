package ZooStock.zoostock_backend.trade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;

@Repository
public interface TradeHistoryRepository extends JpaRepository <TradeHistoryEntity, Long> {

    public Page<TradeHistoryEntity> findByMemberUid(Long memberUid, Pageable pageable);

    // TradedAtGreaterThanEqual : traded_at >= ?
    public List<TradeHistoryEntity> findByMemberUidAndTokenIdAndTradedAtGreaterThanEqualOrderByTradedAtAsc(
            Long memberUid,
            Long tokenId,
            Date start
    );

    // [매매 가격 반영] 모든 회원의 매매 중 start <= traded_at < end 인 것을 가져온다.
    // TradedAtGreaterThanEqual : traded_at >= start (이상)
    // TradedAtLessThan         : traded_at <  end   (미만)
    // 끝을 "미만"으로 잡아야 다음 조회(end부터 시작)와 겹치지 않아 같은 매매를 두 번 세지 않는다.
    public List<TradeHistoryEntity> findByTradedAtGreaterThanEqualAndTradedAtLessThan(
            Date start,
            Date end
    );
}
