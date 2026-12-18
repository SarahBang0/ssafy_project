<script setup>
// 회사 프로필 보기 (FR-USER-03.15, 확정 시안 E2 277:9901).
// 서버 GET /companies/me에 있는 값만 보인다: 회사명 머리, 기본 정보(사업자등록번호 · 업종 · 기업 규모 · 소재지),
// 면허 · 인증(보유 면허 칩 · 직접생산확인 · 품목). 빈 값은 「없음」이다.
// 로고 · 설립 연도 · 직원 수 · 홈페이지 · 실적 · 구성원 · 팔로워는 서버 값이 없어 그리지 않는다 (USER.md 03.15 범위 밖).
import { computed } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import { useAuthStore } from '@/stores/auth'
import { formatBusinessNo } from '@/utils/companyProfileForm'
import { companyMenuNames, isPersonalMenu } from '@/utils/memberMenu'
import { Check } from '@lucide/vue'

const props = defineProps({
  // getProfile 응답 (id · name · businessNo · region · industry · licenses · scale · directProduction · directProductionItems)
  profile: { type: Object, required: true },
})

// 이름은 CompanyExtraFields 선택지와 같다
const SCALE_LABELS = { SMALL: '소기업', SME: '중소기업', MIDDLE: '중견기업', LARGE: '대기업' }
const NONE = '없음'

const text = (value) => (typeof value === 'string' && value.trim() !== '' ? value : NONE)

// FR-REVIEW-04.7 (D-106) 개인 회원에게도 사업자등록번호 줄을 보인다. 회원 종류를 받기 전(FR-USER-07.17)에는 줄 자리만 잡고 가린다.
const auth = useAuthStore()
const pending = computed(() => companyMenuNames(auth).pending)

// FR-USER-07.26 개인 회원은 기업 규모 줄이 없다
const personal = computed(() => isPersonalMenu(auth))

const basicRows = computed(() =>
  [
    {
      label: '사업자등록번호',
      value: text(formatBusinessNo(props.profile.businessNo)),
      pending: pending.value,
    },
    { label: '업종', value: text(props.profile.industry) },
    // BUG-1569: 받기 전에는 사업자등록번호 줄처럼 자리만 잡고 가린다 (개인 회원 새로고침 때 잠깐 보였다 사라지지 않게)
    {
      label: '기업 규모',
      value: SCALE_LABELS[props.profile.scale] ?? NONE,
      hidden: personal.value,
      pending: pending.value,
    },
    { label: '소재지', value: text(props.profile.region) },
  ].filter((row) => !row.hidden),
)

const licenses = computed(() =>
  (props.profile.licenses ?? []).map((item) => item.name ?? item.code),
)

// 이름 카드 둘째 줄: 업종 · 소재지 (있는 것만)
const subLine = computed(() =>
  [props.profile.industry, props.profile.region]
    .filter((v) => typeof v === 'string' && v.trim() !== '')
    .join(' · '),
)

const productionText = computed(() => {
  if (props.profile.directProduction === true) return '있음'
  if (props.profile.directProduction === false) return NONE
  return '모름'
})
</script>

<!-- 디자인 시안 v2 E2 377:7993 (FR-USER-03.16): 이름 카드 · 기본 정보 칸(3열 카드) · 면허 · 인증 칸. 줄은 dt · dd 그대로 -->
<template>
  <section class="company-view">
    <div class="company-view__head ui-card">
      <h2 class="company-view__name">{{ text(profile.name) }}</h2>
      <p v-if="subLine" class="company-view__sub">{{ subLine }}</p>
    </div>

    <h3 class="company-view__heading">기본 정보</h3>
    <dl class="company-view__table" data-testid="company-basic">
      <div
        v-for="row in basicRows"
        :key="row.label"
        class="company-view__row"
        :class="{ 'company-view__row--pending': row.pending }"
      >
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
            <UiChip v-for="name in licenses" :key="name" tone="ok">
              <v-icon :icon="Check" size="16" aria-hidden="true" />
              {{ name }}
            </UiChip>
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
.company-view__head {
  padding: 26px 24px;
}

.company-view__name {
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
  overflow-wrap: anywhere;
}

.company-view__sub {
  margin-top: 4px;
  font-size: var(--fs-meta);
  color: var(--sub);
}

.company-view__heading {
  margin-top: 32px;
  margin-bottom: 12px;
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
}

/* 칸: 카드 안 3열, 칸 사이 선 (UiStatGrid와 같은 모양) */
.company-view__table {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  overflow: hidden;
  background: var(--white);
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-card);
}

.company-view__row {
  min-width: 0;
  padding: 18px 20px;
  border-right: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}

.company-view__row:nth-child(3n) {
  border-right: 0;
}

.company-view__row dt {
  font-size: var(--fs-meta);
  color: var(--sub);
}

.company-view__row dd {
  margin-top: 4px;
  font-size: var(--fs-body);
  font-weight: 500;
  color: var(--ink);
  overflow-wrap: anywhere;
}

.company-view__row--pending dt,
.company-view__row--pending dd {
  visibility: hidden;
}

@media (max-width: 959.98px) {
  .company-view__table {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .company-view__row:nth-child(3n) {
    border-right: 1px solid var(--line);
  }

  .company-view__row:nth-child(2n) {
    border-right: 0;
  }
}

@media (max-width: 599.98px) {
  .company-view__table {
    grid-template-columns: minmax(0, 1fr);
  }

  .company-view__row {
    border-right: 0 !important;
  }
}
</style>
