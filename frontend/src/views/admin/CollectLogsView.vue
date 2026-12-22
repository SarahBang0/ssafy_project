<script setup>
// FR-ADMIN-01.4 수집 이력 화면 `/admin/collect-logs` (와이어프레임 13). 관리자(member.admin)만 본다.
// 서버 GET /api/admin/collect-logs(FR-ADMIN-01.3)를 최신순 20줄씩 부르고, 종류 · 상태 거르기와 쪽은 주소 쿼리에 둔다.
// 요약 카드 · 마지막 성공 · 기간 거르기는 응답에 없어 만들지 않는다 (ADMIN.md 01.4 9번).
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getCollectLogs } from '@/api/admin'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import { useAuthStore } from '@/stores/auth'
import {
  JOB_TYPES,
  STATUSES,
  formatCount,
  formatDuration,
  formatLogError,
  formatLogRange,
  formatLogTime,
  jobTypeLabel,
  parseCollectLogQuery,
  statusLabel,
  toCollectLogQuery,
} from '@/utils/collectLogText'

const PAGE_SIZE = 20
const ALL = ''
const JOB_OPTIONS = [
  { value: ALL, label: '종류: 전체' },
  ...JOB_TYPES.map((t) => ({ value: t.value, label: `종류: ${t.label}` })),
]
const STATUS_OPTIONS = [
  { value: ALL, label: '상태: 전체' },
  ...STATUSES.map((s) => ({ value: s.value, label: `상태: ${s.label}` })),
]
const STATUS_TONE = { RUNNING: 'line', SUCCESS: 'ok', FAILED: 'danger' }

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { xs } = useDisplay()

const isAdmin = computed(() => auth.member?.admin === true)
const condition = computed(() => parseCollectLogQuery(route.query))
const filtered = computed(() => Boolean(condition.value.jobType || condition.value.status))

const body = ref(null)
const failed = ref(false)
const forbidden = ref(false)
let latest = 0

async function load() {
  const seq = ++latest
  const { page, jobType, status } = condition.value
  body.value = null
  failed.value = false
  forbidden.value = false
  try {
    const result = await getCollectLogs({ page, size: PAGE_SIZE, jobType, status })
    if (seq !== latest) return
    // 마지막 쪽을 넘은 쪽이면 마지막 쪽으로 바꾼다 (주소가 바뀌면 다시 부른다)
    const lastPage = Math.ceil((result?.totalCount ?? 0) / PAGE_SIZE)
    if ((result?.items ?? []).length === 0 && lastPage >= 1 && page > lastPage) {
      router.replace({ query: toCollectLogQuery({ ...condition.value, page: lastPage }) })
      return
    }
    body.value = result
  } catch (error) {
    if (seq !== latest) return
    if (error?.status === 403) forbidden.value = true
    else failed.value = true
  }
}

watch(
  [isAdmin, () => route.fullPath],
  ([admin]) => {
    if (admin && route.name === 'collect-logs') load()
  },
  { immediate: true },
)

const items = computed(() => body.value?.items ?? [])

function go(next) {
  router.push({ query: toCollectLogQuery({ ...condition.value, ...next }) })
}
const onJobType = (value) => go({ jobType: value || undefined, page: 1 })
const onStatus = (value) => go({ status: value || undefined, page: 1 })
const onPage = (page) => go({ page })

const emptyMessage = computed(() =>
  filtered.value ? '조건에 맞는 수집 이력이 없습니다' : '수집 이력이 없습니다',
)

function row(log) {
  return {
    id: log.id,
    failed: log.status === 'FAILED',
    startedAt: formatLogTime(log.startedAt),
    jobType: jobTypeLabel(log.jobType),
    range: formatLogRange(log.rangeStart, log.rangeEnd),
    inserted: formatCount(log.insertedCount),
    updated: formatCount(log.updatedCount),
    failedCount: formatCount(log.failedCount),
    duration: formatDuration(log.durationSeconds),
    status: statusLabel(log.status),
    tone: STATUS_TONE[log.status] ?? 'line',
    error: formatLogError(log.errorCode, log.errorMessage),
  }
}
const rows = computed(() => items.value.map(row))
</script>

<template>
  <PageBody>
    <div class="collect-logs">
      <div class="d-flex align-center ga-2 mb-5">
        <h1 class="collect-logs__title">수집 이력</h1>
        <UiChip tone="soft">관리자만</UiChip>
      </div>

      <p v-if="!isAdmin || forbidden" role="alert" class="collect-logs__forbidden">
        볼 수 있는 권한이 없습니다
      </p>

      <template v-else>
        <div class="collect-logs__filters ui-field-on-page">
          <UiSelect
            :model-value="condition.jobType ?? ALL"
            :options="JOB_OPTIONS"
            label="종류"
            data-testid="collect-logs-job-type"
            @update:model-value="onJobType"
          />
          <UiSelect
            :model-value="condition.status ?? ALL"
            :options="STATUS_OPTIONS"
            label="상태"
            data-testid="collect-logs-status"
            @update:model-value="onStatus"
          />
        </div>

        <RetryNotice v-if="failed" message="수집 이력을 불러오지 못했습니다" @retry="load" />
        <p v-else-if="!body" role="status" class="ui-sub">수집 이력을 불러오는 중입니다</p>
        <UiEmpty v-else-if="rows.length === 0" :message="emptyMessage" />
        <template v-else>
          <!-- 360px: 한 회차를 카드 하나로 -->
          <ul v-if="xs" class="collect-logs__cards" data-testid="collect-logs-cards">
            <li
              v-for="log in rows"
              :key="log.id"
              class="collect-logs__card"
              :class="{ 'collect-logs__card--failed': log.failed }"
              data-testid="collect-log-card"
            >
              <div class="d-flex align-center flex-wrap ga-2">
                <span class="collect-logs__card-time ui-num">{{ log.startedAt }}</span>
                <span>{{ log.jobType }}</span>
                <UiChip :tone="log.tone" class="ml-auto">{{ log.status }}</UiChip>
              </div>
              <p class="collect-logs__card-range ui-num">{{ log.range }}</p>
              <dl class="collect-logs__card-counts ui-num">
                <div>
                  <dt>신규</dt>
                  <dd>{{ log.inserted }}</dd>
                </div>
                <div>
                  <dt>변경</dt>
                  <dd>{{ log.updated }}</dd>
                </div>
                <div>
                  <dt>실패</dt>
                  <dd>{{ log.failedCount }}</dd>
                </div>
                <div>
                  <dt>소요</dt>
                  <dd>{{ log.duration }}</dd>
                </div>
              </dl>
              <p v-if="log.error !== '-'" class="collect-logs__card-error">{{ log.error }}</p>
            </li>
          </ul>

          <div v-else class="ui-table-wrap">
            <table class="ui-table collect-logs__table">
              <thead>
                <tr>
                  <th scope="col">시작 시각</th>
                  <th scope="col">종류</th>
                  <th scope="col">수집 구간</th>
                  <th scope="col" class="collect-logs__num">신규</th>
                  <th scope="col" class="collect-logs__num">변경</th>
                  <th scope="col" class="collect-logs__num">실패</th>
                  <th scope="col">소요 시간</th>
                  <th scope="col">상태</th>
                  <th scope="col">오류</th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="log in rows"
                  :key="log.id"
                  :class="{ 'collect-logs__row--failed': log.failed }"
                  data-testid="collect-log-row"
                >
                  <td class="ui-num collect-logs__nowrap">{{ log.startedAt }}</td>
                  <td class="collect-logs__nowrap">{{ log.jobType }}</td>
                  <td class="ui-num">{{ log.range }}</td>
                  <td class="ui-num collect-logs__num">{{ log.inserted }}</td>
                  <td class="ui-num collect-logs__num">{{ log.updated }}</td>
                  <td class="ui-num collect-logs__num">{{ log.failedCount }}</td>
                  <td class="ui-num collect-logs__nowrap">{{ log.duration }}</td>
                  <td>
                    <UiChip :tone="log.tone">{{ log.status }}</UiChip>
                  </td>
                  <td class="collect-logs__error">{{ log.error }}</td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="d-flex justify-center">
            <ListPagination
              :page="condition.page"
              :size="body.size ?? PAGE_SIZE"
              :total-count="body.totalCount ?? 0"
              @update:page="onPage"
            />
          </div>
        </template>
      </template>
    </div>
  </PageBody>
</template>

<style scoped>
.collect-logs__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

.collect-logs__forbidden {
  padding: 40px 16px;
  text-align: center;
  font-size: var(--fs-body);
  color: var(--sub);
}

.collect-logs__filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 16px;
}

.collect-logs__table td {
  color: var(--ink);
  vertical-align: middle;
}

/* 칸 이름은 한 줄로 (1280에서 「신규」 · 「변경」 · 「실패」가 한 글자씩 꺾였다) */
.collect-logs__table th {
  white-space: nowrap;
}

.collect-logs__num {
  text-align: right !important;
}

.collect-logs__nowrap {
  white-space: nowrap;
}

.collect-logs__error {
  min-width: 160px;
}

.collect-logs__row--failed td {
  background: var(--danger-soft);
}

.collect-logs__cards {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  gap: 10px;
}

.collect-logs__card {
  padding: 14px 16px;
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  background: var(--white);
  font-size: var(--fs-small);
  color: var(--ink);
}

.collect-logs__card--failed {
  background: var(--danger-soft);
}

.collect-logs__card-time {
  font-weight: 700;
}

.collect-logs__card-range {
  margin: 6px 0 0;
  color: var(--sub);
  overflow-wrap: anywhere;
}

.collect-logs__card-counts {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 4px;
  margin: 10px 0 0;
}

.collect-logs__card-counts dt {
  font-size: var(--fs-meta);
  color: var(--sub);
}

.collect-logs__card-counts dd {
  margin: 0;
  font-weight: 700;
}

.collect-logs__card-error {
  margin: 10px 0 0;
  overflow-wrap: anywhere;
}
</style>
