<script setup>
// 회사 프로필 보기 (FR-USER-03.15, 확정 시안 E2 277:9901).
// 서버 GET /companies/me에 있는 값만 보인다: 회사명 머리, 기본 정보(사업자등록번호 · 업종 · 기업 규모 · 소재지),
// 면허 · 인증(보유 면허 칩 · 직접생산확인 · 품목). 빈 값은 「없음」이다.
// 로고 · 설립 연도 · 직원 수 · 홈페이지 · 실적 · 구성원 · 팔로워는 서버 값이 없어 그리지 않는다 (USER.md 03.15 범위 밖).
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import { formatBusinessNo } from '@/utils/companyProfileForm'

const props = defineProps({
  // getProfile 응답 (id · name · businessNo · region · industry · licenses · scale · directProduction · directProductionItems)
  profile: { type: Object, required: true },
})

// 이름은 CompanyExtraFields 선택지와 같다
const SCALE_LABELS = { SMALL: '소기업', SME: '중소기업', MIDDLE: '중견기업', LARGE: '대기업' }
const NONE = '없음'

const text = (value) => (typeof value === 'string' && value.trim() !== '' ? value : NONE)

const basicRows = computed(() => [
  { label: '사업자등록번호', value: text(formatBusinessNo(props.profile.businessNo)) },
  { label: '업종', value: text(props.profile.industry) },
  { label: '기업 규모', value: SCALE_LABELS[props.profile.scale] ?? NONE },
  { label: '소재지', value: text(props.profile.region) },
])

const licenses = computed(() =>
  (props.profile.licenses ?? []).map((item) => item.name ?? item.code),
)

const productionText = computed(() => {
  if (props.profile.directProduction === true) return '있음'
  if (props.profile.directProduction === false) return NONE
  return '모름'
})
</script>

<template>
  <section class="company-view">
    <h2 class="company-view__name">{{ text(profile.name) }}</h2>

    <h3 class="company-view__heading">기본 정보</h3>
    <dl class="company-view__table" data-testid="company-basic">
      <div v-for="row in basicRows" :key="row.label" class="company-view__row">
        <dt>{{ row.label }}</dt>
        <dd>{{ row.value }}</dd>
      </div>
    </dl>

    <h3 class="company-view__heading">면허 · 인증</h3>
    <dl class="company-view__table" data-testid="company-licenses">
      <div class="company-view__row">
        <dt>보유 면허</dt>
        <dd>
          <span v-if="licenses.length" class="d-flex flex-wrap ga-1">
            <UiChip v-for="name in licenses" :key="name" tone="line">{{ name }}</UiChip>
          </span>
          <template v-else>{{ NONE }}</template>
        </dd>
      </div>
      <div class="company-view__row">
        <dt>직접생산확인</dt>
        <dd>{{ productionText }}</dd>
      </div>
      <div class="company-view__row">
        <dt>품목</dt>
        <dd>{{ text(profile.directProductionItems) }}</dd>
      </div>
    </dl>
  </section>
</template>

<style scoped>
.company-view__name {
  font-size: 1.25rem;
  font-weight: 700;
  color: var(--ink);
  padding-bottom: 16px;
  border-bottom: 2px solid var(--ink);
}

.company-view__heading {
  margin-top: 24px;
  margin-bottom: 8px;
  font-size: 1rem;
  font-weight: 700;
  color: var(--ink);
}

.company-view__table {
  border-top: 1px solid var(--border);
}

.company-view__row {
  display: grid;
  grid-template-columns: 140px 1fr;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
  font-size: 0.875rem;
}

.company-view__row dt {
  color: var(--sub);
}

.company-view__row dd {
  color: var(--ink);
  word-break: break-all;
}

@media (max-width: 599px) {
  .company-view__row {
    grid-template-columns: 1fr;
    gap: 4px;
  }
}
</style>
