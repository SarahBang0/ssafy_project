<script setup>
import { computed, ref, watch } from 'vue'

import { isWebUrl } from '@/utils/urlText'
import { ChevronDown, ChevronUp, Download } from '@lucide/vue'

// FR-BID-03.10 공고 상세 공고 정보 표 + 첨부 목록. 07 「공고 상세」 하나를 받아 두 구역을 그린다.
// 값이 null·undefined·''이면 「-」, 첨부 URL이 웹 주소(http·https)가 아니면 그 줄은 파일명만 보인다.
// FR-BID-03.20 2번(배포 검수 47): 공고 정보는 두 칸씩(공고번호 · 차수 한 칸, 수요기관은 기관 상세 링크), 600 미만은 한 칸씩.
// 첨부는 이름에 「공고서」가 든 파일을 맨 위에 강조하고, 4개 이상이면 3개만 보이고 「나머지 n개 더 보기」로 연다.
// 긴 이름은 한 줄 말줄임(마우스를 올리면 title로 전체), 확장자 칩(HWPX · PDF …), 내려받기는 아이콘 링크다.
// FR-BID-03.22 (3차 검수 Z1): 표 · 첨부의 12~16px 글자를 2px씩 키웠다 (구역 제목 18 · 칸 사이 여백은 그대로). 「더 보기 / 접기」는 가운데.
// 12/10 예진 결정 10: 600 미만(터치)은 마우스 올리기가 없어 이름을 두 줄까지 보이고 넘으면 말줄임.
const props = defineProps({
  bid: { type: Object, required: true },
})

const EMPTY = '-'
const FILE_LIMIT = 3
const isBlank = (value) => value === null || value === undefined || value === ''
const orEmpty = (value) => (isBlank(value) ? EMPTY : value)

const cells = computed(() => {
  const number = orEmpty(props.bid.bidNoticeNo)
  const ord = isBlank(props.bid.bidNoticeOrd) ? '' : ` · ${props.bid.bidNoticeOrd}차 (최신)`
  const agencyCode = props.bid.demandAgencyCode
  return [
    { label: '공고번호 · 차수', value: `${number}${ord}` },
    {
      label: '수요기관',
      value: orEmpty(props.bid.demandAgencyName),
      to:
        !isBlank(agencyCode) && !isBlank(props.bid.demandAgencyName)
          ? `/agencies/${encodeURIComponent(agencyCode)}`
          : null,
    },
    { label: '공고기관', value: orEmpty(props.bid.noticeAgencyName) },
    { label: '계약방법', value: orEmpty(props.bid.contractMethod) },
    { label: '낙찰방법', value: orEmpty(props.bid.awardMethodName) },
    { label: '공고종류', value: orEmpty(props.bid.noticeKind) },
  ]
})

// 두 칸씩 한 줄
const pairs = computed(() => {
  const list = []
  for (let i = 0; i < cells.value.length; i += 2) list.push(cells.value.slice(i, i + 2))
  return list
})

const extOf = (name) => {
  const match = /\.([A-Za-z0-9]{1,5})$/.exec(name)
  return match ? match[1].toUpperCase() : null
}

const files = computed(() => {
  const all = (props.bid.attachments ?? []).map((file, index) => {
    const name = isBlank(file.fileName) ? `첨부 파일 ${index + 1}` : file.fileName
    return {
      key: index,
      name,
      url: file.url,
      ext: extOf(name),
      notice: name.includes('공고서'),
      downloadable: isWebUrl(file.url),
    }
  })
  return [...all.filter((file) => file.notice), ...all.filter((file) => !file.notice)]
})

const showAll = ref(false)
// 다른 공고로 바뀌면 다시 3개만
watch(
  () => props.bid.bidNoticeNo,
  () => (showAll.value = false),
)
const hiddenCount = computed(() =>
  files.value.length > FILE_LIMIT ? files.value.length - FILE_LIMIT : 0,
)
const visibleFiles = computed(() =>
  hiddenCount.value > 0 && !showAll.value ? files.value.slice(0, FILE_LIMIT) : files.value,
)

const filesTitle = computed(() =>
  files.value.length > 0 ? `첨부 파일 ${files.value.length}개` : '첨부 파일',
)
</script>

<template>
  <div class="bid-detail-info">
    <section class="mb-8">
      <h2 class="bid-detail-info__heading">공고 정보</h2>
      <table class="bid-detail-info__table" role="table">
        <tbody role="rowgroup">
          <tr v-for="(pair, index) in pairs" :key="index" role="row" class="bid-detail-info__row">
            <template v-for="cell in pair" :key="cell.label">
              <th scope="row" role="rowheader" class="bid-detail-info__label">
                {{ cell.label }}
              </th>
              <td role="cell" class="bid-detail-info__value">
                <router-link v-if="cell.to" :to="cell.to" class="bid-detail-info__link">{{
                  cell.value
                }}</router-link>
                <template v-else>{{ cell.value }}</template>
              </td>
            </template>
          </tr>
        </tbody>
      </table>
    </section>

    <section>
      <h2 class="bid-detail-info__heading">{{ filesTitle }}</h2>
      <ul v-if="files.length > 0" id="bid-detail-files" class="bid-detail-info__files">
        <li
          v-for="file in visibleFiles"
          :key="file.key"
          class="bid-detail-info__file"
          :class="{ 'bid-detail-info__file--notice': file.notice }"
        >
          <span v-if="file.ext" class="bid-detail-info__ext" aria-hidden="true">{{
            file.ext
          }}</span>
          <span class="bid-detail-info__file-name" :title="file.name">{{ file.name }}</span>
          <a
            v-if="file.downloadable"
            class="bid-detail-info__download"
            :href="file.url"
            target="_blank"
            rel="noopener noreferrer"
            :aria-label="`${file.name} 내려받기 (새 탭)`"
            :title="`${file.name} 내려받기`"
          >
            <v-icon :icon="Download" size="20" aria-hidden="true" />
          </a>
        </li>
      </ul>
      <p v-else class="bid-detail-info__no-files">첨부 파일이 없습니다</p>
      <button
        v-if="hiddenCount > 0"
        type="button"
        class="bid-detail-info__more"
        data-testid="bid-files-more"
        :aria-expanded="showAll ? 'true' : 'false'"
        aria-controls="bid-detail-files"
        @click="showAll = !showAll"
      >
        {{ showAll ? '접기' : `나머지 ${hiddenCount}개 더 보기` }}
        <v-icon :icon="showAll ? ChevronUp : ChevronDown" size="20" aria-hidden="true" />
      </button>
    </section>
  </div>
</template>

<style scoped>
/* FR-BID-03.13 디자인 시안 v2 B3: 굵은 윗선 + 왼쪽 회색 이름 칸 표, 첨부도 같은 줄 모양 */
.bid-detail-info {
  min-width: 0;
}

/* FR-BID-03.20: 섹션 제목 18 Bold */
.bid-detail-info__heading {
  margin-bottom: 14px;
  font-size: var(--fs-detail-section);
  font-weight: 700;
  color: var(--ink);
}

.bid-detail-info__table,
.bid-detail-info__files {
  width: 100%;
  border-collapse: collapse;
  background: transparent;
  border-top: 1px solid var(--line);
}

.bid-detail-info__table {
  table-layout: fixed;
}

.bid-detail-info__label,
.bid-detail-info__value {
  padding: 11px 16px;
  border-bottom: 1px solid var(--line);
  vertical-align: top;
  text-align: left;
  font-size: calc(var(--fs-small) + 2px);
  line-height: 1.6;
}

.bid-detail-info__label {
  width: 8.5em;
  font-weight: 700;
  color: var(--ink);
  background: var(--bg);
}

/* 표 안 값은 Medium */
.bid-detail-info__value {
  font-weight: 500;
  color: var(--ink);
}

/* 한글은 띄어쓰기에서 줄을 바꾸고, 띄어쓰기 없는 긴 덩어리만 아무 데서나 자른다 */
.bid-detail-info__value {
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.bid-detail-info__link {
  color: var(--ink);
  text-decoration: underline;
  text-underline-offset: 3px;
}

.bid-detail-info__link:hover,
.bid-detail-info__link:focus-visible {
  color: var(--accent-deep);
}

/* 첨부: 확장자 칩 · 한 줄 말줄임 이름 · 내려받기 아이콘 */
.bid-detail-info__files {
  list-style: none;
  padding: 0;
  margin: 0;
}

.bid-detail-info__file {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 48px;
  padding: 8px 16px;
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 500;
  border-bottom: 1px solid var(--line);
}

/* 공고서는 맨 위, 옅은 청록 바탕 · 굵게 */
.bid-detail-info__file--notice {
  background: var(--teal-50);
  font-weight: 700;
}

.bid-detail-info__ext {
  flex: 0 0 auto;
  width: 58px;
  padding: 1px 0;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--sub);
  font-size: calc(var(--fs-chip) + 2px);
  font-weight: 600;
  line-height: 1.5;
  text-align: center;
}

.bid-detail-info__file-name {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bid-detail-info__download {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-sm);
  color: var(--ink);
}

.bid-detail-info__download:hover,
.bid-detail-info__download:focus-visible {
  background: var(--teal-50);
  color: var(--accent-deep);
}

/* 3차 검수 Z1-8: 「나머지 n개 더 보기 / 접기」는 가운데 */
.bid-detail-info__more {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 2px;
  width: 100%;
  margin-top: 10px;
  padding: 4px 0;
  color: var(--accent-deep);
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 600;
}

.bid-detail-info__more:hover,
.bid-detail-info__more:focus-visible {
  text-decoration: underline;
}

.bid-detail-info__no-files {
  padding: 11px 16px;
  font-size: calc(var(--fs-small) + 2px);
  color: var(--sub);
  border-bottom: 1px solid var(--line);
}

/* 600 미만: 공고 정보는 한 칸씩 (이름 · 값이 한 줄) */
@media (max-width: 599.98px) {
  .bid-detail-info__table,
  .bid-detail-info__table tbody {
    display: block;
  }

  .bid-detail-info__row {
    display: grid;
    grid-template-columns: 7.5em minmax(0, 1fr);
  }

  .bid-detail-info__label {
    width: auto;
  }

  .bid-detail-info__label,
  .bid-detail-info__value {
    padding: 10px 12px;
  }

  .bid-detail-info__file {
    gap: 8px;
    padding: 8px 12px;
  }

  .bid-detail-info__ext {
    width: 50px;
  }

  /* 예진 결정 10: 이름 두 줄까지, 넘으면 말줄임 */
  .bid-detail-info__file-name {
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    white-space: normal;
    overflow-wrap: anywhere;
  }
}
</style>
