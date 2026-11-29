package com.vetclinic.profile.service;

import com.vetclinic.profile.domain.Address;
import com.vetclinic.profile.domain.CustomerProfile;
import com.vetclinic.profile.dto.AddressRequest;
import com.vetclinic.profile.dto.AddressResponse;
import com.vetclinic.profile.dto.CustomerProfileRequest;
import com.vetclinic.profile.dto.CustomerProfileResponse;
import com.vetclinic.profile.dto.PhotoUrls;
import com.vetclinic.profile.exception.ResourceNotFoundException;
import com.vetclinic.profile.repository.AddressRepository;
import com.vetclinic.profile.repository.CustomerProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomerProfileService {

    private final CustomerProfileRepository customerProfileRepository;
    private final AddressRepository addressRepository;
    private final PhotoStorageService photoStorageService;

    @Transactional
    public CustomerProfileResponse uploadMyPhoto(UUID userId, MultipartFile file) {
        CustomerProfile profile = getOrCreateProfile(userId);
        profile.setPhotoUrl(photoStorageService.store(PhotoUrls.CUSTOMERS, profile.getId(), file));
        profile.setPhotoVersion(profile.getPhotoVersion() + 1);
        customerProfileRepository.saveAndFlush(profile);
        return toProfileResponse(profile);
    }

    @Transactional
    public CustomerProfileResponse getMyProfile(UUID userId) {
        return toProfileResponse(getOrCreateProfile(userId));
    }

    // Xóa hồ sơ khách khi tài khoản bị xóa; địa chỉ tự xóa theo khóa ngoại
    @Transactional
    public void deleteByUserId(UUID userId) {
        customerProfileRepository.findByUserId(userId).ifPresent(customerProfileRepository::delete);
    }

    // Staff hoặc Admin xem hồ sơ theo id, không tự tạo nếu chưa có
    @Transactional(readOnly = true)
    public CustomerProfileResponse getProfileById(UUID customerProfileId) {
        CustomerProfile profile = customerProfileRepository.findById(customerProfileId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found: " + customerProfileId));
        return toProfileResponse(profile);
    }

    // Tra hồ sơ theo mã tài khoản, không tự tạo nếu chưa có
    @Transactional(readOnly = true)
    public CustomerProfileResponse getProfileByUserId(UUID userId) {
        CustomerProfile profile = customerProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found for user: " + userId));
        return toProfileResponse(profile);
    }

    @Transactional
    public CustomerProfileResponse updateMyProfile(UUID userId, CustomerProfileRequest request) {
        CustomerProfile profile = getOrCreateProfile(userId);
        profile.setPhone(request.phone());
        profile.setDateOfBirth(request.dateOfBirth());
        profile.setGender(request.gender());
        // Lưu và flush ngay để có thời gian cập nhật trong response
        customerProfileRepository.saveAndFlush(profile);
        return toProfileResponse(profile);
    }

    // Không để readOnly vì có thể phải tạo hồ sơ mới
    @Transactional
    public List<AddressResponse> listAddresses(UUID userId) {
        CustomerProfile profile = getOrCreateProfile(userId);
        return addressRepository.findByCustomerProfileId(profile.getId()).stream()
                .map(this::toAddressResponse)
                .toList();
    }

    @Transactional
    public AddressResponse createAddress(UUID userId, AddressRequest request) {
        CustomerProfile profile = getOrCreateProfile(userId);

        if (request.isDefault()) {
            clearOtherDefaultAddresses(profile.getId(), null);
        }

        Address address = Address.builder()
                .customerProfile(profile)
                .line1(request.line1())
                .line2(request.line2())
                .ward(request.ward())
                .city(request.city())
                .isDefault(request.isDefault())
                .build();

        addressRepository.saveAndFlush(address);
        return toAddressResponse(address);
    }

    @Transactional
    public AddressResponse updateAddress(UUID userId, UUID addressId, AddressRequest request) {
        CustomerProfile profile = getOrCreateProfile(userId);
        Address address = addressRepository.findByIdAndCustomerProfileId(addressId, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Address not found: " + addressId));

        if (request.isDefault()) {
            clearOtherDefaultAddresses(profile.getId(), addressId);
        }

        address.setLine1(request.line1());
        address.setLine2(request.line2());
        address.setWard(request.ward());
        address.setCity(request.city());
        address.setDefault(request.isDefault());

        addressRepository.saveAndFlush(address);
        return toAddressResponse(address);
    }

    @Transactional
    public void deleteAddress(UUID userId, UUID addressId) {
        CustomerProfile profile = getOrCreateProfile(userId);
        Address address = addressRepository.findByIdAndCustomerProfileId(addressId, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Address not found: " + addressId));
        addressRepository.delete(address);
    }

    // Tạo hồ sơ kèm số điện thoại cho khách mở tài khoản tại quầy, không ghi đè số đã có
    @Transactional
    public void ensureProfileWithPhone(UUID userId, String phone) {
        CustomerProfile profile = getOrCreateProfile(userId);
        if (phone != null && !phone.isBlank() && (profile.getPhone() == null || profile.getPhone().isBlank())) {
            profile.setPhone(phone.trim());
            customerProfileRepository.saveAndFlush(profile);
        }
    }

    private CustomerProfile getOrCreateProfile(UUID userId) {
        return customerProfileRepository.findByUserId(userId)
                .orElseGet(() -> customerProfileRepository.saveAndFlush(
                        CustomerProfile.builder().userId(userId).build()));
    }

    // Bỏ cờ mặc định ở các địa chỉ khác, trừ địa chỉ đang sửa
    private void clearOtherDefaultAddresses(UUID customerProfileId, UUID excludeAddressId) {
        List<Address> toUnset = addressRepository.findByCustomerProfileId(customerProfileId).stream()
                .filter(Address::isDefault)
                .filter(a -> excludeAddressId == null || !a.getId().equals(excludeAddressId))
                .toList();

        if (!toUnset.isEmpty()) {
            toUnset.forEach(a -> a.setDefault(false));
            addressRepository.saveAll(toUnset);
        }
    }

    private CustomerProfileResponse toProfileResponse(CustomerProfile profile) {
        return new CustomerProfileResponse(profile.getId(), profile.getUserId(), profile.getPhone(),
                profile.getDateOfBirth(), profile.getGender(), PhotoUrls.resolve(profile.getPhotoUrl(), PhotoUrls.CUSTOMERS, profile.getId(), profile.getPhotoVersion()),
                profile.getCreatedAt(), profile.getUpdatedAt());
    }

    private AddressResponse toAddressResponse(Address address) {
        return new AddressResponse(address.getId(), address.getLine1(), address.getLine2(), address.getWard(),
                address.getCity(), address.isDefault(), address.getCreatedAt(), address.getUpdatedAt());
    }

}
