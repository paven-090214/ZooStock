package ZooStock.zoostock_backend.trade;

import ZooStock.zoostock_backend.member.MemberEntity;
import ZooStock.zoostock_backend.member.MemberRepository;
import ZooStock.zoostock_backend.market.PriceHistoryService;
import ZooStock.zoostock_backend.market.TokenEntity;
import ZooStock.zoostock_backend.market.TokenRepository;
import ZooStock.zoostock_backend.trade.dto.TradeResponse;
import ZooStock.zoostock_backend.trade.exception.TradeErrorCode;
import ZooStock.zoostock_backend.trade.exception.TradeException;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.Optional;

@Service
public class TradeService {

    private final TradeHistoryRepository tradeHistoryRepository;
    private final TokenRepository tokenRepository;
    private final MemberRepository memberRepository;
    private final TokenHoldingRepository tokenHoldingRepository;

    public TradeService(
            TradeHistoryRepository tradeHistoryRepository,
            TokenRepository tokenRepository,
            MemberRepository memberRepository,
            TokenHoldingRepository tokenHoldingRepository
    ) {
        this.tradeHistoryRepository = tradeHistoryRepository;
        this.tokenRepository = tokenRepository;
        this.memberRepository = memberRepository;
        this.tokenHoldingRepository = tokenHoldingRepository;
    }

    @Transactional
    public TradeResponse sellToken(
            Long memberUid,
            Long tokenId,
            Long quantity
    ){
        if (quantity <= 0)
            throw new TradeException(TradeErrorCode.INVALID_QUANTITY);

        Optional<TokenEntity> tokenOptional = tokenRepository.findById(tokenId);
        Optional<MemberEntity> memberOptional = memberRepository.findById(memberUid);
        Optional<TokenHoldingEntity> tokenHoldingOptional =
                tokenHoldingRepository.findByMemberUidAndTokenId(memberUid, tokenId);
        TradeHistoryEntity tradeHistoryEntity = new TradeHistoryEntity();

        Date date = new Date();

        if (tokenHoldingOptional.isEmpty())
            throw new TradeException(TradeErrorCode.HOLDING_NOT_FOUND);

        if (memberOptional.isEmpty())
            throw new TradeException(TradeErrorCode.MEMBER_NOT_FOUND);

        TokenHoldingEntity tokenHoldingEntity = tokenHoldingOptional.get();
        MemberEntity memberEntity = memberOptional.get();
        Long holdingQuantity = tokenHoldingEntity.getQuantity();

        if (tokenOptional.isEmpty())
            throw new TradeException(TradeErrorCode.TOKEN_NOT_FOUND);

        if (holdingQuantity < quantity)
            throw new TradeException(TradeErrorCode.NOT_ENOUGH_TOKEN);

        TokenEntity tokenEntity = tokenOptional.get();
        // [슬리피지] 현재가가 아니라, 내 매도 수량만큼 불리해진 체결가로 판다
        Long tokenPrice = calculateFillPrice(tokenEntity.getTokenPrice(), quantity, TradeType.SELL);

        memberEntity.setMemberPoint(memberEntity.getMemberPoint() + tokenPrice * quantity);
        holdingQuantity -= quantity;

        tradeHistoryEntity.setQuantity(quantity);
        tradeHistoryEntity.setTradedAt(date);
        tradeHistoryEntity.setTradePrice(tokenPrice);
        tradeHistoryEntity.setTokenId(tokenId);
        tradeHistoryEntity.setMemberUid(memberUid);
        tradeHistoryEntity.setTradeType(TradeType.SELL);
        tradeHistoryRepository.save(tradeHistoryEntity);

        if (holdingQuantity == 0) {
            tokenHoldingRepository.delete(tokenHoldingEntity);
        }
        else {
            tokenHoldingEntity.setQuantity(holdingQuantity);
            tokenHoldingRepository.save(tokenHoldingEntity);
        }

        memberRepository.save(memberEntity);
        return new TradeResponse(
                tokenId,
                tokenEntity.getTokenName(),
                tokenPrice,
                quantity,
                tradeHistoryEntity.getTradedAt()
        );

    }

    @Transactional
    public TradeResponse buyToken(
            Long memberUid,
            Long tokenId,
            Long quantity
    ) {
        if (quantity <= 0)
            throw new TradeException(TradeErrorCode.INVALID_QUANTITY);

        Optional<MemberEntity> memberEntity = memberRepository.findById(memberUid);
        Optional<TokenEntity> tokenEntity = tokenRepository.findById(tokenId);
        Optional<TokenHoldingEntity> optionalTokenHoldingEntity =
                tokenHoldingRepository.findByMemberUidAndTokenId(memberUid, tokenId);
        TradeHistoryEntity tradeHistoryEntity = new TradeHistoryEntity();

        if (tokenEntity.isEmpty())
            throw new TradeException(TradeErrorCode.TOKEN_NOT_FOUND);

        if (memberEntity.isEmpty())
            throw new TradeException(TradeErrorCode.MEMBER_NOT_FOUND);

        TokenEntity token = tokenEntity.get();
        MemberEntity member = memberEntity.get();
        // [슬리피지] 현재가가 아니라, 내 매수 수량만큼 불리해진 체결가로 산다
        // 아래의 결제 금액, 평균 매수가, 거래 기록, 응답이 모두 이 체결가를 쓴다
        Long fillPrice = calculateFillPrice(token.getTokenPrice(), quantity, TradeType.BUY);
        Long total = quantity * fillPrice;
        BigDecimal avg = BigDecimal.valueOf(total / quantity);

        if (member.getMemberPoint() < total)
            throw new TradeException(TradeErrorCode.NOT_ENOUGH_POINT);

        member.setMemberPoint(member.getMemberPoint() - total);

        TokenHoldingEntity tokenHoldingEntity = null;

        if (optionalTokenHoldingEntity.isEmpty()) {
            tokenHoldingEntity = new TokenHoldingEntity();
            tokenHoldingEntity.setMemberUid(memberUid);
            tokenHoldingEntity.setTokenId(tokenId);
            tokenHoldingEntity.setQuantity(quantity);
            tokenHoldingEntity.setBuyPriceAvg(avg);
        } else {
            tokenHoldingEntity = optionalTokenHoldingEntity.get();
            BigDecimal oldAvg = tokenHoldingEntity.getBuyPriceAvg();
            BigDecimal oldQuantity = BigDecimal.valueOf(tokenHoldingEntity.getQuantity());
            BigDecimal newQuantity = oldQuantity.add(BigDecimal.valueOf(quantity));
            BigDecimal curTotal = BigDecimal.valueOf(total);
            // 기존 보유 원가와 이번 매수 금액의 합계를 새 보유 수량으로 나눔 <- codex
            BigDecimal newAvg = oldAvg.multiply(oldQuantity)
                    .add(curTotal)
                    .divide(newQuantity, 2, RoundingMode.HALF_UP);
            tokenHoldingEntity.setBuyPriceAvg(newAvg);
            tokenHoldingEntity.setQuantity(tokenHoldingEntity.getQuantity() + quantity);
        }

        Date date = new Date();

        tradeHistoryEntity.setMemberUid(memberUid);
        tradeHistoryEntity.setTokenId(tokenId);
        tradeHistoryEntity.setTradePrice(fillPrice);
        tradeHistoryEntity.setQuantity(quantity);
        tradeHistoryEntity.setTradeType(TradeType.BUY);
        tradeHistoryEntity.setTradedAt(date);

        tradeHistoryRepository.save(tradeHistoryEntity);
        tokenHoldingRepository.save(tokenHoldingEntity);

        return new TradeResponse(
                tokenId,
                token.getTokenName(),
                fillPrice,
                quantity,
                tradeHistoryEntity.getTradedAt()
        );
    }

    // [슬리피지] 체결가 계산
    // 내 주문이 가격을 움직이는 만큼, 그 비용을 내가 치르게 한다.
    // 가격이 3,000 -> 3,090으로 오르는 동안 사는 셈이니 평균적으로 "중간 가격"에 산 것으로 본다.
    //   매수 체결가 = 현재가 x (1 + 슬리피지)  -> 많이 살수록 비싸게
    //   매도 체결가 = 현재가 x (1 - 슬리피지)  -> 많이 팔수록 싸게
    //   슬리피지   = 수량 x 0.1% / 2         -> 가격 영향(1개당 0.1%)의 절반
    // 예) 3,000원짜리 30개 매수: 슬리피지 1.5% -> 체결가 3,045원
    //
    // 왜 필요한가?
    //   없으면 "30개 매수 -> 2초 뒤 가격 +3% -> 바로 매도"로 위험 없이 돈이 계속 늘어난다.
    //   슬리피지가 있으면 사는 데 +1.5%, 파는 데 -1.5%를 내므로 내 매매만으로는 이득이 안 난다.
    //   다른 사람의 매매나 30초 난수 변동으로 오른 뒤 파는 것은 그대로 이득이 난다. (정상적인 투자)
    //
    // 왜 3% 상한(MAX_TRADE_IMPACT)을 여기엔 적용하지 않는가?
    //   상한은 "2초 동안 가격이 너무 튀지 않게" 하려는 것이다.
    //   슬리피지에도 상한을 두면, 여러 번 나눠 사서 가격을 올린 뒤 한 번에 대량으로 팔 때
    //   최대 1.5%만 내고 팔 수 있어서 다시 돈 복사가 가능해진다.
    //   그래서 대량 주문일수록 비용이 계속 커지게 둔다. (1,000개 매도 -> 50% 불리)
    private Long calculateFillPrice(Long tokenPrice, Long quantity, TradeType tradeType) {
        // 수량 x 10(1개당 0.1%) / 2 / 10000  ->  예) 30개 = 300 / 20000 = 0.015 (1.5%)
        // long 곱셈 넘침을 피하려고 처음부터 BigDecimal로 계산한다
        BigDecimal slippageRate = BigDecimal.valueOf(quantity)
                .multiply(BigDecimal.valueOf(PriceHistoryService.TRADE_IMPACT_PER_QUANTITY))
                .divide(BigDecimal.valueOf(20000));

        BigDecimal price = BigDecimal.valueOf(tokenPrice);

        // 반올림은 항상 사용자에게 불리한 쪽으로 한다.
        // 반대로 하면 1~2원씩 남는 반올림 차이를 반복해서 모을 수 있기 때문이다.
        if (tradeType == TradeType.BUY) {
            // 매수: 올림 (CEILING) -> 3001.5원이면 3002원
            return price.multiply(BigDecimal.ONE.add(slippageRate))
                    .setScale(0, RoundingMode.CEILING)
                    .longValueExact();
        }

        // 매도: 내림 (FLOOR) -> 2998.5원이면 2998원
        long sellPrice = price.multiply(BigDecimal.ONE.subtract(slippageRate))
                .setScale(0, RoundingMode.FLOOR)
                .longValueExact();

        // 아주 많이 팔면 계산상 0원 이하가 될 수 있다. 최소 1원은 받게 한다.
        return Math.max(sellPrice, 1L);
    }
}
