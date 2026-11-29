package com.vetclinic.booking.service;

import com.vetclinic.booking.client.PetServiceClient;
import com.vetclinic.booking.client.ProfileServiceClient;
import com.vetclinic.booking.domain.AppointmentSlot;
import com.vetclinic.booking.domain.AppointmentStatus;
import com.vetclinic.booking.dto.AppointmentDetailResponse;
import com.vetclinic.booking.dto.AppointmentRequest;
import com.vetclinic.booking.dto.AppointmentResponse;
import com.vetclinic.booking.dto.DoctorSummaryResponse;
import com.vetclinic.booking.messaging.AppointmentCreatedEvent;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import com.vetclinic.booking.dto.PetResponse;
import com.vetclinic.booking.repository.AppointmentSlotRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Mọi response lịch hẹn phải có mã bác sĩ khám
@SpringBootTest(properties = "eureka.client.enabled=false")
@Transactional
@RecordApplicationEvents
class AppointmentDoctorTest {

    @Autowired
    private ApplicationEvents events;

    private static final LocalDate DATE = LocalDate.of(2027, 6, 1);
    private static final LocalTime NINE = LocalTime.of(9, 0);

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private AppointmentSlotRepository appointmentSlotRepository;

    @MockBean
    private ProfileServiceClient profileServiceClient;

    @MockBean
    private PetServiceClient petServiceClient;

    private AppointmentSlot slotFor(UUID doctorUserId, LocalTime start) {
        return appointmentSlotRepository.saveAndFlush(AppointmentSlot.builder()
                .doctorUserId(doctorUserId).date(DATE).startTime(start).endTime(start.plusMinutes(30)).build());
    }

    private AppointmentResponse book(UUID customer, LocalTime start) {
        when(petServiceClient.getMyPet(any(), any())).thenReturn(pet());
        return appointmentService.createAppointment(customer, "Bearer t", new AppointmentRequest(UUID.randomUUID(), DATE, start, null, null));
    }

    @Test
    void create_returnsTheDoctorTheSystemAssigned() {
        UUID doctor = UUID.randomUUID();
        slotFor(doctor, NINE);

        // Hệ thống tự xếp bác sĩ nên phải trả về cho khách biết
        assertThat(book(UUID.randomUUID(), NINE).doctorUserId()).isEqualTo(doctor);
    }

    @Test
    void listMine_includesDoctor() {
        UUID doctor = UUID.randomUUID();
        UUID customer = UUID.randomUUID();
        slotFor(doctor, NINE);
        book(customer, NINE);

        List<AppointmentResponse> mine = appointmentService.listMyAppointments(customer);

        assertThat(mine).singleElement().extracting(AppointmentResponse::doctorUserId).isEqualTo(doctor);
    }

    @Test
    void search_includesDoctorOnEveryRow() {
        // Danh sách chung của nhiều bác sĩ
        UUID doctorA = UUID.randomUUID();
        UUID doctorB = UUID.randomUUID();
        slotFor(doctorA, NINE);
        slotFor(doctorB, LocalTime.of(9, 30));
        book(UUID.randomUUID(), NINE);
        book(UUID.randomUUID(), LocalTime.of(9, 30));

        List<AppointmentResponse> all = appointmentService.search(DATE, null, null);

        assertThat(all).extracting(AppointmentResponse::doctorUserId).containsExactlyInAnyOrder(doctorA, doctorB);
    }

    @Test
    void detail_includesDoctor() {
        UUID doctor = UUID.randomUUID();
        slotFor(doctor, NINE);
        AppointmentResponse created = book(UUID.randomUUID(), NINE);
        when(petServiceClient.getPetById(any(), any())).thenReturn(pet());

        AppointmentDetailResponse detail = appointmentService.getAppointmentDetail(created.id(), "Bearer staff");

        assertThat(detail.doctorUserId()).isEqualTo(doctor);
    }

    @Test
    void cancelAndStatusUpdate_keepDoctorInResponse() {
        // Lịch đã huỷ vẫn giữ mã bác sĩ dù slot đã trống
        UUID doctor = UUID.randomUUID();
        slotFor(doctor, NINE);
        AppointmentResponse created = book(UUID.randomUUID(), NINE);

        assertThat(appointmentService.updateStatus(created.id(), AppointmentStatus.CONFIRMED).doctorUserId())
                .isEqualTo(doctor);
        assertThat(appointmentService.cancelAppointment(created.id(), null, true).doctorUserId())
                .isEqualTo(doctor);
    }

    @Test
    void createdEvent_carriesEverythingTheConfirmationEmailNeeds() {
        // Sự kiện phải có đủ thông tin để soạn email
        UUID doctor = UUID.randomUUID();
        slotFor(doctor, NINE);
        when(petServiceClient.getMyPet(any(), any())).thenReturn(pet());
        when(profileServiceClient.listDoctors()).thenReturn(List.of(
                new DoctorSummaryResponse(UUID.randomUUID(), doctor, "Trần Minh Khoa", "Nội khoa", null, 8)));

        appointmentService.createAppointment(UUID.randomUUID(), "khach@example.com", "Bearer t",
                new AppointmentRequest(UUID.randomUUID(), DATE, NINE, null, "Bỏ ăn"));

        AppointmentCreatedEvent e = events.stream(AppointmentCreatedEvent.class).findFirst().orElseThrow();
        assertThat(e.customerEmail()).isEqualTo("khach@example.com");
        assertThat(e.petName()).isEqualTo("Milo");
        assertThat(e.doctorName()).isEqualTo("Trần Minh Khoa");
        assertThat(e.reason()).isEqualTo("Bỏ ăn");
    }

    @Test
    void createdEvent_whenProfileServiceDown_stillBooks() {
        // Lỗi tra tên bác sĩ không được làm hỏng việc đặt lịch
        UUID doctor = UUID.randomUUID();
        slotFor(doctor, NINE);
        when(petServiceClient.getMyPet(any(), any())).thenReturn(pet());
        when(profileServiceClient.listDoctors()).thenThrow(new RuntimeException("profile-service down"));

        AppointmentResponse res = appointmentService.createAppointment(UUID.randomUUID(), "khach@example.com",
                "Bearer t", new AppointmentRequest(UUID.randomUUID(), DATE, NINE, null, null));

        assertThat(res.doctorUserId()).isEqualTo(doctor);
        assertThat(events.stream(AppointmentCreatedEvent.class).findFirst().orElseThrow().doctorName()).isNull();
    }

    private static PetResponse pet() {
        return new PetResponse(UUID.randomUUID(), UUID.randomUUID(), "Milo", "Chó", "Poodle", "MALE",
                LocalDate.of(2020, 1, 1), null, null, null, Instant.now(), Instant.now());
    }
}
