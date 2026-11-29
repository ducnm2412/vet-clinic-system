package com.vetclinic.pet.service;

import com.vetclinic.pet.client.BookingServiceClient;
import com.vetclinic.pet.client.ProductServiceClient;
import com.vetclinic.pet.domain.MedicalRecord;
import com.vetclinic.pet.domain.PrescriptionItem;
import com.vetclinic.pet.domain.PrescriptionStatus;
import com.vetclinic.pet.dto.MedicalRecordRequest;
import com.vetclinic.pet.dto.MedicalRecordResponse;
import com.vetclinic.pet.dto.PrescriptionItemResponse;
import com.vetclinic.pet.exception.BookingUnavailableException;
import com.vetclinic.pet.exception.PrescriptionNotPaidException;
import com.vetclinic.pet.exception.ResourceNotFoundException;
import com.vetclinic.pet.messaging.PrescriptionCreatedEvent;
import com.vetclinic.pet.repository.MedicalRecordRepository;
import com.vetclinic.pet.repository.PetRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// Nghiệp vụ bệnh án và đơn thuốc, chỉ hỏi booking-service lúc lập bệnh án
// rồi lưu sẵn thú cưng, chủ nuôi và bác sĩ để đọc về sau
@Slf4j
@Service
@RequiredArgsConstructor
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final PetRepository petRepository;
    private final BookingServiceClient bookingServiceClient;
    private final ProductServiceClient productServiceClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    // Tạo mới hoặc cập nhật bệnh án của một lịch hẹn
    @Transactional
    public MedicalRecordResponse createOrUpdate(UUID appointmentId, MedicalRecordRequest request,
                                               String bearerToken) {
        Optional<MedicalRecord> existing = medicalRecordRepository.findByAppointmentId(appointmentId);
        // Bác sĩ nào cũng sửa được, người khám vẫn là bác sĩ ghi trong lịch hẹn
        // Chỉ hỏi lịch hẹn ở lần tạo đầu để lấy dịch vụ cho phiếu thu
        BookingServiceClient.AppointmentRef newAppointment =
                existing.isPresent() ? null : fetchAppointment(appointmentId, bearerToken);
        MedicalRecord record = existing.orElseGet(() -> newRecordFor(appointmentId, newAppointment));

        record.setDiagnosis(request.diagnosis().trim());
        record.setTreatment(request.treatment());
        record.setNotes(request.notes());

        // Xóa rồi thêm trên chính collection hiện có để Hibernate xóa đúng các dòng thuốc cũ
        record.getPrescriptionItems().clear();
        if (request.prescriptionItems() != null) {
            request.prescriptionItems().forEach(item -> record.getPrescriptionItems().add(
                    PrescriptionItem.builder()
                            .medicalRecord(record)
                            .medicationName(item.medicationName())
                            .dosage(item.dosage())
                            .frequency(item.frequency())
                            .durationDays(item.durationDays())
                            .notes(item.notes())
                            .build()));
        }

        medicalRecordRepository.saveAndFlush(record);

        // Chỉ phát yêu cầu thanh toán ở lần tạo mới để tránh phiếu thu trùng
        if (existing.isEmpty()) {
            Map<String, BigDecimal> prices = catalogPrices(record, bearerToken);
            applicationEventPublisher.publishEvent(PrescriptionCreatedEvent.of(record, prices::get,
                    newAppointment.billingServiceName(), newAppointment.billingServicePrice()));
        }

        return toResponse(record);
    }

    // Lấy giá danh mục của các thuốc vừa kê từ product-service
    // Lỗi khi hỏi giá không được chặn việc lưu bệnh án
    private Map<String, BigDecimal> catalogPrices(MedicalRecord record, String bearerToken) {
        List<String> names = record.getPrescriptionItems().stream()
                .map(PrescriptionItem::getMedicationName).distinct().toList();
        if (names.isEmpty()) {
            return Map.of();
        }
        try {
            Map<String, BigDecimal> prices = productServiceClient.pricesByName(names, bearerToken);
            return prices == null ? Map.of() : prices;
        } catch (RuntimeException e) {
            log.warn("Khong lay duoc gia thuoc tu product-service, phieu thu se de trong don gia: {}",
                    e.toString());
            return Map.of();
        }
    }

    // Tạo bệnh án mới, kiểm tra lịch hẹn và thú cưng có thật
    private MedicalRecord newRecordFor(UUID appointmentId, BookingServiceClient.AppointmentRef appointment) {

        if (!petRepository.existsById(appointment.petId())) {
            throw new ResourceNotFoundException("Không tìm thấy thú cưng: " + appointment.petId());
        }

        return MedicalRecord.builder()
                .appointmentId(appointmentId)
                .petId(appointment.petId())
                .customerUserId(appointment.customerUserId())
                .doctorUserId(appointment.doctorUserId())
                .build();
    }

    private BookingServiceClient.AppointmentRef fetchAppointment(UUID appointmentId, String bearerToken) {
        try {
            return bookingServiceClient.getAppointment(appointmentId, bearerToken);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Không tìm thấy lịch hẹn: " + appointmentId);
        } catch (FeignException e) {
            // Trả 503 vì chưa hỏi được booking-service, không phải dữ liệu sai
            log.warn("Không hỏi được booking-service về lịch hẹn {}: {}", appointmentId, e.getMessage());
            throw new BookingUnavailableException(
                    "Chưa kiểm tra được lịch hẹn vì booking-service không trả lời. Thử lại sau.");
        }
    }

    // Lấy bệnh án theo lịch hẹn, khách chỉ xem được bệnh án của mình
    @Transactional(readOnly = true)
    public MedicalRecordResponse getByAppointment(UUID appointmentId, UUID callerUserId, boolean privileged) {
        MedicalRecord record = medicalRecordRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy bệnh án của lịch hẹn: " + appointmentId));

        if (!privileged && !record.getCustomerUserId().equals(callerUserId)) {
            throw new ResourceNotFoundException("Không tìm thấy bệnh án của lịch hẹn: " + appointmentId);
        }

        return toResponse(record);
    }

    // Lịch sử khám của một thú cưng cho người trong phòng khám
    @Transactional(readOnly = true)
    public List<MedicalRecordResponse> historyOfPet(UUID petId) {
        if (!petRepository.existsById(petId)) {
            throw new ResourceNotFoundException("Không tìm thấy thú cưng: " + petId);
        }
        return medicalRecordRepository.findByPetIdOrderByCreatedAtDesc(petId).stream().map(this::toResponse).toList();
    }

    // Lịch sử khám của thú cưng do khách đang đăng nhập nuôi
    @Transactional(readOnly = true)
    public List<MedicalRecordResponse> historyOfMyPet(UUID ownerUserId, UUID petId) {
        petRepository.findByIdAndOwnerUserId(petId, ownerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thú cưng: " + petId));
        return medicalRecordRepository.findByPetIdOrderByCreatedAtDesc(petId).stream().map(this::toResponse).toList();
    }

    // Quầy giao thuốc cho đơn đã thanh toán, đơn chưa trả tiền thì chặn
    @Transactional
    public MedicalRecordResponse receive(UUID appointmentId) {
        MedicalRecord record = medicalRecordRepository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy bệnh án của lịch hẹn: " + appointmentId));

        if (record.getStatus() == PrescriptionStatus.PENDING) {
            throw new PrescriptionNotPaidException("Đơn thuốc của lịch hẹn " + appointmentId
                    + " chưa được thanh toán, chưa giao thuốc được.");
        }

        if (record.getStatus() != PrescriptionStatus.RECEIVED) {
            record.setStatus(PrescriptionStatus.RECEIVED);
            medicalRecordRepository.saveAndFlush(record);
        }

        return toResponse(record);
    }

    // Đánh dấu đơn đã thanh toán và giao thuốc khi nhận payment.completed
    // Bỏ qua message lặp hoặc không tìm thấy để tránh requeue vô hạn
    @Transactional
    public void markPaid(UUID medicalRecordId) {
        Optional<MedicalRecord> record = medicalRecordRepository.findById(medicalRecordId);
        if (record.isEmpty()) {
            log.warn("payment.completed cho medicalRecordId={} không tồn tại", medicalRecordId);
            return;
        }

        if (record.get().getStatus() == PrescriptionStatus.PENDING) {
            record.get().setStatus(PrescriptionStatus.RECEIVED);
            medicalRecordRepository.saveAndFlush(record.get());
            log.info("Đơn thuốc {} đã thanh toán và giao thuốc", medicalRecordId);
        }
    }

    // Hàng đợi đơn đã thanh toán đang chờ giao, cũ nhất trước
    @Transactional(readOnly = true)
    public List<MedicalRecordResponse> listPaidQueue() {
        return medicalRecordRepository.findByStatusOrderByCreatedAtAsc(PrescriptionStatus.PAID).stream()
                .map(this::toResponse).toList();
    }

    // Bệnh án còn treo của một bác sĩ, gồm đơn chưa trả tiền hoặc chưa giao
    @Transactional(readOnly = true)
    public List<MedicalRecordResponse> listOutstandingOf(UUID doctorUserId) {
        return medicalRecordRepository.findByDoctorUserIdAndStatusInOrderByCreatedAtAsc(doctorUserId,
                        List.of(PrescriptionStatus.PENDING, PrescriptionStatus.PAID)).stream()
                .map(this::toResponse).toList();
    }

    private MedicalRecordResponse toResponse(MedicalRecord record) {
        return new MedicalRecordResponse(record.getId(), record.getAppointmentId(), record.getPetId(),
                record.getCustomerUserId(), record.getDoctorUserId(), record.getDiagnosis(), record.getTreatment(),
                record.getNotes(), record.getStatus(),
                record.getPrescriptionItems().stream().map(MedicalRecordService::toItemResponse).toList(),
                record.getCreatedAt(), record.getUpdatedAt());
    }

    private static PrescriptionItemResponse toItemResponse(PrescriptionItem item) {
        return new PrescriptionItemResponse(item.getId(), item.getMedicationName(), item.getDosage(),
                item.getFrequency(), item.getDurationDays(), item.getNotes());
    }
}
