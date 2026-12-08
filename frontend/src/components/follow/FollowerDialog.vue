<script setup>
// 팔로워 창 (와이어프레임 D8): 「팔로워 N」 + 스크롤되는 회사 목록. 회사명을 누르면 그 회사 화면으로 간다.
// FR-FOLLOW-01.5: 목록은 서버 GET /companies/{companyId}/followers (api/companyCards.js, 서버 01.12)다.
import { ref, watch } from 'vue'

import { getFollowers } from '@/api/companyCards'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import CompanyRow from '@/components/follow/CompanyRow.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'

const PAGE_SIZE = 20

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  companyId: { type: Number, required: true },
  count: { type: Number, default: 0 },
})
const emit = defineEmits(['update:modelValue'])

const page = ref(1)
const body = ref(null)
const failed = ref(false)
const loading = ref(false)
let latest = 0

async function load(target = page.value) {
  const seq = ++latest
  page.value = target
  loading.value = true
  failed.value = false
  try {
    const result = await getFollowers(props.companyId, { page: target, size: PAGE_SIZE })
    if (seq !== latest) return
    body.value = result
  } catch {
    if (seq !== latest) return
    failed.value = true
  } finally {
    if (seq === latest) loading.value = false
  }
}

watch(
  () => [props.modelValue, props.companyId],
  ([open]) => {
    if (!open) return
    body.value = null
    load(1)
  },
  { immediate: true },
)

const close = () => emit('update:modelValue', false)
</script>

<template>
  <UiDialog
    :model-value="modelValue"
    :title="`팔로워 ${count.toLocaleString('ko-KR')}`"
    :max-width="400"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <RetryNotice
      v-if="failed"
      message="팔로워를 불러오지 못했습니다"
      :retrying="loading"
      @retry="load()"
    />
    <div v-else-if="!body" role="status">
      <span class="d-sr-only">팔로워를 불러오는 중입니다</span>
    </div>
    <UiEmpty v-else-if="body.items.length === 0" message="팔로워가 없습니다" />
    <template v-else>
      <ul class="follower-list">
        <li v-for="company in body.items" :key="company.companyId">
          <CompanyRow :company="company" @navigate="close" />
        </li>
      </ul>
      <ListPagination
        :page="page"
        :size="body.size"
        :total-count="body.totalCount"
        @update:page="load($event)"
      />
    </template>
  </UiDialog>
</template>

<style scoped>
.follower-list {
  max-height: 336px;
  overflow-y: auto;
  padding: 0 8px 0 0;
  list-style: none;
  scrollbar-width: thin;
}

.follower-list li + li {
  border-top: 1px solid var(--line);
}
</style>
