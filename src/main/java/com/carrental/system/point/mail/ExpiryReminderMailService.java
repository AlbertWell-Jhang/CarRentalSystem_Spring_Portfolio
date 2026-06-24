package com.carrental.system.point.mail;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.carrental.system.login.entity.CustomerBean;
import com.carrental.system.point.entity.PointsHistory;
import com.carrental.system.point.entity.Voucher;

import jakarta.mail.internet.MimeMessage;

@Service
public class ExpiryReminderMailService {

    // Spring 提供的寄信元件，會依照 application.properties 的 SMTP 設定送出郵件
    private final JavaMailSender mailSender;

    // 寄件者信箱，通常直接使用 spring.mail.username
    @Value("${spring.mail.username}")
    private String fromEmail;

    public ExpiryReminderMailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    // 寄送「點數即將到期」提醒信
    // 設計成一次接收同一位會員的多筆點數資料，避免一筆一封造成洗信箱
    public void sendPointsExpiryReminder(CustomerBean customer, List<PointsHistory> expiringPoints) {
        // 沒有會員資料、沒有點數資料，就直接不寄
        if (customer == null || expiringPoints == null || expiringPoints.isEmpty()) {
            return;
        }

        // 會員沒有 email 也不寄，避免發送失敗
        String toEmail = safe(customer.getCustEmail());
        if (toEmail.isBlank()) {
            return;
        }

        try {
            // 建立 MIME 郵件，才能支援 HTML 內容
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("OneRent 點數即將到期提醒");

            // true 代表內容是 HTML
            helper.setText(buildPointsExpiryHtml(customer, expiringPoints), true);

            // 真正送出信件
            mailSender.send(message);
        } catch (Exception e) {
            throw new RuntimeException("點數到期提醒信寄送失敗：" + e.getMessage(), e);
        }
    }

    // 寄送「兌換券即將到期」提醒信
    // 同樣採彙整式寄送，一位會員多張券只寄一封
    public void sendVoucherExpiryReminder(CustomerBean customer, List<Voucher> expiringVouchers) {
        if (customer == null || expiringVouchers == null || expiringVouchers.isEmpty()) {
            return;
        }

        String toEmail = safe(customer.getCustEmail());
        if (toEmail.isBlank()) {
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject("OneRent 兌換券即將到期提醒");
            helper.setText(buildVoucherExpiryHtml(customer, expiringVouchers), true);

            mailSender.send(message);
        } catch (Exception e) {
            throw new RuntimeException("兌換券到期提醒信寄送失敗：" + e.getMessage(), e);
        }
    }

    // 組出點數提醒信的 HTML
    // 這裡只負責畫面內容，不處理查詢與商業判斷
    private String buildPointsExpiryHtml(CustomerBean customer, List<PointsHistory> expiringPoints) {
        String customerName = fallback(customer.getCustName(), "會員");

        // 把每一筆即將到期點數轉成表格列
        String rows = expiringPoints.stream()
                .map(point -> """
                    <tr>
                      <td style="padding:8px;border:1px solid #ddd;">%s</td>
                      <td style="padding:8px;border:1px solid #ddd;">%s</td>
                      <td style="padding:8px;border:1px solid #ddd;">%s</td>
                    </tr>
                    """.formatted(
                        point.getAvailablePoints() == null ? "0" : point.getAvailablePoints().toString(),
                        point.getExpireTime() == null ? "未設定" : point.getExpireTime().toLocalDate().toString(),
                        escapeHtml(fallback(point.getNotes(), "無"))
                    ))
                .collect(Collectors.joining());

        return """
            <div style="font-family:'Noto Sans TC',Arial,sans-serif;max-width:640px;margin:0 auto;padding:24px;background:#f7fbff;color:#102033;">
              <div style="background:#ffffff;border-radius:12px;padding:24px;border:1px solid #dbe8f7;">
                <h2 style="margin:0 0 12px;color:#0057b8;">OneRent 點數即將到期提醒</h2>
                <p style="line-height:1.8;">%s 您好，以下點數即將到期，建議您盡快使用。</p>
                <table style="width:100%%;border-collapse:collapse;font-size:14px;">
                  <tr style="background:#eef6ff;">
                    <th style="padding:8px;border:1px solid #ddd;">剩餘可用點數</th>
                    <th style="padding:8px;border:1px solid #ddd;">到期日</th>
                    <th style="padding:8px;border:1px solid #ddd;">備註</th>
                  </tr>
                  %s
                </table>
                <p style="margin-top:20px;font-size:13px;color:#607089;">請盡早登入會員中心查看並使用您的點數。</p>
              </div>
            </div>
            """.formatted(escapeHtml(customerName), rows);
    }

    // 組出兌換券提醒信的 HTML
    private String buildVoucherExpiryHtml(CustomerBean customer, List<Voucher> expiringVouchers) {
        String customerName = fallback(customer.getCustName(), "會員");

        // 把每一張即將到期的券轉成表格列
        String rows = expiringVouchers.stream()
                .map(voucher -> """
                    <tr>
                      <td style="padding:8px;border:1px solid #ddd;">%s</td>
                      <td style="padding:8px;border:1px solid #ddd;">%s</td>
                    </tr>
                    """.formatted(
                        escapeHtml(fallback(voucher.getVoucherCode(), "未提供")),
                        voucher.getExpiryDate() == null ? "未設定" : voucher.getExpiryDate().toLocalDate().toString()
                    ))
                .collect(Collectors.joining());

        return """
            <div style="font-family:'Noto Sans TC',Arial,sans-serif;max-width:640px;margin:0 auto;padding:24px;background:#fffaf2;color:#2a2418;">
              <div style="background:#ffffff;border-radius:12px;padding:24px;border:1px solid #f0dfb3;">
                <h2 style="margin:0 0 12px;color:#b57900;">OneRent 兌換券即將到期提醒</h2>
                <p style="line-height:1.8;">%s 您好，以下兌換券即將到期，建議您盡快使用。</p>
                <table style="width:100%%;border-collapse:collapse;font-size:14px;">
                  <tr style="background:#fff4d8;">
                    <th style="padding:8px;border:1px solid #ddd;">券碼</th>
                    <th style="padding:8px;border:1px solid #ddd;">到期日</th>
                  </tr>
                  %s
                </table>
                <p style="margin-top:20px;font-size:13px;color:#7a6a4a;">若已使用或已過期，請以系統最新狀態為準。</p>
              </div>
            </div>
            """.formatted(escapeHtml(customerName), rows);
    }

    // 安全處理字串，避免 null
    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    // 有值就回傳原值，沒有值就回傳預設文字
    private String fallback(String value, String defaultValue) {
        String text = safe(value);
        return text.isBlank() ? defaultValue : text;
    }

    // 避免姓名、備註、券碼中含有特殊字元時破壞 HTML
    private String escapeHtml(String value) {
        return safe(value)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}