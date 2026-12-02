package ZooStock.zoostock_backend.market;

import ZooStock.zoostock_backend.market.dto.DailyRankingResponse;
import ZooStock.zoostock_backend.market.dto.PriceHistoryResponse;
import ZooStock.zoostock_backend.market.dto.TokenChangeProjection;
import ZooStock.zoostock_backend.market.dto.TokenDTO;
import ZooStock.zoostock_backend.market.exception.MarketErrorCode;
import ZooStock.zoostock_backend.market.exception.MarketException;
import ZooStock.zoostock_backend.trade.TradeHistoryEntity;
import ZooStock.zoostock_backend.trade.TradeHistoryRepository;
import ZooStock.zoostock_backend.trade.TradeType;
import ZooStock.zoostock_backend.trade.dto.TradeHistoryResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import java.util.List;

@Service
public class PriceHistoryService {

    // 가격이 돌아오려는 기준 (시작 가격 3,000 ~ 11,000의 가운데)
    private static final long BASE_PRICE = 7000L;
    // 토큰의 최저 가격
    private static final long MIN_PRICE = 100L;

    // [매매 가격 반영] 순매수 1개당 가격 변동 (updatePrice와 같은 단위: 1 = 0.01%, 10 = 0.1%)
    // [슬리피지] TradeService의 체결가 계산도 이 값을 같이 쓰므로 public으로 열어 둔다.
    //           두 곳의 숫자가 다르면 "내가 움직인 만큼 비용을 낸다"는 계산이 맞지 않는다.
    public static final long TRADE_IMPACT_PER_QUANTITY = 10L;
    // [매매 가격 반영] 한 번(2초)에 매매로 움직일 수 있는 최대 변동 (300 = 3%)
    private static final long MAX_TRADE_IMPACT = 300L;
    // [매매 가격 반영] 조회 끝 시각을 1초 늦춘다.
    // 매수/매도는 tradedAt을 먼저 넣고 조금 뒤에 커밋한다.
    // 끝을 "지금"으로 잡으면, 커밋 직전이던 매매는 이번에도 안 보이고 다음 조회 범위에서도 빠져서 영원히 반영되지 않는다.
    private static final long COMMIT_WAIT_MILLIS = 1000L;

    // [매매 가격 반영] 마지막으로 매매를 반영한 시각. 다음 조회는 이 시각부터 시작한다.
    // 서버가 켜진 시각부터 센다. (재시작하면 처음부터 다시 세므로, 꺼져 있던 동안의 매매는 반영하지 않는다)
    // 스케줄러는 스레드 하나로 돌기 때문에 이 필드를 동시에 건드릴 일은 없다.
    private Date lastTradeCheckedAt = new Date(System.currentTimeMillis() - COMMIT_WAIT_MILLIS);

    private final TokenRepository tokenRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final TradeHistoryRepository tradeHistoryRepository;

    public PriceHistoryService(
            TokenRepository tokenRepository,
            PriceHistoryRepository priceHistoryRepository,
            TradeHistoryRepository tradeHistoryRepository
    ) {
        this.tokenRepository = tokenRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.tradeHistoryRepository = tradeHistoryRepository;
    }

    @Transactional
    public void updatePrice() {
        List<TokenEntity> tokenList = tokenRepository.findAll();

        for (TokenEntity tokenEntity : tokenList) {
            Long currentPrice = tokenEntity.getTokenPrice();

            // -100부터 100까지 난수를 뽑음 (1 = 0.01%, 100 = 1%)
            int changePercent = ThreadLocalRandom.current().nextInt(-100, 101);

            // 기준 가격보다 싸면 조금 더 오르게, 비싸면 조금 더 내리게 보정
            if (currentPrice < BASE_PRICE) {
                changePercent += 1;
            } else if (currentPrice > BASE_PRICE) {
                changePercent -= 1;
            }

            // 약 -0.01 ~ 0.01의 변동률을 기존 가격에 적용
            BigDecimal changeRate = BigDecimal.valueOf(changePercent)
                    .divide(BigDecimal.valueOf(10000));
            BigDecimal value = BigDecimal.valueOf(currentPrice)
                    .multiply(BigDecimal.ONE.add(changeRate));

            // 소수점을 반올림하고, 최저 가격보다 낮으면 최저 가격을 사용
            long newPrice = value.setScale(0, RoundingMode.HALF_UP).longValueExact();
            // @Transactional 안에서 가져온 엔티티라 값만 바꾸면 커밋 시 자동으로 UPDATE된다 (save 불필요)
            tokenEntity.setTokenPrice(Math.max(newPrice, MIN_PRICE));
        }

        // 바뀐 가격을 DB에 먼저 반영한다. 이걸 빼면 아래 INSERT가 바뀌기 전 가격을 읽을 수 있다.
        tokenRepository.flush();
        // 모든 토큰의 새 가격을 쿼리 1번으로 기록
        priceHistoryRepository.insertCurrentPrices(LocalDateTime.now());
    }

    // [매매 가격 반영] 2초마다 호출된다.
    // 지난번 이후의 매매를 모아 토큰별 순매수량(매수 - 매도)을 구하고, 그만큼 가격을 올리거나 내린다.
    // price_history 기록은 하지 않는다. (기록은 15번째 틱의 updatePrice가 30초마다 한다)
    @Transactional
    public void applyTradeImpact() {
        Date start = lastTradeCheckedAt;
        Date end = new Date(System.currentTimeMillis() - COMMIT_WAIT_MILLIS);

        // 1) start 이상 end 미만에 일어난 모든 매매
        List<TradeHistoryEntity> tradeList =
                tradeHistoryRepository.findByTradedAtGreaterThanEqualAndTradedAtLessThan(start, end);

        // 매매가 없으면 바꿀 가격도 없다. 다음 조회 시작만 옮기고 끝낸다.
        if (tradeList.isEmpty()) {
            lastTradeCheckedAt = end;
            return;
        }

        // 2) 토큰별 순매수량 계산. key = tokenId, value = 순매수량
        //    매수 5개, 매도 2개가 있었다면 5 - 2 = 3
        Map<Long, Long> netQuantityMap = new HashMap<>();

        for (TradeHistoryEntity trade : tradeList) {
            long quantity = trade.getQuantity();

            if (trade.getTradeType() == TradeType.SELL)
                quantity = -quantity;

            // getOrDefault : 처음 나온 토큰이면 0부터 더한다
            Long tokenId = trade.getTokenId();
            netQuantityMap.put(tokenId, netQuantityMap.getOrDefault(tokenId, 0L) + quantity);
        }

        // 3) 매매가 있었던 토큰만 가져온다 (keySet = Map의 key 목록 = tokenId 목록)
        //    전체 토큰이 아니라 바뀔 토큰만 UPDATE되게 하려는 것
        List<TokenEntity> tokenList = tokenRepository.findAllById(netQuantityMap.keySet());

        for (TokenEntity tokenEntity : tokenList) {
            long netQuantity = netQuantityMap.get(tokenEntity.getTokenId());

            // 산 만큼 오르고 판 만큼 내린다. 예) 순매수 3개 -> 3 * 10 = 30 (0.3% 상승)
            long changePercent = netQuantity * TRADE_IMPACT_PER_QUANTITY;

            // 한 번에 너무 크게 움직이지 않도록 -MAX ~ +MAX 사이로 자른다
            // Math.min(값, 300) : 300보다 크면 300 / Math.max(값, -300) : -300보다 작으면 -300
            changePercent = Math.min(changePercent, MAX_TRADE_IMPACT);
            changePercent = Math.max(changePercent, -MAX_TRADE_IMPACT);

            // 순매수와 순매도가 같아 0이면 가격은 그대로
            if (changePercent == 0)
                continue;

            // 계산 방식은 updatePrice와 같다 (1 = 0.01% 이므로 10000으로 나눔)
            BigDecimal changeRate = BigDecimal.valueOf(changePercent)
                    .divide(BigDecimal.valueOf(10000));
            BigDecimal value = BigDecimal.valueOf(tokenEntity.getTokenPrice())
                    .multiply(BigDecimal.ONE.add(changeRate));

            long newPrice = value.setScale(0, RoundingMode.HALF_UP).longValueExact();

            // @Transactional 안이라 값만 바꾸면 커밋할 때 자동 UPDATE
            tokenEntity.setTokenPrice(Math.max(newPrice, MIN_PRICE));
        }

        // 4) 여기까지 왔으면 이번 범위는 처리 완료. 다음에는 end부터 조회한다.
        //    중간에 예외가 나면 이 줄까지 오지 않으므로, 다음 틱에 같은 범위를 다시 처리한다.
        lastTradeCheckedAt = end;
    }

    public List<PriceHistoryResponse> getTokenHistory (Long tokenId, String time) {

        if (tokenId == null)
            throw new MarketException(MarketErrorCode.TOKEN_NOT_FOUND);


        if (time == null || time.isBlank())
            throw new MarketException(MarketErrorCode.INVALID_PERIOD);

        boolean exists = tokenRepository.existsByTokenId(tokenId);

        if (!exists)
            throw new MarketException(MarketErrorCode.TOKEN_NOT_FOUND);

        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start;

        switch (time) {
            case "1h":
                start = end.minusHours(1);
                break;
            case "5h":
                start = end.minusHours(5);
                break;
            case "1d":
                start = end.minusDays(1);
                break;
            default:
                throw new MarketException(MarketErrorCode.INVALID_PERIOD);
        }

        return priceHistoryRepository.findByTokenIdAndRecordedAtGreaterThanEqualAndRecordedAtLessThanOrderByRecordedAtAsc(
                tokenId,
                start,
                        end
                        )
                .stream()
                .map(
                        priceHistory -> priceHistory.toPriceHistoryResponse(
                                priceHistory.getHistoryId(),
                                priceHistory.getPrice(),
                                priceHistory.getTokenId(),
                                priceHistory.getRecordedAt()
                        )
                )
                .toList();
    }

    public DailyRankingResponse getDailyChangeRanking () {
        List<TokenChangeProjection> gainers = priceHistoryRepository.findDailyChangeRates("UP");
        List<TokenChangeProjection> losers = priceHistoryRepository.findDailyChangeRates("DOWN");
        return new DailyRankingResponse(
                gainers,
                losers
        );
    }

    public List<TokenDTO> getRandomTokens() {
        return priceHistoryRepository.getRandomTokens()
                .stream()
                .map(
                        token -> token.toTokenDTO(
                                token.getTokenId(),
                                token.getTokenName(),
                                token.getTokenPrice(),
                                token.getImgPath()
                        )
                )
                .toList();
    }

    public List<TradeHistoryResponse> responsePriceHistory(Long memberUid, Long tokenId, String time) {

        if (memberUid == null)
            throw new MarketException(MarketErrorCode.MEMBER_NOT_FOUND);

        if (tokenId == null)
            throw new MarketException(MarketErrorCode.TOKEN_NOT_FOUND);

        if (time == null || time.isBlank())
            throw new MarketException(MarketErrorCode.INVALID_PERIOD);

        Date end = new Date();

        Calendar cal = Calendar.getInstance();
        cal.setTime(end);

        switch (time) {
            case "1h":
                cal.add(Calendar.HOUR_OF_DAY, -1);
                break;

            case "5h":
                cal.add(Calendar.HOUR_OF_DAY, -5);
                break;

            case "1d":
                cal.add(Calendar.HOUR_OF_DAY, -24);
                break;

            default:
                throw new MarketException(MarketErrorCode.INVALID_PERIOD);
        }

        Date start = cal.getTime();

        return tradeHistoryRepository.findByMemberUidAndTokenIdAndTradedAtGreaterThanEqualOrderByTradedAtAsc(memberUid, tokenId, start)
                .stream()
                .map(
                    token -> token.toTradeHistoryResponse(
                            token.getTradeId(),
                            token.getMemberUid(),
                            token.getTokenId(),
                            token.getTradePrice(),
                            token.getQuantity(),
                            token.getTradedAt(),
                            token.getTradeType()
                    )
                )
                .toList();
    }

}