<script setup>
// FR-PRESPEC-02 「준비할 것 미리보기」 (와이어프레임 B4). 저장본이 있으면 바로 보이고, 없으면 만들기(로그인)를 누른다.
// FR-PLAN-06.6 (시안 v2 377:5148): 로그인했고 찜했으면 모든 줄 맨 왼쪽에 체크 칸, 제목 줄 오른쪽에 「고른 항목 체크리스트에 담기」.
// 360(600 미만)에서는 버튼을 목록 아래 전체 폭으로 둔다. 분류 박스로 걸러도 고른 것은 남는다. 담는 글은 [근거 n]을 뺀 본문이다.
// 찜하지 않았으면 체크 칸 · 버튼 대신 「찜하면 체크리스트에 담을 수 있습니다」, 비로그인은 아무것도 더하지 않는다.
// 담다가 404(찜이 풀림)면 unwatched를 올려 상세가 다시 불러오게 한다. (전에는 FR-PLAN-06이 정해지지 않아 2차에서 숨겼다, #921)
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getPreSpecChecklist, makePreSpecChecklist } from '@/api/preSpecs'
import { addPreSpecChecklist } from '@/api/watches'
import ChecklistPickButton from '@/components/checklist/ChecklistPickButton.vue'
import ChecklistPickStatus from '@/components/checklist/ChecklistPickStatus.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiSpinner from '@/components/ui/UiSpinner.vue'
import { useChecklistPick } from '@/composables/useChecklistPick'
import { useAuthStore } from '@/stores/auth'
import { pollQuestion } from '@/utils/aiPolling'
import { PICK_WATCH_NEEDED_MESSAGE } from '@/utils/checklistPick'
import { formatExactTime } from '@/utils/dateText'
import { Briefcase, ChevronDown, ChevronUp, ClipboardList, FileText, Users } from '@lucide/vue'

const CITE = /\s*\[근거\s*([\d,\s]+)\]/g

const props = defineProps({
  preSpecNo: { type: String, required: true },
  // FR-PLAN-06.6 이 사전규격을 찜했는가 (상세의 하트와 같은 값, 누르면 바로 바뀐다)
  watched: { type: Boolean, default: false },
})
const emit = defineEmits(['unwatched'])

const auth = useAuthStore()
// FR-PRESPEC-02.12: 960 이상은 분류 박스 + 한 표, 960 미만은 묶음 목록 그대로
// FR-PLAN-06.6: 600 미만(360)은 담기 버튼을 목록 아래 전체 폭으로
const { mdAndUp, xs } = useDisplay()
const route = useRoute()
const router = useRouter()

const phase = ref('loading') // 'loading' | 'ready' | 'error'
const checklist = ref(null)
const making = ref(false)
const makeError = ref('')
// 읽을 수 있는 규격서가 없으면 서버가 저장하지 않고 질문 결과로만 알려 준다 (정한 것 7번)
const docNotice = ref('')
let generation = 0

async function load() {
  const current = ++generation
  phase.value = 'loading'
  making.value = false
  makeError.value = ''
  docNotice.value = ''
  try {
    const body = await getPreSpecChecklist(props.preSpecNo)
    if (current !== generation) return
    checklist.value = body.checklist
    phase.value = 'ready'
  } catch {
    if (current === generation) phase.value = 'error'
  }
}
watch(() => props.preSpecNo, load, { immediate: true })
onBeforeUnmount(() => {
  generation += 1
})

function requireLogin() {
  if (auth.isLoggedIn) return false
  router.push({ path: '/login', query: { redirect: route.fullPath } })
  return true
}

async function make() {
  if (making.value || requireLogin()) return
  const current = generation
  const isActive = () => current === generation
  making.value = true
  makeError.value = ''
  docNotice.value = ''
  try {
    let body = await makePreSpecChecklist(props.preSpecNo)
    let notice = ''
    if (body.questionId) {
      const answer = await pollQuestion(body.questionId, { isActive })
      if (!answer) return
      if (answer.status === 'FAILED') throw new Error('failed')
      notice = answer.docNotice ?? ''
      // docNotice가 있으면 저장본이 없으므로 다시 읽지 않는다
      body = notice ? { checklist: null } : await getPreSpecChecklist(props.preSpecNo)
    }
    if (!isActive()) return
    checklist.value = body.checklist
    if (notice) docNotice.value = notice
    else if (!body.checklist) makeError.value = '만들지 못했습니다. 잠시 후 다시 시도하십시오'
  } catch (error) {
    if (!isActive()) return
    makeError.value =
      error?.code === 'AI_QUESTION_IN_PROGRESS'
        ? '다른 AI 질문에 답하는 중입니다. 끝난 뒤 다시 눌러 주십시오'
        : '만들지 못했습니다. 잠시 후 다시 시도하십시오'
  }
  making.value = false
}

const citations = computed(
  () => new Map((checklist.value?.citations ?? []).map((cite) => [cite.n, cite])),
)

// FR-PRESPEC-02.11: 근거 하나의 전체 글 (PDF 「파일 12쪽」 · HWP 「파일 > 목차 제목」, AI 서버 source_label과 같은 모양)
const PAGE = /^(p\.\s*\d+|\d+\s*쪽)$/
const fullSource = (cite) => {
  if (!cite.location) return cite.title ?? ''
  if (!cite.title) return cite.location
  return `${cite.title}${PAGE.test(cite.location) ? ' ' : ' > '}${cite.location}`
}
// 짧은 근거: 첫 근거의 쪽 · 목차에서 마지막 「 > 」 뒤 (없으면 문서 이름)
const shortSource = (cite) =>
  cite.location ? cite.location.split(' > ').at(-1).trim() : (cite.title ?? '')

// 「무엇 — 어떻게」: 첫 「 — 」 앞은 무엇, 뒤는 어떻게. 없으면 한 문장 그대로
const DASH = ' — '
function splitItem(text) {
  const at = text.indexOf(DASH)
  if (at <= 0) return { what: '', how: '', sentence: text }
  return { what: text.slice(0, at).trim(), how: text.slice(at + DASH.length).trim(), sentence: '' }
}

// 항목 글자의 「[근거 1]」을 떼어 근거로 보인다
function toRow(sectionName, raw, index) {
  const numbers = [...raw.matchAll(CITE)].flatMap((match) => match[1].split(',').map(Number))
  const cites = [...new Set(numbers)].map((n) => citations.value.get(n)).filter(Boolean)
  const full = [...new Set(cites.map(fullSource).filter(Boolean))]
  const short = cites.length ? shortSource(cites[0]) : ''
  const text = raw.replace(CITE, ' ').replace(/\s+/g, ' ').trim()
  return {
    key: `${sectionName}-${index}`,
    text, // 담는 글 ([근거 n]을 뺀 본문)
    ...splitItem(text),
    short: short || '-',
    full,
    canOpen: full.length > 1 || (full.length === 1 && full[0] !== short),
  }
}

// FR-PRESPEC-02.11: 응답의 묶음(제출 서류 · 투입 인력 · 수행 실적)별 줄. 처음에는 항목이 있는 첫 묶음만 펼친다
const groups = computed(() =>
  (checklist.value?.sections ?? []).map((section, index) => ({
    key: `${index}-${section.name}`,
    name: section.name,
    rows: section.items.map((raw, i) => toRow(section.name, raw, i)),
  })),
)
const openGroups = ref(new Set())
watch(
  groups,
  (list) => {
    const first = list.find((group) => group.rows.length > 0) ?? list[0]
    openGroups.value = new Set(first ? [first.key] : [])
  },
  { immediate: true },
)
function toggleGroup(key) {
  const next = new Set(openGroups.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  openGroups.value = next
}
// FR-PRESPEC-02.12 (960 이상): 분류 박스. 박스를 누르면 그 분류만 거르고, 다시 누르면 모두 보인다
const GROUP_ICONS = {
  '제출 서류': FileText,
  '투입 인력': Users,
  '수행 실적': Briefcase,
}
const groupIcon = (name) => GROUP_ICONS[name] ?? ClipboardList
const pickedGroup = ref('')
watch(groups, () => {
  pickedGroup.value = ''
})
function pickGroup(key) {
  pickedGroup.value = pickedGroup.value === key ? '' : key
}
// FR-PRESPEC-02.13: 표는 분류마다 묶음(머리줄 + 줄). 0개 분류는 표에 머리줄을 두지 않는다
const tableGroups = computed(() =>
  groups.value.filter(
    (group) => group.rows.length > 0 && (!pickedGroup.value || group.key === pickedGroup.value),
  ),
)
const wideColumns = computed(() => (canPick.value ? 3 : 2))
const openSources = ref(new Set())
function toggleSource(key) {
  const next = new Set(openSources.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  openSources.value = next
}
// FR-PLAN-06.6 담기. 고르기 상태는 06.5와 같은 useChecklistPick
const pick = reactive(useChecklistPick((titles) => addPreSpecChecklist(props.preSpecNo, titles)))
const canPick = computed(() => auth.isLoggedIn && props.watched && !pick.watchLost)
const needWatch = computed(() => auth.isLoggedIn && !canPick.value)
watch([() => props.preSpecNo, () => props.watched, () => auth.isLoggedIn, checklist], () =>
  pick.reset(),
)
watch(
  () => pick.watchLost,
  (lost) => {
    if (lost) emit('unwatched')
  },
)

// 기준 시각은 만든 시각 (정한 것 6·11번)
const madeAtText = computed(() => formatExactTime(checklist.value?.madeAt))
</script>

<template>
  <section class="prep mt-8" aria-label="준비할 것 미리보기">
    <div class="d-flex flex-wrap align-center ga-2 mb-3">
      <!-- FR-PRESPEC-02.12: AI 배지는 제목 앞, 청록 바탕 흰 글자 -->
      <span class="prep__ai" data-testid="prep-ai-badge">AI</span>
      <h2 class="prep__title">준비할 것 미리보기</h2>
      <span class="text-caption ui-sub">사전규격서 기준 · 근거 쪽수를 확인하십시오</span>
      <template v-if="phase === 'ready' && checklist && !xs">
        <ChecklistPickButton
          v-if="canPick"
          :count="pick.count"
          :sending="pick.sending"
          class="ml-auto"
          @pick="pick.submit()"
        />
        <p
          v-else-if="needWatch"
          class="prep__watch-note ml-auto"
          data-testid="checklist-watch-note"
        >
          {{ PICK_WATCH_NEEDED_MESSAGE }}
        </p>
      </template>
    </div>

    <p v-if="phase === 'loading'" role="status" class="ui-sub">불러오는 중입니다</p>

    <div v-else-if="phase === 'error'" class="prep__empty">
      <p class="mb-3">준비할 것을 불러오지 못했습니다</p>
      <UiButton small @click="load">다시 시도</UiButton>
    </div>

    <div v-else-if="!checklist" class="prep__empty">
      <!-- FR-PRESPEC-01.11: 청록 막대 대신 도는 아이콘 + 굵은 한 줄 + 작은 한 줄 (가운데) -->
      <div v-if="making" class="prep__reading" role="status">
        <UiSpinner :size="36" />
        <p class="prep__reading-title">AI가 사전규격서를 읽고 있습니다</p>
        <p class="prep__reading-sub">보통 20~40초 걸립니다 · 다른 화면으로 가도 계속 읽습니다</p>
      </div>
      <template v-else>
        <!-- 만들기 실패는 결과처럼 보이지 않게 실패 안내 + 「다시 시도」다 (#965) -->
        <template v-if="makeError">
          <p role="alert" class="ui-danger mb-3">{{ makeError }}</p>
          <UiButton class="prep__make" @click="make">다시 시도</UiButton>
        </template>
        <template v-else>
          <p class="mb-3">아직 정리한 내용이 없습니다</p>
          <UiButton variant="primary" class="prep__make" @click="make">준비할 것 만들기</UiButton>
          <p v-if="docNotice" role="status" class="prep__doc-notice ui-sub mt-3">
            {{ docNotice }}
          </p>
        </template>
      </template>
    </div>

    <template v-else-if="mdAndUp">
      <!-- FR-PRESPEC-02.12: 960 이상은 분류 박스 3개 + 구분 · 준비할 것 · 근거 표 (체크 칸 없음) -->
      <div class="prep__boxes" role="group" aria-label="분류로 거르기">
        <button
          v-for="group in groups"
          :key="group.key"
          type="button"
          class="prep__box"
          :class="{ 'prep__box--picked': pickedGroup === group.key }"
          :aria-pressed="pickedGroup === group.key"
          @click="pickGroup(group.key)"
        >
          <span class="prep__box-name">{{ group.name }}</span>
          <strong class="prep__box-count">{{ group.rows.length }}개</strong>
          <v-icon
            :icon="groupIcon(group.name)"
            size="20"
            class="prep__box-icon"
            aria-hidden="true"
          />
        </button>
      </div>
      <p v-if="tableGroups.length === 0" class="prep__none prep__none--wide ui-sub">
        찾은 항목이 없습니다
      </p>
      <table v-else class="prep__table prep__table--wide" role="table" aria-label="준비할 것">
        <colgroup>
          <col v-if="canPick" class="prep__col-pick" />
          <col />
          <col class="prep__col-source" />
        </colgroup>
        <thead role="rowgroup">
          <tr role="row">
            <th v-if="canPick" scope="col" role="columnheader" class="prep__pick">
              <span class="d-sr-only">고르기</span>
            </th>
            <th scope="col" role="columnheader">준비할 것</th>
            <th scope="col" role="columnheader" class="prep__source-head">근거</th>
          </tr>
        </thead>
        <tbody
          v-for="group in tableGroups"
          :key="group.key"
          role="rowgroup"
          class="prep__group-body"
          data-testid="prep-group-body"
        >
          <tr role="row" class="prep__group-row">
            <th scope="rowgroup" role="rowheader" :colspan="wideColumns" class="prep__group-title">
              <v-icon
                :icon="groupIcon(group.name)"
                size="20"
                class="prep__group-icon"
                aria-hidden="true"
              />
              <span class="prep__group-name">{{ group.name }}</span>
              <span class="prep__group-count">{{ group.rows.length }}개</span>
            </th>
          </tr>
          <tr v-for="row in group.rows" :key="row.key" role="row" class="prep__row">
            <td v-if="canPick" role="cell" class="prep__pick">
              <input
                type="checkbox"
                class="prep__check"
                :checked="pick.isPicked(row.key)"
                :disabled="!pick.canPick(row.key)"
                :aria-label="`${row.text} 고르기`"
                @change="pick.toggle(row.key, row.text)"
              />
            </td>
            <th scope="row" role="rowheader" class="prep__item">
              <template v-if="row.what">
                <span class="prep__what">{{ row.what }}</span>
                <span class="prep__how"> — {{ row.how }}</span>
              </template>
              <span v-else class="prep__sentence">{{ row.sentence }}</span>
            </th>
            <td role="cell" class="prep__source">
              <button
                v-if="row.canOpen"
                type="button"
                class="prep__source-toggle"
                :aria-expanded="openSources.has(row.key)"
                @click="toggleSource(row.key)"
              >
                {{ row.short }}
              </button>
              <span v-else>{{ row.short }}</span>
              <ul v-if="openSources.has(row.key)" class="prep__source-full">
                <li v-for="text in row.full" :key="text">{{ text }}</li>
              </ul>
            </td>
          </tr>
        </tbody>
      </table>
    </template>

    <template v-else>
      <!-- FR-PRESPEC-02.11: 묶음마다 개수와 펴고 접기, 960 이상은 무엇 · 어떻게 · 근거 세 칸 -->
      <div v-for="group in groups" :key="group.key" class="prep__group">
        <h3 class="prep__group-head">
          <button
            type="button"
            class="prep__group-toggle"
            :aria-expanded="openGroups.has(group.key)"
            :aria-controls="`prep-group-${group.key}`"
            @click="toggleGroup(group.key)"
          >
            <span class="prep__group-name">{{ group.name }}</span>
            <span class="prep__group-count">{{ group.rows.length }}개</span>
            <v-icon
              :icon="openGroups.has(group.key) ? ChevronUp : ChevronDown"
              size="20"
              class="ml-auto"
              aria-hidden="true"
            />
          </button>
        </h3>
        <div v-show="openGroups.has(group.key)" :id="`prep-group-${group.key}`">
          <p v-if="group.rows.length === 0" class="prep__none ui-sub">찾은 항목이 없습니다</p>
          <table v-else class="prep__table" role="table" :aria-label="group.name">
            <colgroup>
              <col v-if="canPick" class="prep__col-pick" />
              <col class="prep__col-what" />
              <col />
              <col class="prep__col-source" />
            </colgroup>
            <thead role="rowgroup">
              <tr role="row">
                <th v-if="canPick" scope="col" role="columnheader" class="prep__pick">
                  <span class="d-sr-only">고르기</span>
                </th>
                <th scope="col" role="columnheader">무엇</th>
                <th scope="col" role="columnheader">어떻게</th>
                <th scope="col" role="columnheader" class="prep__source-head">근거</th>
              </tr>
            </thead>
            <tbody role="rowgroup">
              <tr
                v-for="row in group.rows"
                :key="row.key"
                role="row"
                class="prep__row"
                :class="{ 'prep__row--pick': canPick }"
              >
                <td v-if="canPick" role="cell" class="prep__pick">
                  <input
                    type="checkbox"
                    class="prep__check"
                    :checked="pick.isPicked(row.key)"
                    :disabled="!pick.canPick(row.key)"
                    :aria-label="`${row.text} 고르기`"
                    @change="pick.toggle(row.key, row.text)"
                  />
                </td>
                <template v-if="row.what">
                  <th scope="row" role="rowheader" class="prep__what">{{ row.what }}</th>
                  <td role="cell" class="prep__how">{{ row.how }}</td>
                </template>
                <td v-else role="cell" colspan="2" class="prep__sentence">{{ row.sentence }}</td>
                <td role="cell" class="prep__source">
                  <button
                    v-if="row.canOpen"
                    type="button"
                    class="prep__source-toggle"
                    :aria-expanded="openSources.has(row.key)"
                    @click="toggleSource(row.key)"
                  >
                    {{ row.short }}
                  </button>
                  <span v-else>{{ row.short }}</span>
                  <ul v-if="openSources.has(row.key)" class="prep__source-full">
                    <li v-for="text in row.full" :key="text">{{ text }}</li>
                  </ul>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </template>

    <template v-if="phase === 'ready' && checklist">
      <template v-if="xs">
        <ChecklistPickButton
          v-if="canPick"
          :count="pick.count"
          :sending="pick.sending"
          block
          class="mt-4"
          @pick="pick.submit()"
        />
        <p v-else-if="needWatch" class="prep__watch-note mt-4" data-testid="checklist-watch-note">
          {{ PICK_WATCH_NEEDED_MESSAGE }}
        </p>
      </template>
      <ChecklistPickStatus v-if="canPick" :pick="pick" />
      <p v-if="madeAtText" class="prep__made text-caption ui-sub mt-2">
        {{ madeAtText }}에 만든 내용입니다
      </p>
      <p v-if="checklist.notice" class="text-caption ui-sub mt-2">{{ checklist.notice }}</p>
      <p class="text-caption ui-sub mt-2">AI가 찾은 내용입니다 · 규격서 원문을 확인해 주십시오</p>
    </template>
  </section>
</template>

<style scoped>
/* FR-BID-01.38 P1: 준비할 것 미리보기는 AI 상자: 연한 청록 바탕 · 테두리 없음 · 연한 청록 그림자, 모서리 6
   FR-PRESPEC-01.9 1번: 이 구역 12~16px 글자 +2px (공고 상세 FR-BID-03.22와 같은 규칙). 구역 제목 18 이상 · 여백은 그대로.
   글자 크기를 따로 정하지 않은 글(불러오는 중 · 만들기 안내)도 16 → 18 */
.prep {
  padding: 20px 24px;
  font-size: calc(var(--fs-body) + 2px);
  border-radius: var(--radius-md);
  background: var(--teal-50);
  box-shadow: var(--shadow-ai);
}

.prep__title {
  font-size: 1.125rem;
}

.prep__ai {
  padding: 1px 8px;
  border-radius: var(--radius-sm);
  background: var(--accent-strong);
  color: var(--white);
  font-size: calc(var(--fs-chip) + 2px);
  font-weight: 700;
  line-height: 1.6;
}

/* Vuetify .text-caption(12px !important)을 이 구역에서만 14로 */
.prep .text-caption {
  font-size: calc(0.75rem + 2px) !important;
}

/* 담기 결과 · 한도 안내(공통 ChecklistPickStatus 14px)는 이 구역에서만 16으로 */
.prep :deep(.pick-status__limit),
.prep :deep(.pick-status__result) {
  font-size: calc(var(--fs-small) + 2px);
}

/* FR-PRESPEC-02.12: 분류 박스 (960 이상) */
.prep__boxes {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.prep__box {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 16px 18px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--white);
  text-align: left;
}

.prep__box:hover {
  border-color: var(--accent);
}

.prep__box--picked,
.prep__box--picked:hover {
  border-color: var(--accent-strong);
  box-shadow: inset 0 0 0 1px var(--accent-strong);
}

.prep__box-name {
  color: var(--sub);
  font-size: calc(var(--fs-small) + 2px);
}

.prep__box-count {
  font-size: var(--fs-price);
  font-weight: 700;
}

.prep__box-icon {
  position: absolute;
  top: 14px;
  right: 16px;
  color: var(--ink);
}

.prep__box--picked .prep__box-icon {
  color: var(--accent-strong);
}

.prep__table--wide {
  border-top: 1px solid var(--line);
}

.prep__table--wide thead th {
  border-top: 0;
}

/* FR-PRESPEC-02.13: 분류 머리줄(아이콘 · 이름 · n개), 둘째 묶음부터 위를 띄운다 */
.prep__table--wide .prep__group-title {
  padding-block: 12px 8px;
  border-bottom: 1px solid var(--ink);
  color: var(--ink);
  font-size: calc(max(14px, var(--fs-body)) + 2px);
  font-weight: 700;
}

.prep__table--wide .prep__group-body + .prep__group-body .prep__group-title {
  padding-top: 32px;
}

.prep__group-title :is(.prep__group-icon, .prep__group-name, .prep__group-count) {
  vertical-align: middle;
}

.prep__group-icon {
  margin-right: 6px;
  color: var(--ink);
}

.prep__group-title .prep__group-count {
  margin-left: 6px;
}

/* FR-PLAN-06.6 체크 칸 (시안 377:5277: 52.8 폭, 검정 채움 체크) */
.prep__col-pick {
  width: 52px;
}

.prep__table :is(th, td).prep__pick {
  padding-inline: 0;
  text-align: center;
}

.prep__check {
  width: 18px;
  height: 18px;
  margin-top: 4px;
  accent-color: var(--accent-strong);
  cursor: pointer;
}

.prep__check:disabled {
  cursor: not-allowed;
}

.prep__watch-note {
  margin: 0;
  color: var(--sub);
  font-size: calc(var(--fs-small) + 2px);
}

.prep__item {
  font-weight: 400;
}

.prep__item .prep__what {
  font-weight: 700;
}

.prep__none--wide {
  padding: 24px 4px;
  border-top: 1px solid var(--line);
  text-align: center;
}

.prep__empty {
  padding: 24px 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  text-align: center;
}

/* FR-PRESPEC-01.11: 읽는 중 (가운데 정렬: 아이콘 → 굵은 줄 → 작은 회색 줄) */
.prep__reading {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 16px 0;
}

.prep__reading-title {
  margin: 0;
  font-weight: 700;
}

.prep__reading-sub {
  margin: 0;
  color: var(--sub);
  font-size: var(--fs-small);
  word-break: keep-all;
}

/* FR-PRESPEC-02.11: 묶음 · 세 칸. 줄 간격 1.65 · 낱말 단위 줄바꿈 · 14px 이상 */
.prep__group {
  border-top: 1px solid var(--line);
}

.prep__group + .prep__group {
  margin-top: 16px;
}

.prep__group-head {
  margin: 0;
  font-size: var(--fs-card-title);
}

.prep__group-toggle {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 12px 4px;
  text-align: left;
}

.prep__group-name {
  font-weight: 700;
}

.prep__group-count {
  color: var(--accent-strong);
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 700;
}

.prep__none {
  padding: 8px 4px 16px;
  font-size: calc(max(14px, var(--fs-small)) + 2px);
}

.prep__table {
  width: 100%;
  border-collapse: collapse;
  font-size: calc(max(14px, var(--fs-body)) + 2px);
  line-height: 1.65;
  letter-spacing: 0;
  table-layout: fixed;
}

.prep__table :is(th, td) {
  padding: 12px;
  border-bottom: 1px solid var(--line);
  text-align: left;
  vertical-align: top;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.prep__table thead th {
  padding-block: 8px;
  border-top: 1px solid var(--line);
  /* FR-BID-01.66 11번: 바깥 상자(--teal-50)와 구분되게 한 단계 진한 민트 */
  background: var(--teal-100);
  color: var(--sub);
  font-size: calc(var(--fs-meta) + 2px);
  font-weight: 700;
}

.prep__col-what {
  width: 22%;
}

.prep__col-source {
  width: 20%;
}

.prep__what {
  font-weight: 700;
}

.prep__source {
  color: var(--sub);
  font-size: calc(var(--fs-meta) + 2px);
}

.prep__source-toggle {
  /* 작은 청록 글자 링크는 흰 바탕 대비 4.5 이상인 --accent-deep (5.85, FR-MYPAGE-01.19) */
  color: var(--accent-deep);
  font-weight: 700;
  text-align: left;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.prep__source-full {
  margin: 4px 0 0;
  padding: 0;
  list-style: none;
}

/* FR-BID-01.66 2차-4: 960 이상에서 근거 열은 표 오른쪽 끝에 붙인다 (머리글 · 값 · 펼친 목록 오른쪽 정렬, 끝 여백 24) */
@media (min-width: 960px) {
  .prep__table :is(th, td):is(.prep__source-head, .prep__source) {
    padding-right: 24px;
    text-align: right;
  }

  .prep__source-toggle {
    padding: 0;
    text-align: right;
  }
}

/* 960 미만: 무엇 · 어떻게 · 근거를 위아래로 */
@media (max-width: 959.98px) {
  .prep__table,
  .prep__table tbody,
  .prep__table tr,
  .prep__table :is(th, td) {
    display: block;
  }

  .prep__table colgroup {
    display: none;
  }

  .prep__table thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
  }

  .prep__row {
    padding: 12px 4px;
    border-bottom: 1px solid var(--line);
  }

  .prep__table .prep__row > :is(th, td) {
    padding: 0;
    border: 0;
  }

  .prep__table .prep__row > .prep__source {
    margin-top: 4px;
  }

  /* FR-PLAN-06.6: 체크 칸은 줄 왼쪽 위에 */
  .prep__row--pick {
    position: relative;
    padding-left: 36px;
  }

  .prep__table .prep__row--pick > .prep__pick {
    position: absolute;
    top: 12px;
    left: 4px;
  }
}
</style>
