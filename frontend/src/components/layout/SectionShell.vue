<script setup>
// 공고 · 입찰 관리 · 우리 회사 화면의 틀 (FR-MYPAGE-01.7, 확정 시안 B1 · C1 · E2, D-94 2절).
// 위에 묶음 머리띠(제목 · 한 줄 설명 · 오른쪽 찰떡), 아래 md 이상은 LNB(--lnb-width) + 본문, md 미만은 위쪽 탭 + 본문. 경로 줄은 없다.
// 디자인 시안 v2 페이지 띠 377:4128 · LNB 377:4136 (FR-MYPAGE-01.9): 띠는 연한 회색 + 왼쪽 위 청록 빛, 찰떡은 꾸밈 그림(alt 없음).
// 상세 화면(공고 · 사전규격 · 기관)은 라우트에 section이 없어 이 틀을 쓰지 않는다.
// FR-BID-02.26 (배포 검수 31 · 32 · 33): 띠 아래 아주 연한 청록 그림자, 띠 바로 아래는 흰빛이 녹아내려 밝고 그 아래로 배경 그림이 보인다,
// 찰떡은 CSS로 아주 살짝 숨쉰다(동작 줄이기면 멈춤).
import { computed, provide, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'

import bandMascot from '@/assets/chaltteok/band-420.jpg'
import NavLink from '@/components/layout/NavLink.vue'
import SideNav from '@/components/layout/SideNav.vue'
import { useAuthStore } from '@/stores/auth'
import { formatCollectedShort } from '@/utils/dateText'
import { companyDescription, companyMenuNames, showCompanyMembers } from '@/utils/memberMenu'
import { formatRole } from '@/utils/roleText'
import { SECTIONS, sectionItems } from '@/utils/sectionNav'
import { SECTION_COLLECTED_KEY } from '@/utils/sectionShell'

const props = defineProps({
  section: { type: String, required: true },
})

const route = useRoute()
const auth = useAuthStore()
const { mdAndUp } = useDisplay()

// 「우리 회사」 묶음은 개인 회원이면 제목 「내 조건」 · 첫 항목 「내 프로필」이다. 회원 종류를 받기 전(pending)에는
// 기업 이름으로 자리만 잡고 글자를 가린다 (FR-USER-07.11).
const isCompany = computed(() => props.section === 'company')
const companyNames = computed(() => companyMenuNames(auth))
const namePending = computed(() => isCompany.value && companyNames.value.pending)
const info = computed(() =>
  isCompany.value
    ? {
        ...SECTIONS.company,
        title: companyNames.value.title,
        description: companyDescription(auth, SECTIONS.company.description),
      }
    : SECTIONS[props.section],
)
const items = computed(() =>
  sectionItems(props.section, route.path, { companyMembers: showCompanyMembers(auth) }).map(
    (item) =>
      isCompany.value && item.key === 'profile'
        ? { ...item, label: companyNames.value.profile }
        : item,
  ),
)
const groups = computed(() =>
  items.value.map((item) => ({
    key: item.key,
    title: item.label,
    to: item.to,
    selected: item.active,
  })),
)

// 공고 · 입찰 관리 LNB 아래 기준 시각 상자 (디자이너 검수 12/08, FR-MYPAGE-01.11. 예전 「맞춤 조건 요약」 상자는 뺐다).
// 안쪽 화면이 응답의 collectedAt을 보내면(useSectionCollectedAt) 보인다. 묶음이 바뀌면 비운다. 960 미만은 목록 위 연한 글자 한 줄.
const COLLECTED_SECTIONS = ['bids', 'manage']
const showCollected = computed(() => COLLECTED_SECTIONS.includes(props.section))
const collectedAt = ref(null)
const collectedText = computed(() => formatCollectedShort(collectedAt.value))
watch(
  () => props.section,
  () => (collectedAt.value = null),
)
provide(SECTION_COLLECTED_KEY, (value) => {
  collectedAt.value = value
})
const COLLECT_NOTE = '나라장터 공공데이터를 2시간마다 수집하여 갱신합니다'
</script>

<template>
  <div class="section-shell">
    <div class="section-shell__band">
      <div class="section-shell__band-text">
        <p class="section-shell__title" :class="{ 'section-shell__name--pending': namePending }">
          {{ info.title }}
        </p>
        <p class="section-shell__desc" :class="{ 'section-shell__name--pending': namePending }">
          {{ info.description }}
        </p>
      </div>
      <img :src="bandMascot" alt="" class="section-shell__mascot" />
    </div>

    <!-- BUG-1787: slot은 하나만 두고 조상을 폭에 따라 나누지 않는다. 나누면 960을 넘나들 때 안쪽 화면이
         새로 만들어져 입력하던 내용이 지워진다. 메뉴 · 탭 · 기준 시각 한 줄만 폭에 따라 넣고 뺀다. -->
    <nav v-if="!mdAndUp" :aria-label="info.title" class="section-shell__tabs d-flex">
      <NavLink
        v-for="item in items"
        :key="item.key"
        :to="item.to"
        :current="item.active ? 'page' : false"
        class="section-shell__tab"
        :class="{
          'section-shell__tab--active': item.active,
          'section-shell__name--pending': namePending && item.key === 'profile',
        }"
      >
        {{ item.label }}
      </NavLink>
    </nav>
    <div :class="{ 'section-shell__body d-flex': mdAndUp }">
      <SideNav
        v-if="mdAndUp"
        :title="info.title"
        :groups="groups"
        class="flex-0-0"
        :class="{ 'section-shell__nav--pending': namePending }"
      >
        <!-- 마이페이지 LNB 아래 내 이름 · 역할 · 회사 (시안 v2 E1, FR-USER-03.16) -->
        <template v-if="section === 'mypage' && auth.member" #footer>
          <div class="section-shell__box" data-testid="section-me">
            <p class="section-shell__box-title">
              {{ auth.member.name }} · {{ formatRole(auth.member.role, auth.memberType) }}
            </p>
            <p class="ui-sub">{{ auth.member.companyName }}</p>
          </div>
        </template>
        <!-- 우리 회사 LNB 아래 회사 이름 · 회사 화면 바로가기 (시안 v2 E4, FR-USER-03.16) -->
        <template v-else-if="section === 'company' && auth.member?.companyName" #footer>
          <div class="section-shell__box" data-testid="section-company">
            <p class="section-shell__box-title">{{ auth.member.companyName }}</p>
            <p v-if="auth.member.role !== 'OWNER'" class="ui-sub">대표만 고칠 수 있습니다</p>
            <router-link
              v-if="auth.member.companyId"
              :to="`/companies/${auth.member.companyId}`"
              class="ui-link ui-sub d-inline-block mt-1"
            >
              회사 화면에서 보기 ›
            </router-link>
          </div>
        </template>
        <template v-else-if="showCollected && collectedText" #footer>
          <div class="section-shell__box" data-testid="section-collected">
            <p class="section-shell__box-title ui-num">기준 시각 {{ collectedText }}</p>
            <!-- FR-MATCH-02.7 R2: 상자에서는 「갱신합니다」를 따로 한 줄로 끊고, 「2시간마다 수집하여」는 가운데서 끊기지 않게 묶는다 (폭과 상관없이 같은 자리에서 끊김) -->
            <p class="section-shell__note" data-testid="section-collected-note">
              나라장터 공공데이터를
              <span class="section-shell__note-nowrap">2시간마다 수집하여</span>{{ ' '
              }}<span class="section-shell__note-end">갱신합니다</span>
            </p>
          </div>
        </template>
      </SideNav>
      <div
        class="section-shell__main"
        :class="{ 'section-shell__main--stacked': !mdAndUp }"
        :data-testid="mdAndUp ? undefined : 'section-main-stacked'"
      >
        <p
          v-if="!mdAndUp && showCollected && collectedText"
          class="section-shell__collected-line"
          data-testid="section-collected"
        >
          <span class="ui-num">기준 시각 {{ collectedText }}</span> · {{ COLLECT_NOTE }}
        </p>
        <slot />
      </div>
    </div>
  </div>
</template>

<style scoped>
.section-shell__band {
  position: relative;
  display: flex;
  align-items: center;
  z-index: 1;
  min-height: var(--band-h);
  padding: 20px var(--page-pad);
  overflow: hidden;
  box-shadow: var(--shadow-band);
  background:
    radial-gradient(
      60% 160% at 0% 0%,
      var(--band-glow) 0%,
      var(--band-glow-mid) 60%,
      var(--band-glow-end) 100%
    ),
    var(--band-bg);
}

.section-shell__band-text {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.section-shell__title {
  font-size: var(--fs-band-title);
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
}

.section-shell__desc {
  margin-top: 5px;
  font-size: var(--fs-body);
  line-height: 1.5;
  color: var(--sub);
}

/* 찰떡: 1920 시안 기준 본문 오른쪽 끝에서 47 밖, 띠 위로 26 넘침 (흰 테두리는 곱하기 섞기로 지운다) */
.section-shell__mascot {
  position: absolute;
  top: calc(var(--band-mascot) * -0.123);
  right: calc(var(--page-pad) - var(--band-mascot) * 0.224);
  width: var(--band-mascot);
  height: var(--band-mascot);
  mix-blend-mode: multiply;
  pointer-events: none;
  /* 숨쉬기: 아래 가운데를 기준으로 98% ↔ 102%, 4초에 한 번 */
  transform-origin: 50% 100%;
  animation: section-shell-breathe 4s ease-in-out infinite;
}

@keyframes section-shell-breathe {
  0%,
  100% {
    transform: scale(0.98);
  }

  50% {
    transform: scale(1.02);
  }
}

@media (prefers-reduced-motion: reduce) {
  .section-shell__mascot {
    animation: none;
  }
}

/* 띠 바로 아래는 흰빛(--band-fade)이 240px에 걸쳐 녹아 사라져 띠 경계가 끊겨 보이지 않고, 그 아래로 배경 그림(SiteBackdrop)이 보인다 */
.section-shell__body,
.section-shell__main--stacked {
  background: linear-gradient(to bottom, var(--band-fade), transparent 240px) no-repeat;
}

.section-shell__body {
  gap: var(--lnb-gap);
  padding: var(--section-top) var(--page-pad) 64px;
}

.section-shell__main {
  flex: 1 1 0;
  min-width: 0;
}

.section-shell__main--stacked {
  padding: 24px var(--page-pad) 48px;
}

.section-shell__box {
  margin-top: 17px;
  padding: 17px;
  font-size: var(--fs-meta);
  line-height: 1.8;
  color: var(--sub);
  background: var(--white);
  border: 1px solid var(--line);
}

.section-shell__note-nowrap {
  white-space: nowrap;
}

.section-shell__note-end {
  display: block;
}

.section-shell__box-title {
  margin-bottom: 6px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
}

.section-shell__collected-line {
  margin-bottom: 12px;
  font-size: var(--fs-meta);
  line-height: 1.5;
  color: var(--mute);
}

.section-shell__tabs {
  gap: 4px;
  /* FR-NOTI-02.12: 회색 선은 안쪽 그림자로 그린다 (아래 1px 자리). 가로 넘김 칸의 border는 청록 선이 덮지 못한다 */
  padding: 0 var(--page-pad) 1px;
  overflow-x: auto;
  background: var(--white);
  box-shadow: inset 0 -1px 0 var(--line);
}

.section-shell__tab {
  position: relative;
  flex: 0 0 auto;
  padding: 12px 10px;
  font-size: var(--fs-tab);
  color: var(--mute);
  text-decoration: none;
}

.section-shell__tab--active {
  font-weight: 700;
  color: var(--ink);
}

/* FR-NOTI-02.12: 지금 화면 탭의 선은 밑줄 탭(UiTabs)과 같은 모양이고 회색 선을 덮는다 */
.section-shell__tab--active::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: -1px;
  left: 0;
  height: 3px;
  border-radius: 999px;
  background: var(--accent-strong);
  pointer-events: none;
}

/* 좁은 화면: 찰떡을 빼고 글만 (360에서 글과 겹치지 않게) */
@media (max-width: 959.98px) {
  .section-shell__mascot {
    display: none;
  }
}

/* 360px: 띠의 연한 설명 글은 뺀다 (PC는 그대로, 디자이너 검수 FR-MYPAGE-01.11) */
@media (max-width: 599.98px) {
  .section-shell__desc {
    display: none;
  }
}
/* FR-USER-07.11 회원 종류를 받기 전: 「우리 회사」 · 「회사 프로필」 자리만 잡고 글자는 가린다 */
.section-shell__name--pending,
.section-shell__nav--pending :deep(.side-nav__head),
.section-shell__nav--pending :deep(.side-nav__head + .side-nav__group .side-nav__group-title) {
  visibility: hidden;
}
</style>
