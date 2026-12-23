<script setup>
// FR-USER-03.12 소재 지역 칸: 시·도 / 시·군·구 두 칸 (둘 다 목록에서 고르는 v-select, 정한 것 36번).
// 맨 위 선택지는 「선택 안 함」(값 null). 값·목록·불러오기 상태는 부모가 넘기고 바뀌면 이벤트로 올린다.
// 시·도를 바꿀 때 시·군·구를 비우는 일은 부모가 한다. 목록 실패 안내·다시 시도·「목록에 없음」 안내는 이 칸 아래에 둔다.
import { computed } from 'vue'

import CompanyFormRow from '@/components/company/CompanyFormRow.vue'
import { RotateCw } from '@lucide/vue'

const NONE = { title: '선택 안 함', value: null }

const props = defineProps({
  // 고른 시·도·시·군·구 (없으면 null)
  province: { type: String, default: null },
  district: { type: String, default: null },
  // 지역 목록 [{ name, districts }] (서버가 준 순서)
  regions: { type: Array, default: () => [] },
  // 목록을 부르는 중 / 불러오기 실패 / 실패 뒤 다시 부르는 중
  loading: { type: Boolean, default: false },
  failed: { type: Boolean, default: false },
  retrying: { type: Boolean, default: false },
  // 불러온 지역이 목록에 없을 때 그 글자 (아니면 null)
  missingRegion: { type: String, default: null },
  // 목록을 못 불러왔을 때 실패 안내 아래에 보일 저장된 지역 글자 (없으면 null, 정한 것 37번)
  savedRegion: { type: String, default: null },
  // 저장 요청 중이라 두 칸을 막는다
  disabled: { type: Boolean, default: false },
  // 칸 id의 바탕 (라벨 for와 연결)
  idBase: { type: String, required: true },
})

const emit = defineEmits(['update:province', 'update:district', 'retry'])

const labelId = computed(() => `${props.idBase}-label`)
const provinceId = computed(() => `${props.idBase}-province`)
const districtId = computed(() => `${props.idBase}-district`)
const noteId = computed(() => `${props.idBase}-note`)

const busy = computed(() => props.loading || props.retrying)
const provinceItems = computed(() => [
  NONE,
  ...props.regions.map((region) => ({ title: region.name, value: region.name })),
])
const districts = computed(
  () => props.regions.find((region) => region.name === props.province)?.districts ?? [],
)
const districtItems = computed(() => [
  NONE,
  ...districts.value.map((name) => ({ title: name, value: name })),
])
const listDisabled = computed(() => busy.value || props.failed || props.disabled)
const districtDisabled = computed(
  () => listDisabled.value || props.province == null || districts.value.length === 0,
)
const describedBy = computed(() => (props.missingRegion != null ? noteId.value : undefined))
</script>

<template>
  <CompanyFormRow size="full">
    <template #name>
      <div :id="labelId" class="region-field__name text-body-2 font-weight-medium">소재 지역</div>
    </template>
    <v-row role="group" :aria-labelledby="labelId" class="region-field__pair" dense>
      <v-col cols="12" sm="6">
        <label
          :id="`${provinceId}-label`"
          :for="provinceId"
          class="d-block text-caption text-medium-emphasis mb-1"
        >
          시·도
        </label>
        <v-select
          :id="provinceId"
          :model-value="province"
          :items="provinceItems"
          variant="outlined"
          density="comfortable"
          hide-details
          :loading="busy"
          :disabled="listDisabled"
          :aria-describedby="describedBy"
          @update:model-value="emit('update:province', $event)"
        />
      </v-col>
      <v-col cols="12" sm="6">
        <label
          :id="`${districtId}-label`"
          :for="districtId"
          class="d-block text-caption text-medium-emphasis mb-1"
        >
          시·군·구
        </label>
        <v-select
          :id="districtId"
          :model-value="district"
          :items="districtItems"
          variant="outlined"
          density="comfortable"
          hide-details
          :loading="busy"
          :disabled="districtDisabled"
          :aria-describedby="describedBy"
          @update:model-value="emit('update:district', $event)"
        />
      </v-col>
    </v-row>
    <p v-if="missingRegion != null" :id="noteId" class="text-caption text-error mt-1 mb-0">
      저장된 지역({{ missingRegion }})은 지금 쓰는 지역 이름이 아닙니다. 다시 골라 주십시오
    </p>
    <div v-if="failed" class="d-flex align-center flex-wrap ga-2 mt-1">
      <p class="text-caption text-error mb-0">지역 목록을 불러오지 못했습니다</p>
      <v-btn
        variant="text"
        size="small"
        class="region-field__retry"
        :disabled="retrying"
        :loading="retrying"
        @click="emit('retry')"
      >
        <span>다시 시도</span>
        <v-icon :icon="RotateCw" size="16" class="region-field__retry-icon" aria-hidden="true" />
      </v-btn>
    </div>
    <p v-if="failed && savedRegion != null" class="text-caption mt-1 mb-0">
      저장된 지역: {{ savedRegion }}
    </p>
  </CompanyFormRow>
</template>

<style scoped>
/* 「다시 시도」: 회색 글자 오른쪽에 더 연한 새로 고침 아이콘 (FR-MYPAGE-01.36) */
.region-field__retry {
  padding-inline: 8px;
  color: var(--sub);
}
.region-field__retry-icon {
  margin-left: 4px;
  color: var(--mute);
}

@media (min-width: 600px) {
  /* 두 칸을 나란히, 한 칸 약 200 */
  .region-field__pair {
    max-width: 416px;
  }

  /* 칸 위 작은 이름(시·도, 높이 20 + 간격 4)만큼 내려 입력칸과 높이를 맞춘다 */
  .region-field__name {
    position: relative;
    top: 24px;
  }
}
</style>
