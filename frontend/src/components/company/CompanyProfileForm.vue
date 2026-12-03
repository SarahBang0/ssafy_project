<script setup>
// FR-USER-03.12 회사 프로필 4칸 폼 (회사명·사업자번호·소재 지역 두 칸·업종).
// 칸 글자는 처음 한 번 불러온 프로필로 채운다. 지역만 목록(regions)이 준비되는 때마다 불러온 region으로 두 칸을 다시 채운다
// (목록이 프로필보다 늦거나 「다시 시도」로 늦게 와도 같은 값). 다른 칸은 건드리지 않는다.
// 저장·검사·요청은 FR-USER-03.13 몫이라 없다. 03.13이 쓸 값은 defineExpose로 열어 둔다.
import { ref, watch } from 'vue'

import RegionField from '@/components/company/RegionField.vue'
import { formatBusinessNo, splitRegion } from '@/utils/companyProfileForm'

const props = defineProps({
  // 불러온 프로필 (6키 객체)
  profile: { type: Object, required: true },
  // 지역 목록 [{ name, districts }]와 불러오기 상태 (프로필과 따로 부른다)
  regions: { type: Array, default: () => [] },
  // 'loading' | 'ready' | 'error'
  regionsPhase: { type: String, default: 'loading' },
  regionsRetrying: { type: Boolean, default: false },
})

defineEmits(['retry-regions'])

const name = ref(props.profile.name ?? '')
const businessNo = ref(formatBusinessNo(props.profile.businessNo))
const industry = ref(props.profile.industry ?? '')

// 불러온 region 원래 값 (목록을 못 불러온 채 저장하면 이 값을 그대로 보낸다, 정한 것 25번)
const originalRegion = props.profile.region ?? null
const province = ref(null)
const district = ref(null)
// 목록에 없는 불러온 지역이면 그 글자 (시·도를 고르면 지운다, 정한 것 35번). 목록이 준비된 뒤에만 판정한다.
const missingRegion = ref(null)

watch(
  () => props.regionsPhase,
  (phase) => {
    if (phase !== 'ready') return
    const split = splitRegion(originalRegion, props.regions)
    province.value = split.province
    district.value = split.district
    missingRegion.value = split.missing ? originalRegion : null
  },
  { immediate: true },
)

function pickProvince(value) {
  province.value = value
  district.value = null
  missingRegion.value = null
}

defineExpose({ name, businessNo, industry, province, district, missingRegion, originalRegion })
</script>

<template>
  <v-card variant="outlined" class="pa-6">
    <!-- 폼 제출은 쓰지 않는다 (저장은 03.13이 버튼 클릭으로만 부른다) -->
    <form novalidate @submit.prevent>
      <div class="mb-6">
        <label for="company-name" class="d-block text-body-2 font-weight-medium mb-2">
          회사명 *
        </label>
        <v-text-field
          id="company-name"
          v-model="name"
          type="text"
          variant="outlined"
          density="comfortable"
          hide-details
          autocomplete="off"
        />
      </div>
      <div class="mb-6">
        <label for="company-business-no" class="d-block text-body-2 font-weight-medium mb-2">
          사업자번호 (선택)
        </label>
        <v-text-field
          id="company-business-no"
          v-model="businessNo"
          type="text"
          placeholder="000-00-00000"
          inputmode="numeric"
          variant="outlined"
          density="comfortable"
          hide-details
          autocomplete="off"
        />
      </div>
      <RegionField
        class="mb-6"
        id-base="company-region"
        :province="province"
        :district="district"
        :regions="regions"
        :loading="regionsPhase === 'loading'"
        :failed="regionsPhase === 'error'"
        :retrying="regionsRetrying"
        :missing-region="missingRegion"
        @update:province="pickProvince"
        @update:district="district = $event"
        @retry="$emit('retry-regions')"
      />
      <div>
        <label for="company-industry" class="d-block text-body-2 font-weight-medium mb-2">
          업종
        </label>
        <v-text-field
          id="company-industry"
          v-model="industry"
          type="text"
          placeholder="예: 소프트웨어 개발"
          variant="outlined"
          density="comfortable"
          hide-details
          autocomplete="off"
        />
      </div>
    </form>
  </v-card>
</template>
