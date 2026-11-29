package com.vetclinic.notification.service;

import com.vetclinic.notification.messaging.AppointmentCreatedEvent;
import com.vetclinic.notification.messaging.AppointmentNotificationEvent;
import com.vetclinic.notification.messaging.OrderStatusChangedEvent;
import org.springframework.web.util.HtmlUtils;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    // Hiển thị thời hạn token theo giờ Việt Nam
    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter.ofPattern("HH:mm 'ngày' dd/MM/yyyy")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final JavaMailSender mailSender;

    // Link trỏ về trang frontend, frontend tự gọi API xác thực email
    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    public void sendVerificationEmail(String toEmail, String firstName, String verificationToken,
                                       Instant verificationTokenExpiresAt) {
        String verificationLink = frontendUrl + "/verify-email?token=" + verificationToken;
        String expiresAtText = EXPIRY_FORMAT.format(verificationTokenExpiresAt);

        // Ghép HTML trực tiếp, chưa cần template engine
        String html = "<p>Chào " + firstName + ",</p>"
                + "<p>Vui lòng xác thực tài khoản bằng cách nhấn vào link sau:</p>"
                + "<p><a href=\"" + verificationLink + "\">" + verificationLink + "</a></p>"
                + "<p>Link có hiệu lực đến <strong>" + expiresAtText + "</strong>. "
                + "Nếu hết hạn, vui lòng đăng ký lại.</p>"
                + "<p>VetClinic</p>";

        send(toEmail, "Xác thực tài khoản VetClinic", html);
    }

    // Gửi email đặt lại mật khẩu, escape tên người dùng và hiện giờ hết hạn
    public void sendPasswordResetEmail(String toEmail, String firstName, String resetToken,
                                       Instant resetTokenExpiresAt) {
        String resetLink = frontendUrl + "/reset-password?token=" + resetToken;
        String expiresAtText = EXPIRY_FORMAT.format(resetTokenExpiresAt);

        String html = "<p>Chào " + esc(firstName) + ",</p>"
                + "<p>Chúng tôi nhận được yêu cầu đặt lại mật khẩu cho tài khoản VetClinic của bạn. "
                + "Nhấn vào link sau để đặt mật khẩu mới:</p>"
                + "<p><a href=\"" + esc(resetLink) + "\">" + esc(resetLink) + "</a></p>"
                + "<p>Link có hiệu lực trong <strong>1 giờ</strong> (đến <strong>" + expiresAtText
                + "</strong>) và chỉ dùng được một lần.</p>"
                + "<p>Nếu bạn không yêu cầu việc này, hãy bỏ qua email — mật khẩu của bạn vẫn giữ nguyên.</p>"
                + "<p>VetClinic</p>";

        send(toEmail, "Đặt lại mật khẩu VetClinic", html);
    }

    // Gửi email xác nhận đặt lịch khám, mọi giá trị do khách gõ đều được escape HTML
    public void sendAppointmentConfirmation(AppointmentCreatedEvent event) {
        String pet = event.petName() == null || event.petName().isBlank() ? "thú cưng của bạn" : event.petName();
        String doctor = event.doctorName() == null || event.doctorName().isBlank()
                ? "bác sĩ đang rảnh của phòng khám"
                : "bác sĩ " + event.doctorName();
        String link = frontendUrl + "/appointments/" + event.appointmentId();

        StringBuilder html = new StringBuilder()
                .append("<p>Phòng khám đã nhận lịch khám cho <strong>").append(esc(pet)).append("</strong>.</p>")
                .append("<p>Ngày <strong>").append(esc(DATE_FORMAT.format(event.date()))).append("</strong>, ")
                .append("từ <strong>").append(esc(TIME_FORMAT.format(event.startTime()))).append("</strong> ")
                .append("đến ").append(esc(TIME_FORMAT.format(event.endTime()))).append(".</p>")
                .append("<p>Người khám: ").append(esc(doctor)).append(".</p>");
        if (event.reason() != null && !event.reason().isBlank()) {
            html.append("<p>Lý do bạn đã ghi: ").append(esc(event.reason())).append("</p>");
        }
        html.append("<p>Xem chi tiết hoặc huỷ lịch: <a href=\"").append(esc(link)).append("\">")
                .append(esc(link)).append("</a></p>")
                .append("<p>VetClinic</p>");

        // Bỏ ký tự xuống dòng trong tiêu đề để không chèn được header
        send(event.customerEmail(), "Đã đặt lịch khám cho " + pet.replaceAll("[\r\n]+", " "), html.toString());
    }

    // Gửi email báo khách về lịch hẹn, trả false nếu không biết loại thư
    public boolean sendAppointmentNotification(AppointmentNotificationEvent event) {
        String pet = event.petName() == null || event.petName().isBlank() ? "thú cưng của bạn" : event.petName();
        String doctor = event.doctorName() == null || event.doctorName().isBlank()
                ? "bác sĩ của phòng khám"
                : "bác sĩ " + event.doctorName();
        String link = frontendUrl + "/appointments/" + event.appointmentId();
        String type = event.type() == null ? "" : event.type();

        StringBuilder html = new StringBuilder();
        String subject;
        switch (type) {
            case "REQUEST_RECEIVED" -> {
                subject = "Đã nhận yêu cầu đặt lịch cho " + pet;
                html.append("<p>Phòng khám đã nhận yêu cầu đặt lịch khám cho <strong>").append(esc(pet))
                        .append("</strong>.</p>")
                        .append("<p>Giờ bạn mong muốn: ").append(when(event)).append("</p>");
                details(html, event);
                html.append("<p>Đây <strong>chưa phải lịch đã chốt</strong>. Phòng khám sẽ xếp bác sĩ rảnh vào "
                                + "giờ đó và báo lại cho bạn qua email này.</p>")
                        .append(linkLine("Xem trạng thái hoặc huỷ yêu cầu", link));
            }
            case "CONFIRMED" -> {
                subject = "Lịch khám của " + pet + " đã được xác nhận";
                html.append("<p>Lịch khám cho <strong>").append(esc(pet))
                        .append("</strong> đã được xác nhận.</p>")
                        .append("<p>").append(when(event)).append("</p>")
                        .append("<p>Người khám: ").append(esc(doctor)).append(".</p>");
                details(html, event);
                html.append(linkLine("Xem chi tiết hoặc huỷ lịch", link));
            }
            case "PROPOSAL" -> {
                subject = "Phòng khám đề xuất giờ khác cho " + pet;
                html.append("<p>Giờ bạn chọn");
                if (event.preferredDate() != null && event.preferredTime() != null) {
                    html.append(" (").append(esc(TIME_FORMAT.format(event.preferredTime()))).append(", ")
                            .append(esc(DATE_FORMAT.format(event.preferredDate()))).append(")");
                }
                html.append(" chưa xếp được bác sĩ cho <strong>").append(esc(pet)).append("</strong>.</p>")
                        .append("<p>Phòng khám đề xuất: ").append(when(event)).append(" Người khám: ")
                        .append(esc(doctor)).append(".</p>")
                        .append("<p><strong>Bạn cần trả lời:</strong> mở link bên dưới để đồng ý giờ này hoặc "
                                + "huỷ lịch. Phòng khám đang giữ chỗ này cho bạn.</p>")
                        .append(linkLine("Trả lời đề xuất", link));
            }
            case "CANCELLED_BY_CLINIC" -> {
                subject = "Lịch khám của " + pet + " đã bị huỷ";
                html.append("<p>Phòng khám đã huỷ lịch khám cho <strong>").append(esc(pet))
                        .append("</strong> (").append(when(event).replaceAll("\\.$", "")).append(").</p>")
                        .append("<p>Rất tiếc về sự bất tiện này. Bạn có thể gửi yêu cầu đặt lịch mới, hoặc gọi "
                                + "phòng khám để được hỗ trợ.</p>")
                        .append(linkLine("Đặt lịch mới", frontendUrl + "/appointments/create"));
            }
            case "CANCELLED_OVERDUE" -> {
                subject = "Yêu cầu đặt lịch của " + pet + " đã bị huỷ";
                html.append("<p>Yêu cầu khám cho <strong>").append(esc(pet))
                        .append("</strong> (").append(when(event).replaceAll("\\.$", ""))
                        .append(") đã quá giờ mà phòng khám chưa xếp được bác sĩ nên đã được huỷ.</p>")
                        .append("<p>Rất tiếc về sự bất tiện này. Bạn có thể gửi yêu cầu đặt lịch mới, hoặc gọi "
                                + "phòng khám để được hỗ trợ.</p>")
                        .append(linkLine("Đặt lịch mới", frontendUrl + "/appointments/create"));
            }
            default -> {
                return false;
            }
        }
        html.append("<p>VetClinic</p>");

        // Bỏ ký tự xuống dòng trong tiêu đề để không chèn được header
        send(event.customerEmail(), subject.replaceAll("[\r\n]+", " "), html.toString());
        return true;
    }

    // Gửi email báo khách về đơn hàng, trả false với trạng thái không cần gửi thư
    public boolean sendOrderStatus(OrderStatusChangedEvent event) {
        String code = event.orderCode() == null || event.orderCode().isBlank() ? "" : event.orderCode().trim();
        String name = event.recipientName() == null || event.recipientName().isBlank()
                ? "bạn" : event.recipientName().trim();
        String link = frontendUrl + "/user/orders/" + event.orderId();
        String status = event.status() == null ? "" : event.status();

        StringBuilder html = new StringBuilder();
        String subject;
        switch (status) {
            case "SHIPPING" -> {
                subject = "Đơn hàng " + code + " đang được giao";
                html.append("<p>Chào ").append(esc(name)).append(",</p>")
                        .append("<p>Đơn hàng <strong>").append(esc(code))
                        .append("</strong> đang trên đường giao đến bạn.</p>");
                if ("COD".equals(event.paymentMethod())) {
                    html.append("<p>Bạn thanh toán khi nhận hàng.</p>");
                }
                html.append("<p>Nhận được hàng, bạn vui lòng bấm <strong>Đã nhận hàng</strong> trong chi tiết đơn.</p>")
                        .append(linkLine("Xem đơn hàng", link));
            }
            case "COMPLETED" -> {
                subject = "Đơn hàng " + code + " đã giao xong";
                html.append("<p>Chào ").append(esc(name)).append(",</p>")
                        .append("<p>Đơn hàng <strong>").append(esc(code))
                        .append("</strong> đã giao xong. Cảm ơn bạn đã mua hàng tại VetClinic.</p>")
                        .append(linkLine("Xem đơn hàng", link));
            }
            case "CANCELLED" -> {
                subject = "Đơn hàng " + code + " đã bị huỷ";
                html.append("<p>Chào ").append(esc(name)).append(",</p>")
                        .append("<p>Đơn hàng <strong>").append(esc(code)).append("</strong> đã bị huỷ.</p>");
                if (event.cancelReason() != null && !event.cancelReason().isBlank()) {
                    html.append("<p>Lý do: ").append(esc(event.cancelReason().trim())).append("</p>");
                }
                if (event.refundNeeded()) {
                    html.append("<p>Bạn đã thanh toán online nên cửa hàng sẽ hoàn lại tiền cho bạn.</p>");
                }
                html.append("<p>Rất tiếc về sự bất tiện này. Bạn có thể đặt lại bất cứ lúc nào.</p>")
                        .append(linkLine("Xem đơn hàng", link));
            }
            default -> {
                return false;
            }
        }
        html.append("<p>VetClinic</p>");

        send(event.customerEmail(), subject.replaceAll("[\r\n]+", " "), html.toString());
        return true;
    }

    // Ghép câu ngày giờ khám đã escape
    private static String when(AppointmentNotificationEvent event) {
        if (event.date() == null || event.startTime() == null) {
            return "";
        }
        String text = "Ngày <strong>" + esc(DATE_FORMAT.format(event.date())) + "</strong>, từ <strong>"
                + esc(TIME_FORMAT.format(event.startTime())) + "</strong>";
        if (event.endTime() != null) {
            text += " đến " + esc(TIME_FORMAT.format(event.endTime()));
        }
        return text + ".";
    }

    private static void details(StringBuilder html, AppointmentNotificationEvent event) {
        if (event.serviceName() != null && !event.serviceName().isBlank()) {
            html.append("<p>Dịch vụ: ").append(esc(event.serviceName())).append("</p>");
        }
        if (event.reason() != null && !event.reason().isBlank()) {
            html.append("<p>Lý do bạn đã ghi: ").append(esc(event.reason())).append("</p>");
        }
    }

    private static String linkLine(String label, String link) {
        return "<p>" + esc(label) + ": <a href=\"" + esc(link) + "\">" + esc(link) + "</a></p>";
    }

    private static String esc(String value) {
        return HtmlUtils.htmlEscape(value, "UTF-8");
    }

    private void send(String toEmail, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Sent email \"{}\" to {}", subject, toEmail);
        } catch (MessagingException e) {
            // Ném lại lỗi để RabbitMQ thử lại thay vì âm thầm mất email
            throw new IllegalStateException("Failed to build email for " + toEmail, e);
        }
    }
}
