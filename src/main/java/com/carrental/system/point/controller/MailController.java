package com.carrental.system.point.controller;

import com.carrental.system.login.entity.CustomerBean;
import com.carrental.system.login.repository.CustomerRepository;
import com.carrental.system.point.dto.ApiResponse;
import com.carrental.system.point.entity.PointsHistory;
import com.carrental.system.point.mail.PointsMailService;
import com.carrental.system.point.repository.PointsHistoryRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 負責處理「寄信」相關的 API 請求
// 目前只有一支：寄送點數對帳單給指定會員
@RestController
@RequestMapping("/api/mail")
public class MailController {

    // 真正負責組 HTML 和寄信的 Service
    private final PointsMailService pointsMailService;

    // 用來查會員資料（姓名、email、目前點數）
    private final CustomerRepository customerRepository;

    // 用來查該會員的所有點數異動紀錄
    private final PointsHistoryRepository pointsHistoryRepository;

    // 建構子注入：Spring 會自動把三個元件傳進來
    // 不用 @Autowired，建構子注入是更推薦的寫法
    public MailController(PointsMailService pointsMailService,
                          CustomerRepository customerRepository,
                          PointsHistoryRepository pointsHistoryRepository) {
        this.pointsMailService = pointsMailService;
        this.customerRepository = customerRepository;
        this.pointsHistoryRepository = pointsHistoryRepository;
    }

    /**
     * 寄送點數對帳單給指定會員
     *
     * 呼叫方式：POST /api/mail/points-statement/{custId}?days=30
     *
     * @param custId 會員 ID（從網址路徑取得）
     * @param days   查詢天數，預設 30 天（從 query string 取得，例如 ?days=7）
     * @return 成功訊息，告知寄到哪個 email
     *
     * 流程：
     * 1. 用 custId 查出會員資料（找不到就拋錯）
     * 2. 查出該會員所有點數異動紀錄（篩選幾天內的邏輯在 Service 裡做）
     * 3. 交給 PointsMailService 組 HTML 並寄出
     * 4. 回傳成功訊息
     */
    @PostMapping("/points-statement/{custId}")
    public ResponseEntity<ApiResponse> sendPointsStatement(
            @PathVariable Integer custId,
            @RequestParam(defaultValue = "30") int days) {

        // 查會員，找不到直接拋例外（GlobalExceptionHandler 會接住並回傳 400/404）
        CustomerBean customer = customerRepository.findById(custId)
                .orElseThrow(() -> new RuntimeException("找不到會員：" + custId));

        // 查該會員的所有點數紀錄
        // 注意：這裡拿的是全部，篩選「幾天內」的邏輯在 PointsMailService.sendPointsStatement 裡做
        List<PointsHistory> histories = pointsHistoryRepository.findByCustId(custId);

        // 交給 Service 組信並寄出
        pointsMailService.sendPointsStatement(customer, histories, days);

        // 回傳成功，告知寄到哪個信箱
        return ResponseEntity.ok(new ApiResponse(true, "對帳單已寄送至 " + customer.getCustEmail(), null));
    }
}