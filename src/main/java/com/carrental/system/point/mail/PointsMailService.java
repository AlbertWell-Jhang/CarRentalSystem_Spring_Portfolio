package com.carrental.system.point.mail;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.carrental.system.login.entity.CustomerBean;
import com.carrental.system.point.entity.PointsHistory;

import jakarta.mail.internet.MimeMessage;

@Service
public class PointsMailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    public PointsMailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    // ── 寄送點數對帳單 ──
    public void sendPointsStatement(CustomerBean customer, List<PointsHistory> histories, int days) {
        if (customer == null || customer.getCustEmail() == null || customer.getCustEmail().isBlank()) return;

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(customer.getCustEmail());
            helper.setSubject("OneRent 點數對帳明細");
            helper.setText(buildStatementHtml(customer, histories, days), true);

            mailSender.send(message);
        } catch (Exception e) {
            throw new RuntimeException("點數對帳單寄送失敗：" + e.getMessage(), e);
        }
    }

    private String buildStatementHtml(CustomerBean customer, List<PointsHistory> histories, int days) {
        String name = escapeHtml(fallback(customer.getCustName(), "會員"));
        String today = LocalDate.now().toString();
        String start = LocalDate.now().minusDays(days).toString();

        // 篩選出指定天數內的紀錄，並依時間降冪排列
        List<PointsHistory> filtered = histories.stream()
                .filter(h -> h.getCreateTime() != null &&
                        h.getCreateTime().isAfter(LocalDateTime.now().minusDays(days)))
                .sorted((a, b) -> b.getCreateTime().compareTo(a.getCreateTime()))
                .collect(Collectors.toList());

        String rows = filtered.isEmpty()
                ? "<tr><td colspan='4' style='padding:12px;text-align:center;color:#999;'>此區間無異動紀錄</td></tr>"
                : filtered.stream().map(h -> """
                    <tr>
                      <td style="padding:8px 12px;border-bottom:1px solid #eee;">%s</td>
                      <td style="padding:8px 12px;border-bottom:1px solid #eee;">%s</td>
                      <td style="padding:8px 12px;border-bottom:1px solid #eee;text-align:right;font-weight:bold;color:%s;">%s</td>
                      <td style="padding:8px 12px;border-bottom:1px solid #eee;color:#607089;">%s</td>
                    </tr>
                    """.formatted(
                        h.getCreateTime().toLocalDate().toString(),
                        escapeHtml(fallback(getChangeTypeLabel(h.getChangeType().name()), h.getChangeType().name())),
                        h.getPointsChange() > 0 ? "#1D9E75" : "#D85A30",
                        (h.getPointsChange() > 0 ? "+" : "") + h.getPointsChange(),
                        escapeHtml(fallback(h.getNotes(), "—"))
                    )).collect(Collectors.joining());

        return """
            <div style="font-family:'Noto Sans TC',Arial,sans-serif;max-width:640px;margin:0 auto;padding:24px;background:#f7fbff;">
              <div style="background:#fff;border-radius:12px;padding:28px;border:1px solid #dbe8f7;">
                <h2 style="margin:0 0 4px;color:#0150AD;">OneRent 點數對帳明細</h2>
                <p style="margin:0 0 20px;color:#607089;font-size:13px;">由客服人員依您要求產製</p>

                <table style="width:100%%;border-collapse:collapse;font-size:13px;margin-bottom:20px;">
                  <tr><td style="padding:4px 0;color:#607089;width:100px;">會員姓名</td><td style="padding:4px 0;font-weight:bold;">%s</td></tr>
                  <tr><td style="padding:4px 0;color:#607089;">會員編號</td><td style="padding:4px 0;">%s</td></tr>
                  <tr><td style="padding:4px 0;color:#607089;">目前點數</td><td style="padding:4px 0;font-weight:bold;color:#0150AD;">%s pt</td></tr>
                  <tr><td style="padding:4px 0;color:#607089;">查詢區間</td><td style="padding:4px 0;">%s ～ %s（近 %s 天）</td></tr>
                </table>

                <h3 style="margin:0 0 12px;font-size:15px;color:#102033;border-bottom:2px solid #0150AD;padding-bottom:8px;">點數異動紀錄</h3>
                <table style="width:100%%;border-collapse:collapse;font-size:13px;">
                  <thead>
                    <tr style="background:#eef6ff;">
                      <th style="padding:8px 12px;text-align:left;color:#0150AD;">日期</th>
                      <th style="padding:8px 12px;text-align:left;color:#0150AD;">類型</th>
                      <th style="padding:8px 12px;text-align:right;color:#0150AD;">異動點數</th>
                      <th style="padding:8px 12px;text-align:left;color:#0150AD;">備註</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>

                <p style="margin-top:24px;font-size:12px;color:#99a8b8;border-top:1px solid #eee;padding-top:16px;">
                  如對以上紀錄有疑問，請聯繫客服：0800-123-456<br>
                  本信件由系統自動產製，請勿直接回覆。
                </p>
              </div>
            </div>
            """.formatted(
                name,
                customer.getCustId(),
                customer.getCurrentPoints(),
                start, today, days,
                rows
            );
    }

    private String getChangeTypeLabel(String changeType) {
        if (changeType == null) return "未知";
        return switch (changeType) {
            case "RENTAL" -> "租車累點";
            case "TRANSFER" -> "專車累點";
            case "BIRTHDAY" -> "生日贈點";
            case "EXPIRED" -> "點數過期";
            case "REDEMPTION" -> "兌換消耗";
            case "FIRST_RENTAL" -> "首租獎勵";
            case "WELCOME_BONUS" -> "新會員贈點";
            default -> changeType;
        };
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private String fallback(String value, String defaultValue) {
        String text = safe(value);
        return text.isBlank() ? defaultValue : text;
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