package vn.ipoms.service.catalog.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ipoms.service.catalog.PriceListService;

/** Applies a published future price list on its effective date in the Vietnam business timezone. */
@Component
@RequiredArgsConstructor
public class PriceListActivationJob {
    private final PriceListService priceListService;

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Ho_Chi_Minh")
    public void activateDuePriceLists() {
        priceListService.activateDuePriceLists();
    }
}
