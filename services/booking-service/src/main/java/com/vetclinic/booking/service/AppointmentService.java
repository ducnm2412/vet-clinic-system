package com.vetclinic.booking.service;

import com.vetclinic.booking.client.PetServiceClient;
import com.vetclinic.booking.client.ProfileServiceClient;
import com.vetclinic.booking.domain.Appointment;
import com.vetclinic.booking.domain.ClinicService;
import com.vetclinic.booking.domain.AppointmentSlot;
import com.vetclinic.booking.domain.AppointmentStatus;
import com.vetclinic.booking.domain.ClinicSchedule;
import com.vetclinic.booking.domain.SlotStatus;
import com.vetclinic.booking.dto.AppointmentDetailResponse;
import com.vetclinic.booking.dto.AppointmentRequest;
import com.vetclinic.booking.dto.AppointmentResponse;
import com.vetclinic.booking.dto.DoctorSummaryResponse;
import com.vetclinic.booking.dto.PetResponse;
import com.vetclinic.booking.dto.SuggestedSlotResponse;
import com.vetclinic.booking.exception.ResourceNotFoundException;
import com.vetclinic.booking.exception.SlotFullyBookedException;
import com.vetclinic.booking.messaging.AppointmentCreatedEvent;
import com.vetclinic.booking.repository.AppointmentRepository;
import com.vetclinic.booking.repository.BlockedDoctorRepository;
import com.vetclinic.booking.repository.AppointmentSlotRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentSlotRepository appointmentSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final BlockedDoctorRepository blockedDoctorRepository;
    private final ProfileServiceClient profileServiceClient;
    private final ClinicServiceCatalog clinicServiceCatalog;
    private final PetServiceClient petServiceClient;
    private final SuggestionService suggestionService;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final AppointmentNotifier notifier;

    @Transactional
    public AppointmentResponse createAppointment(UUID customerUserId, String bearerToken, AppointmentRequest request) {
        return createAppointment(customerUserId, null, bearerToken, request);
    }

    // Khách đặt lịch vào slot, email lấy từ JWT để gửi xác nhận
    @Transactional
    public AppointmentResponse createAppointment(UUID customerUserId, String customerEmail, String bearerToken,
                                                 AppointmentRequest request) {
        return book(customerUserId, customerEmail, request, validateOwnsPet(request.petId(), bearerToken));
    }

    // Phần chung của hai đường đặt lịch
    private AppointmentResponse book(UUID customerUserId, String customerEmail, AppointmentRequest request,
                                    PetResponse pet) {
        // Chặn đặt vào khung giờ đã qua của hôm nay
        if (request.date().isEqual(LocalDate.now(ClinicSchedule.ZONE_ID))
                && !request.startTime().isAfter(LocalTime.now(ClinicSchedule.ZONE_ID))) {
            List<SuggestedSlotResponse> suggestions = suggestionService.findSuggestions(
                    request.date(), request.startTime());
            throw new SlotFullyBookedException(suggestions);
        }

        List<AppointmentSlot> available = appointmentSlotRepository.findAvailableForUpdate(
                request.date(), request.startTime());

        if (available.isEmpty()) {
            List<SuggestedSlotResponse> suggestions = suggestionService.findSuggestions(
                    request.date(), request.startTime());
            throw new SlotFullyBookedException(suggestions);
        }

        // Chọn bác sĩ có ít lịch nhất trong ngày khi nhiều bác sĩ cùng rảnh
        AppointmentSlot slot = available.stream()
                .min(Comparator.comparingLong(s -> appointmentRepository.countActiveAppointmentsForDoctorOnDate(
                        s.getDoctorUserId(), s.getDate())))
                .orElseThrow();
        slot.setStatus(SlotStatus.BOOKED);
        appointmentSlotRepository.saveAndFlush(slot);

        Appointment appointment = Appointment.builder()
                .slot(slot)
                .customerUserId(customerUserId)
                .petId(request.petId())
                // Kiểm tra dịch vụ còn cung cấp, null thì bỏ qua
                .service(clinicServiceCatalog.requireBookable(request.serviceId()))
                .reason(request.reason())
                .build();

        appointmentRepository.saveAndFlush(appointment);

        applicationEventPublisher.publishEvent(new AppointmentCreatedEvent(appointment.getId(), slot.getId(),
                slot.getDoctorUserId(), appointment.getCustomerUserId(), appointment.getPetId(), slot.getDate(),
                slot.getStartTime(), slot.getEndTime(), customerEmail, pet == null ? null : pet.name(),
                doctorNameOf(slot.getDoctorUserId()), appointment.getReason()));

        return toResponse(appointment);
    }

    // Xem chi tiết một lịch kèm thông tin thú cưng, dùng token của người gọi
    @Transactional(readOnly = true)
    public AppointmentDetailResponse getAppointmentDetail(UUID appointmentId, String bearerToken) {
        Appointment appointment = getAppointmentOrThrow(appointmentId);
        PetResponse pet = petServiceClient.getPetById(appointment.getPetId(), bearerToken);
        return toDetailResponse(appointment, pet);
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> listMyAppointments(UUID customerUserId) {
        return appointmentRepository.findByCustomerUserId(customerUserId).stream().map(this::toResponse).toList();
    }

    // Tìm lịch theo ngày, trạng thái, bác sĩ, tham số nào cũng có thể bỏ trống
    @Transactional(readOnly = true)
    public List<AppointmentResponse> search(LocalDate date, AppointmentStatus status, UUID doctorUserId) {
        return appointmentRepository.search(date, status, doctorUserId).stream().map(this::toResponse).toList();
    }

    // Huỷ lịch: nhân viên huỷ bất kỳ, khách chỉ huỷ của mình, không phải chủ thì báo không tìm thấy
    @Transactional
    public AppointmentResponse cancelAppointment(UUID appointmentId, UUID callerUserId, boolean privileged) {
        Appointment appointment = getAppointmentOrThrow(appointmentId);
        if (!privileged && !appointment.getCustomerUserId().equals(callerUserId)) {
            throw new ResourceNotFoundException("Appointment not found: " + appointmentId);
        }

        if (appointment.getStatus() != AppointmentStatus.CANCELLED) {
            // Chỉ lịch CONFIRMED mới có bác sĩ cần được báo huỷ
            boolean doctorHadIt = appointment.getStatus() == AppointmentStatus.CONFIRMED && appointment.getSlot() != null;
            // Đánh dấu yêu cầu bị huỷ vì đã quá giờ khách chọn
            boolean overdue = isOverdueRequest(appointment);
            appointment.setStatus(AppointmentStatus.CANCELLED);
            AppointmentSlot slot = appointment.getSlot();
            // Trả lại slot nếu lịch đã giữ slot
            if (slot != null) {
                // Bác sĩ đang bị khoá thì slot vừa trống chuyển sang BLOCKED
                slot.setStatus(blockedDoctorRepository.existsById(slot.getDoctorUserId())
                        ? SlotStatus.BLOCKED : SlotStatus.AVAILABLE);
                appointmentSlotRepository.saveAndFlush(slot);
            }
            appointmentRepository.saveAndFlush(appointment);
            // Chỉ báo khách khi phòng khám huỷ, khách tự huỷ thì không
            if (privileged && !appointment.getCustomerUserId().equals(callerUserId)) {
                if (overdue) {
                    notifier.cancelledOverdue(appointment);
                } else {
                    notifier.cancelledByClinic(appointment, doctorHadIt);
                }
            } else if (doctorHadIt) {
                notifier.cancelledByCustomer(appointment);
            }
        }

        return toResponse(appointment);
    }

    // Yêu cầu còn chờ xếp bác sĩ mà giờ mong muốn đã qua
    private static boolean isOverdueRequest(Appointment a) {
        if (a.getStatus() != AppointmentStatus.AWAITING_ASSIGNMENT
                || a.getPreferredDate() == null || a.getPreferredTime() == null) {
            return false;
        }
        LocalDate today = LocalDate.now(ClinicSchedule.ZONE_ID);
        return a.getPreferredDate().isBefore(today)
                || (a.getPreferredDate().isEqual(today)
                && !a.getPreferredTime().isAfter(LocalTime.now(ClinicSchedule.ZONE_ID)));
    }

    @Transactional
    public AppointmentResponse updateStatus(UUID appointmentId, AppointmentStatus newStatus) {
        Appointment appointment = getAppointmentOrThrow(appointmentId);
        // Lịch đang chờ xếp hoặc chờ khách đồng ý không được đổi trạng thái tay
        if ((appointment.getStatus() == AppointmentStatus.AWAITING_ASSIGNMENT
                || appointment.getStatus() == AppointmentStatus.AWAITING_CUSTOMER)
                && newStatus != AppointmentStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Lịch này đang chờ xếp bác sĩ hoặc chờ khách đồng ý nên chưa đổi sang " + newStatus + " được");
        }
        appointment.setStatus(newStatus);
        appointmentRepository.saveAndFlush(appointment);
        return toResponse(appointment);
    }

    // Đánh dấu lịch đã khám xong khi có bệnh án, gọi lại nhiều lần vẫn an toàn
    @Transactional
    public void completeAfterExam(UUID appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId).orElse(null);
        if (appointment == null) {
            log.warn("prescription.created cho lịch hẹn không có thật: {}", appointmentId);
            return;
        }
        if (appointment.getStatus() == AppointmentStatus.CONFIRMED || appointment.getStatus() == AppointmentStatus.PENDING) {
            appointment.setStatus(AppointmentStatus.COMPLETED);
            appointmentRepository.saveAndFlush(appointment);
            log.info("Lịch {} đã khám xong (bác sĩ lập bệnh án) -> COMPLETED", appointmentId);
        }
    }

    private Appointment getAppointmentOrThrow(UUID appointmentId) {
        return appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found: " + appointmentId));
    }

    // Lấy tên bác sĩ cho email, lỗi thì trả null để không hỏng việc đặt lịch
    private String doctorNameOf(UUID doctorUserId) {
        try {
            return profileServiceClient.listDoctors().stream()
                    .filter(d -> doctorUserId.equals(d.userId()))
                    .map(DoctorSummaryResponse::fullName)
                    .filter(name -> name != null && !name.isBlank())
                    .findFirst()
                    .orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private PetResponse validateOwnsPet(UUID petId, String bearerToken) {
        try {
            return petServiceClient.getMyPet(petId, bearerToken);
        } catch (FeignException.NotFound | FeignException.Forbidden e) {
            throw new ResourceNotFoundException("Pet not found or not owned by customer: " + petId);
        }
    }

    AppointmentResponse toResponse(Appointment appointment) {
        AppointmentSlot slot = appointment.getSlot();
        ClinicService service = appointment.getService();
        return new AppointmentResponse(appointment.getId(), slot == null ? null : slot.getId(),
                slot == null ? null : slot.getDoctorUserId(), appointment.effectiveDate(),
                appointment.effectiveStartTime(), appointment.effectiveEndTime(), appointment.getCustomerUserId(),
                appointment.getPetId(), service == null ? null : service.getId(),
                service == null ? null : service.getName(), appointment.getReason(), appointment.getStatus(),
                appointment.getCreatedAt(), appointment.getUpdatedAt(), appointment.getProposedDate(),
                appointment.getProposedTime(), appointment.getPreferredDate(), appointment.getPreferredTime());
    }

    private AppointmentDetailResponse toDetailResponse(Appointment appointment, PetResponse pet) {
        AppointmentSlot slot = appointment.getSlot();
        ClinicService service = appointment.getService();
        ClinicService billing = service != null ? service : clinicServiceCatalog.defaultBillingService().orElse(null);
        return new AppointmentDetailResponse(appointment.getId(), slot == null ? null : slot.getId(),
                slot == null ? null : slot.getDoctorUserId(), appointment.effectiveDate(),
                appointment.effectiveStartTime(), appointment.effectiveEndTime(), appointment.getCustomerUserId(),
                appointment.getPetId(), service == null ? null : service.getId(),
                service == null ? null : service.getName(),
                billing == null ? null : billing.getName(), billing == null ? null : billing.getReferencePrice(),
                appointment.getReason(), appointment.getStatus(),
                appointment.getCreatedAt(), appointment.getUpdatedAt(), appointment.getProposedDate(),
                appointment.getProposedTime(), appointment.getPreferredDate(), appointment.getPreferredTime(), pet);
    }
}
