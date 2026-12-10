<script setup>
import { computed } from 'vue'

import { isWebUrl } from '@/utils/urlText'

// FR-BID-03.10 공고 상세 공고 정보 표 + 첨부 목록. 07 「공고 상세」 하나를 받아 두 구역을 그린다.
// 값이 null·undefined·''이면 「-」, 첨부 URL이 웹 주소(http·https)가 아니면 그 줄은 파일명만 보인다.
const props = defineProps({
  bid: { type: Object, required: true },
})

const EMPTY = '-'
const isBlank = (value) => value === null || value === undefined || value === ''
const orEmpty = (value) => (isBlank(value) ? EMPTY : value)

const rows = computed(() => [
  { label: '공고번호', value: orEmpty(props.bid.bidNoticeNo) },
  {
    label: '차수',
    value: isBlank(props.bid.bidNoticeOrd) ? EMPTY : `${props.bid.bidNoticeOrd} (최신)`,
  },
  { label: '수요기관', value: orEmpty(props.bid.demandAgencyName) },
  { label: '공고기관', value: orEmpty(props.bid.noticeAgencyName) },
  { label: '계약방법', value: orEmpty(props.bid.contractMethod) },
  { label: '낙찰방법', value: orEmpty(props.bid.awardMethodName) },
  { label: '공고종류', value: orEmpty(props.bid.noticeKind) },
])

const files = computed(() =>
  (props.bid.attachments ?? []).map((file, index) => {
    const name = isBlank(file.fileName) ? `첨부 파일 ${index + 1}` : file.fileName
    return { name, url: file.url, downloadable: isWebUrl(file.url) }
  }),
)

const filesTitle = computed(() =>
  files.value.length > 0 ? `첨부 파일 ${files.value.length}개` : '첨부 파일',
)
</script>

<template>
  <div class="bid-detail-info">
    <section class="mb-6">
      <h2 class="bid-detail-info__heading">공고 정보</h2>
      <v-table class="bid-detail-info__table">
        <tbody>
          <tr v-for="row in rows" :key="row.label" class="bid-detail-info__row">
            <th scope="row" class="bid-detail-info__label">
              {{ row.label }}
            </th>
            <td class="bid-detail-info__value">{{ row.value }}</td>
          </tr>
        </tbody>
      </v-table>
    </section>

    <section>
      <h2 class="bid-detail-info__heading">{{ filesTitle }}</h2>
      <ul v-if="files.length > 0" class="bid-detail-info__files">
        <li
          v-for="(file, index) in files"
          :key="index"
          class="bid-detail-info__file d-flex align-start justify-space-between ga-3"
        >
          <span class="bid-detail-info__file-name">{{ file.name }}</span>
          <a
            v-if="file.downloadable"
            class="bid-detail-info__download"
            :href="file.url"
            target="_blank"
            rel="noopener noreferrer"
            :aria-label="`${file.name} 내려받기 (새 탭)`"
          >
            내려받기<v-icon icon="mdi-download" size="16" aria-hidden="true" />
          </a>
        </li>
      </ul>
      <p v-else class="bid-detail-info__no-files">첨부 파일이 없습니다</p>
    </section>
  </div>
</template>

<style scoped>
/* FR-BID-03.13 디자인 시안 v2 B3: 굵은 윗선 + 왼쪽 회색 이름 칸 표, 첨부도 같은 줄 모양 */
.bid-detail-info {
  min-width: 0;
}

.bid-detail-info__heading {
  margin-bottom: 14px;
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
}

.bid-detail-info__table,
.bid-detail-info__files {
  background: transparent;
  border-top: 2px solid var(--ink);
}

.bid-detail-info__table :deep(tr > th),
.bid-detail-info__table :deep(tr > td) {
  border-bottom: 1px solid var(--line) !important;
}

.bid-detail-info__label {
  width: 8.5em;
  min-width: 7em;
  text-align: left;
  font-size: var(--fs-meta);
  font-weight: 700;
  color: var(--ink);
  background: var(--bg);
}

/* 이름·값을 같은 줄 높이에 맞춘다. 값이 여러 줄이면 이름은 첫 줄에 붙는다.
   v-table 기본 칸 규칙(padding 0 16px, 높이 52px)보다 앞서도록 표 클래스를 붙인다 */
.bid-detail-info__table .bid-detail-info__label,
.bid-detail-info__table .bid-detail-info__value {
  height: auto;
  padding-top: 11px;
  padding-bottom: 11px;
  vertical-align: top;
}

.bid-detail-info__value {
  font-size: var(--fs-small);
  color: var(--ink);
}

/* 한글은 띄어쓰기에서 줄을 바꾸고, 띄어쓰기 없는 긴 덩어리만 아무 데서나 자른다 */
.bid-detail-info__value,
.bid-detail-info__file-name {
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.bid-detail-info__files {
  list-style: none;
  padding: 0;
  margin: 0;
}

.bid-detail-info__file {
  padding: 11px 16px;
  font-size: var(--fs-small);
  border-bottom: 1px solid var(--line);
}

.bid-detail-info__file-name {
  min-width: 0;
  flex: 1 1 auto;
}

.bid-detail-info__download {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  flex: 0 0 auto;
  color: var(--ink);
  white-space: nowrap;
}

.bid-detail-info__no-files {
  padding: 11px 16px;
  font-size: var(--fs-small);
  color: var(--sub);
  border-bottom: 1px solid var(--line);
}
</style>
