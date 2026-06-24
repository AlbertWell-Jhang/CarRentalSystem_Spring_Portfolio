package com.carrental.system.transfer.mail;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.carrental.system.transfer.entity.TransferOrder;

import jakarta.mail.internet.MimeMessage;

/**
 * 專車接送訂單 Email 通知服務
 * 當客戶成功建立接送訂單後，自動寄送預約確認信至會員信箱
 */
@Service
public class TransferOrderMailService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm");

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    public TransferOrderMailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    /**
     * 寄送接送預約成功通知信
     * 
     * @param order     儲存後的訂單資料
     * @param custName  會員姓名
     * @param custEmail 會員信箱
     */
    public void sendBookingConfirmMail(TransferOrder order, String custName, String custEmail) {
        if (order == null || custEmail == null || custEmail.isBlank()) {
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(custEmail);
            helper.setSubject("OneRent 專車接送預約確認通知 #" + order.getTransferId());
            helper.setText(buildConfirmHtml(order, custName), true);
            mailSender.send(message);
        } catch (Exception e) {
            // 寄信失敗不影響訂單建立，僅記錄錯誤
            System.err.println("專車接送確認信寄送失敗：" + e.getMessage());
        }
    }

    private String buildConfirmHtml(TransferOrder order, String custName) {
        String name = safe(custName).isBlank() ? "貴賓" : escapeHtml(custName);

        return """
            <div style="font-family:'Noto Sans TC',Arial,sans-serif;max-width:640px;margin:0 auto;padding:24px;background:#f7fbff;color:#102033;">
              <div style="background:#ffffff;border-radius:14px;padding:28px;border:1px solid #dbe8f7;">

                <h2 style="margin:0 0 12px;color:#0057b8;">🚗 OneRent 專車接送預約確認</h2>
                <p style="margin:0 0 20px;line-height:1.8;">%s 您好，您的專車接送預約已成功建立，以下是本次預約資訊：</p>

                <table style="width:100%%;border-collapse:collapse;font-size:15px;">
                  %s
                  %s
                  %s
                  %s
                  %s
                  %s
                  %s
                  %s
                </table>

                <div style="margin:24px 0 0;padding:16px;background:#fff8e6;border-radius:8px;border:1px solid #ffe0a3;">
                  <p style="margin:0;font-size:13px;color:#8a6d3b;line-height:1.7;">
                    📌 <strong>注意事項</strong><br>
                    ・實際費用以司機到達後確認之路線計算為準<br>
                    ・若航班延誤，本公司提供免費等候 60 分鐘<br>
                    ・取消政策：搭車前 12 小時以上取消全額退費
                  </p>
                </div>

                <p style="margin:24px 0 0;color:#607089;font-size:13px;line-height:1.7;">
                  您可以登入會員中心查看訂單狀態。若資料有誤，請盡快聯繫 OneRent 服務人員。
                </p>
              </div>

              <p style="text-align:center;color:#a0aec0;font-size:12px;margin-top:16px;">
                此信件由系統自動發送，請勿直接回覆。
              </p>
            </div>
            """.formatted(
                name,
                row("訂單編號", "#" + order.getTransferId()),
                row("接送類別", safe(order.getTransferType())),
                row("預約時間", formatDateTime(order.getScheduledPickupTime())),
                row("上車地點", safe(order.getPickupLocation())),
                row("下車地點", safe(order.getDropoffLocation())),
                row("乘客人數", order.getPassengerCount() != null ? order.getPassengerCount() + " 人" : "未指定"),
                row("行李件數", order.getLuggageCount() != null ? order.getLuggageCount() + " 件" : "未指定"),
                row("預估金額", formatCurrency(order.getTotalAmount()))
            );
    }

    private String row(String label, String value) {
        return """
            <tr>
              <td style="width:100px;padding:10px 0;color:#5b6b80;border-top:1px solid #edf2f8;">%s</td>
              <td style="padding:10px 0;font-weight:700;border-top:1px solid #edf2f8;">%s</td>
            </tr>
            """.formatted(escapeHtml(label), escapeHtml(value));
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "未指定" : value.format(DATE_TIME_FORMATTER);
    }

    private String formatCurrency(BigDecimal value) {
        BigDecimal amount = value == null ? BigDecimal.ZERO : value;
        NumberFormat formatter = NumberFormat.getCurrencyInstance(Locale.TAIWAN);
        formatter.setMaximumFractionDigits(0);
        return formatter.format(amount);
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private String escapeHtml(String value) {
        return safe(value)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
