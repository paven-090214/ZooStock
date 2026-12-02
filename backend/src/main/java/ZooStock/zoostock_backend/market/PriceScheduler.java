package ZooStock.zoostock_backend.market;

import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@EnableScheduling
@Component
public class PriceScheduler {

    private final PriceHistoryService priceHistoryService;
    private int tickCount = 0;

    public PriceScheduler(
            PriceHistoryService priceHistoryService
    ) {
        this.priceHistoryService = priceHistoryService;
    }

    @Scheduled(initialDelay = 2000, fixedDelay = 2000)
    public void schedule() {
        tickCount++;
        //System.out.println(java.time.LocalTime.now() + " 가격 틱: " + tickCount);

        // [매매 가격 반영] 매 틱(2초)마다 지난번 이후의 매매를 가격에 반영
        // 15번째 틱에서는 이게 먼저 실행되고, 바로 아래 updatePrice가 난수 변동 + 기록을 한다.
        // 같은 스레드에서 차례로 실행되므로 두 작업이 동시에 가격을 바꾸는 일은 없다.
        priceHistoryService.applyTradeImpact();

        if (tickCount % 15 == 0) {

            //long start = System.nanoTime();

            priceHistoryService.updatePrice();

            //long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            //System.out.println("가격 갱신 소요 시간: " + elapsedMs + "ms");
            tickCount = 0;
        }
    }
}