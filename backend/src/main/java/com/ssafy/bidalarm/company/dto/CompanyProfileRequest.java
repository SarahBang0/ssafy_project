package com.ssafy.bidalarm.company.dto;

import java.util.List;

public record CompanyProfileRequest(
    String name, String businessNo, String region, String industry, List<License> licenses) {}
