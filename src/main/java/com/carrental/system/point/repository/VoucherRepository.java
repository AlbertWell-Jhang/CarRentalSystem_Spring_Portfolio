package com.carrental.system.point.repository;

import com.carrental.system.point.entity.Voucher;
import com.carrental.system.point.enums.VoucherStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VoucherRepository extends JpaRepository<Voucher, Integer> {

	// 【根據 redemptionId 查詢所有 voucher】
	// 傳兌換訂單id，穿透RedemptionOrder-->找到RedemptionId
	List<Voucher> findByRedemptionOrderRedemptionId(Integer redemptionId);

	// 【根據 custId 查詢所有 voucher】
	// 傳客戶id，穿透RedemptionOrder-->穿透CustomerBean-->找到CustomerId
	// 後端用 custId 查，前端顯示名稱。原因是名稱可能重複（兩個客戶叫同一個名字），用 id 查才精確。
	List<Voucher> findByRedemptionOrderCustomerBeanCustId(Integer custId);

	// 【根據 voucherCode 查詢單筆 voucher】
	// voucherCode 是 UNIQUE，一個 code 只會對應一筆-->回傳型別為Optional
	Optional<Voucher> findByVoucherCode(String voucherCode);
	
	// 【篩選expiryDate 早於現在時間（已過期）status 還是 UNUSED（尚未變成 EXPIRED）】
	List<Voucher> findByExpiryDateBeforeAndStatus(LocalDateTime now, VoucherStatus status);
	
	// 查詢「即將到期且尚未使用」的兌換券
	// 條件：
	// 1. status = UNUSED，表示券還沒被使用
	// 2. expiryDate 在現在之後，表示尚未過期
	// 3. expiryDate 在 deadline 之前，表示屬於提醒區間
	@Query("SELECT v FROM Voucher v " +
	       "WHERE v.status = :status " +
	       "AND v.expiryDate > :now " +
	       "AND v.expiryDate <= :deadline " +
	       "ORDER BY v.redemptionOrder.customerBean.custId ASC, v.expiryDate ASC")
	List<Voucher> findVouchersExpiringBetween(
	    @Param("status") VoucherStatus status,
	    @Param("now") LocalDateTime now,
	    @Param("deadline") LocalDateTime deadline
	);

}