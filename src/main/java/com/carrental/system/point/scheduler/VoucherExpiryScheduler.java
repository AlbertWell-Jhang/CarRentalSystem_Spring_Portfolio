package com.carrental.system.point.scheduler;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.carrental.system.point.entity.Voucher;
import com.carrental.system.point.enums.VoucherStatus;
import com.carrental.system.point.repository.VoucherRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class VoucherExpiryScheduler {

	private final VoucherRepository voucherRepository;

	@Scheduled(cron = "0 0 0 * * ?")
	@Transactional
	public void expireVouchers() {

		LocalDateTime now = LocalDateTime.now();
		log.info("【兌換券過期排程】開始執行，時間：{}", now);

		// 步驟一：找出所有已過期且未使用的所有兌換券
		List<Voucher> expiredUnusedVoucherList = voucherRepository.findByExpiryDateBeforeAndStatus(now, VoucherStatus.UNUSED);

		if (expiredUnusedVoucherList.isEmpty()) {
			log.info("【兌換券過期排程】無需處理，結束");
			return;
		}

		// 步驟二: 逐筆將狀態改為 EXPIRED
		for (Voucher expired : expiredUnusedVoucherList) {

			expired.setStatus(VoucherStatus.EXPIRED);
			voucherRepository.save(expired);

			log.info("【兌換券過期排程】voucherId={} 狀態更新為 EXPIRED", expired.getVoucherId());
		}

		log.info("【兌換券過期排程】完成，共處理 {} 筆", expiredUnusedVoucherList.size());

	}

	// 啟動時執行一次（讓假資料的過期券也能被修正）
	@EventListener(ApplicationReadyEvent.class)
	@Transactional
	public void runOnStartup() {
		log.info("【啟動補正】執行兌換券過期狀態補正...");
		expireVouchers();
	}

}
