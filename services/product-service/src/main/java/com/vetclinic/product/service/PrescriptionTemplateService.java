package com.vetclinic.product.service;

import com.vetclinic.product.domain.Medication;
import com.vetclinic.product.domain.PrescriptionTemplate;
import com.vetclinic.product.domain.PrescriptionTemplateItem;
import com.vetclinic.product.dto.PrescriptionTemplateItemRequest;
import com.vetclinic.product.dto.PrescriptionTemplateRequest;
import com.vetclinic.product.dto.PrescriptionTemplateResponse;
import com.vetclinic.product.dto.PrescriptionTemplateSummary;
import com.vetclinic.product.exception.DuplicateTemplateException;
import com.vetclinic.product.exception.InvalidTemplateException;
import com.vetclinic.product.exception.ResourceNotFoundException;
import com.vetclinic.product.repository.MedicationRepository;
import com.vetclinic.product.repository.PrescriptionTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Quản lý đơn mẫu theo bệnh
@Service
@RequiredArgsConstructor
public class PrescriptionTemplateService {

    private final PrescriptionTemplateRepository templateRepository;
    private final MedicationRepository medicationRepository;

    @Transactional(readOnly = true)
    public List<PrescriptionTemplateSummary> search(String query) {
        String escaped = TextNormalizer.escapeLike(TextNormalizer.normalize(query));
        return templateRepository.search(escaped).stream().map(PrescriptionTemplateSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public PrescriptionTemplateResponse get(UUID id) {
        return PrescriptionTemplateResponse.from(find(id));
    }

    @Transactional
    public PrescriptionTemplateResponse create(UUID createdBy, PrescriptionTemplateRequest request) {
        String name = request.name().trim();
        String searchName = TextNormalizer.normalize(name);
        if (templateRepository.existsBySearchName(searchName)) {
            throw duplicate(name);
        }
        PrescriptionTemplate template = PrescriptionTemplate.builder().createdBy(createdBy).build();
        fill(template, name, searchName, request, Set.of());
        return PrescriptionTemplateResponse.from(templateRepository.saveAndFlush(template));
    }

    @Transactional
    public PrescriptionTemplateResponse update(UUID id, PrescriptionTemplateRequest request) {
        PrescriptionTemplate template = find(id);
        String name = request.name().trim();
        String searchName = TextNormalizer.normalize(name);
        if (templateRepository.existsBySearchNameAndIdNot(searchName, id)) {
            throw duplicate(name);
        }
        // Thuốc đã có sẵn trong mẫu thì vẫn được giữ dù đã bị ẩn
        Set<UUID> alreadyInTemplate = new HashSet<>();
        template.getItems().forEach(item -> alreadyInTemplate.add(item.getMedication().getId()));
        fill(template, name, searchName, request, alreadyInTemplate);
        return PrescriptionTemplateResponse.from(templateRepository.saveAndFlush(template));
    }

    // Xoá hẳn đơn mẫu cùng các dòng thuốc
    @Transactional
    public void delete(UUID id) {
        templateRepository.delete(find(id));
    }

    private PrescriptionTemplate find(UUID id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn mẫu " + id));
    }

    private void fill(PrescriptionTemplate template, String name, String searchName,
                      PrescriptionTemplateRequest request, Set<UUID> allowedInactive) {
        template.setName(name);
        template.setSearchName(searchName);
        template.setDiagnosis(request.diagnosis().trim());
        template.setTreatment(blankToNull(request.treatment()));
        template.setNotes(blankToNull(request.notes()));

        List<PrescriptionTemplateItemRequest> requested = request.items() == null ? List.of() : request.items();
        Map<UUID, Medication> medications = loadMedications(requested);

        // Thay danh sách thuốc trên chính collection hiện có
        template.getItems().clear();
        for (int i = 0; i < requested.size(); i++) {
            PrescriptionTemplateItemRequest item = requested.get(i);
            Medication medication = medications.get(item.medicationId());
            if (medication == null) {
                throw new InvalidTemplateException("Thuốc " + item.medicationId() + " không có trong danh mục");
            }
            if (!medication.isActive() && !allowedInactive.contains(medication.getId())) {
                throw new InvalidTemplateException(
                        "Thuốc \"" + medication.getName() + "\" đã bị ẩn khỏi danh mục, không thêm vào mẫu được");
            }
            template.getItems().add(PrescriptionTemplateItem.builder()
                    .template(template)
                    .medication(medication)
                    .dosage(item.dosage().trim())
                    .frequency(item.frequency().trim())
                    .durationDays(item.durationDays())
                    .notes(blankToNull(item.notes()))
                    .sortOrder(i)
                    .build());
        }
    }

    private Map<UUID, Medication> loadMedications(List<PrescriptionTemplateItemRequest> requested) {
        Set<UUID> ids = new HashSet<>();
        requested.forEach(item -> ids.add(item.medicationId()));
        Map<UUID, Medication> byId = new HashMap<>();
        medicationRepository.findAllById(ids).forEach(m -> byId.put(m.getId(), m));
        return byId;
    }

    private static DuplicateTemplateException duplicate(String name) {
        return new DuplicateTemplateException("Đã có đơn mẫu tên \"" + name + "\"");
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
