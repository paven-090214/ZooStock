-- 가격 스케줄러가 2초마다 "traded_at 이상 ~ 미만" 범위로 전체 매매를 조회한다.
-- 기존 인덱스는 (member_uid, traded_at)라 이 조회에 쓰이지 않으므로 traded_at 단독 인덱스를 추가한다.
CREATE INDEX idx_trade_history_traded_at
    ON public.trade_history (traded_at);
