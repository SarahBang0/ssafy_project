package com.ssafy.bidalarm.prespec.dto;

import java.time.LocalDateTime;

/** pre_spec_checklist 한 행. resultJson은 저장된 JSON 글자 그대로다. FR-PRESPEC-02.3 */
public record PreSpecChecklistRow(String preSpecNo, String resultJson, LocalDateTime madeAt) {}
