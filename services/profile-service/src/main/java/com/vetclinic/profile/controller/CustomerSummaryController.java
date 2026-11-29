package com.vetclinic.profile.controller;

import com.vetclinic.profile.dto.CustomerSummaryResponse;
import com.vetclinic.profile.service.CustomerSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

// API tóm tắt hồ sơ nhiều khách cho admin, tối đa 100 userId mỗi lần
@RestController
@RequiredArgsConstructor
public class CustomerSummaryController {

    private final CustomerSummaryService customerSummaryService;

    @GetMapping("/profile/customers/summary")
    public List<CustomerSummaryResponse> summary(@RequestParam List<UUID> userIds) {
        return customerSummaryService.summarize(userIds);
    }
}
