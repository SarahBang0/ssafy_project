<script setup>
// FR-USER-03.14 보유 면허 칸: 검색 칸(고르는 목록) → 칩 줄 → 안내·오류 문구 (FR-MYPAGE-01.36).
// FR-MYPAGE-01.34: 칩은 관심 키워드 칸처럼 아래에 더해진다 (위에 두면 면허를 더할 때마다 검색 칸이 밀린다).
// 검색어의 앞뒤 공백을 뺀 값이 1자 이상이면 300ms 쉰 뒤 searchLicenses를 부르고, 마지막 검색어의 응답만 쓴다.
// 한글 조합 중에도 입력 이벤트가 오는 대로 검색어를 따른다 (조합 중 글자도 검색어다).
// 칩 목록은 부모가 갖는다 (v-model). 저장 때 부모가 코드만 보낸다.
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

import { searchLicenses } from '@/api/licenses'
import CompanyFormRow from '@/components/company/CompanyFormRow.vue'
import { useAuthStore } from '@/stores/auth'

const DEBOUNCE_MS = 300
const MAX_LICENSES = 20
const MAX_RESULTS = 20
const NO_RESULT = '찾는 면허가 없습니다'
const MORE_RESULTS = '20개까지 보입니다. 더 자세히 입력해 주십시오'
const SEARCH_FAILED = '면허를 찾지 못했습니다. 잠시 후 다시 시도해 주십시오'
const LIMIT_NOTE = '보유 면허는 20개까지 넣을 수 있습니다'

const props = defineProps({
  // 보유 면허 [{ code, name }] (저장 순서)
  modelValue: { type: Array, default: () => [] },
  // 저장 요청 중: 칩 ×와 검색 칸이 막힌다
  disabled: { type: Boolean, default: false },
  // 검색 칸 id (라벨 for와 연결, 문구 id의 바탕)
  inputId: { type: String, required: true },
})

const emit = defineEmits(['update:modelValue'])

const auth = useAuthStore()

const search = ref('')
const results = ref([])
// 'idle' | 'pending'(쉬는 중·부르는 중) | 'done' | 'error'
const phase = ref('idle')
const menuOpen = ref(false)
let timer = null
// 검색어가 바뀔 때마다 올려, 늦게 온 이전 응답을 버린다
let searchSeq = 0

const full = computed(() => props.modelValue.length >= MAX_LICENSES)
const errorId = computed(() => `${props.inputId}-error`)
const limitId = computed(() => `${props.inputId}-limit`)
const describedBy = computed(() => {
  const ids = []
  if (phase.value === 'error') ids.push(errorId.value)
  if (full.value) ids.push(limitId.value)
  return ids.length > 0 ? ids.join(' ') : undefined
})

const addedCodes = computed(() => new Set(props.modelValue.map((license) => license.code)))
// 이미 칩에 있는 면허는 목록에서 막는다 (이름이 같은 면허가 있어 코드로 비교한다)
const itemProps = (license) => ({ disabled: addedCodes.value.has(license.code) })

const showEmpty = computed(() => phase.value === 'done' && results.value.length === 0)
const showMore = computed(() => phase.value === 'done' && results.value.length >= MAX_RESULTS)

function reset() {
  clearTimeout(timer)
  searchSeq += 1
  results.value = []
  phase.value = 'idle'
  menuOpen.value = false
}

function onSearch(value) {
  search.value = value ?? ''
  const keyword = search.value.trim()
  if (!keyword) {
    reset()
    return
  }
  clearTimeout(timer)
  const seq = ++searchSeq
  phase.value = 'pending'
  timer = setTimeout(() => run(keyword, seq), DEBOUNCE_MS)
}

async function run(keyword, seq) {
  try {
    const found = await searchLicenses(keyword)
    if (seq !== searchSeq) return
    results.value = found
    phase.value = 'done'
    menuOpen.value = true
  } catch (error) {
    if (seq !== searchSeq) return
    results.value = []
    menuOpen.value = false
    // 401은 인터셉터가 재발급하고 실패하면 로그인으로 보낸다. 그 경우(로그인 상태가 빔)는 문구를 띄우지 않는다.
    phase.value = error?.status === 401 && !auth.isLoggedIn ? 'idle' : 'error'
  }
}

// 목록에서 고르는 키(Enter·Tab)가 뜻하지 않게 칩을 더하지 않게 막는다 (autoSelectFirst가 첫 항목을 고르기 때문).
// 한글 조합을 확정하는 Enter, 새 검색어의 응답을 기다리는 동안의 Enter(이전 목록의 첫 항목이 골라진다), 칸을 떠나는 Tab이다.
function guardKeydown(event) {
  const composing = event.isComposing || event.keyCode === 229
  if (event.key === 'Enter' && (composing || phase.value === 'pending')) {
    event.preventDefault()
    event.stopPropagation()
  } else if (event.key === 'Tab') {
    event.stopPropagation()
  }
}

function remove(code) {
  if (props.disabled) return
  emit(
    'update:modelValue',
    props.modelValue.filter((license) => license.code !== code),
  )
}

// ↓로 목록에 들어가 Enter로 고르면 포커스가 목록 항목에 있다가, 목록이 닫히며 화면 전체(body)로 빠진다.
// 이어서 다음 면허를 찾을 수 있게 검색 칸으로 돌려놓는다. 20개가 되어 칸이 막혔으면 옮기지 않는다.
function focusSearch() {
  if (props.disabled || full.value) return
  document.getElementById(props.inputId)?.focus()
}

// 목록에서 고르면 칩이 끝에 더해지고 검색 칸은 비워진다 (고른 면허는 새 배열 끝의 것)
function onPick(picked) {
  const license = picked.at(-1)
  if (!license || props.disabled || full.value || addedCodes.value.has(license.code)) return
  emit('update:modelValue', [...props.modelValue, { code: license.code, name: license.name }])
  search.value = ''
  reset()
  // 부모가 칩을 더한 뒤(20개가 됐는지 알 수 있을 때) 돌려놓는다
  nextTick(focusSearch)
}

// 막히면(저장 중·20개) 열린 목록과 기다리던 검색을 거둔다
watch(
  () => props.disabled || full.value,
  (blocked) => {
    if (blocked) reset()
  },
)

onBeforeUnmount(() => {
  clearTimeout(timer)
  searchSeq += 1
})
</script>

<template>
  <CompanyFormRow size="wide">
    <template #name>
      <label :id="`${inputId}-label`" :for="inputId" class="d-block text-body-2 font-weight-medium"
        >보유 면허</label
      >
    </template>
    <div @keydown.capture="guardKeydown">
      <v-autocomplete
        :id="inputId"
        :model-value="[]"
        :search="search"
        :menu="menuOpen"
        :items="results"
        :item-props="itemProps"
        item-title="name"
        item-value="code"
        return-object
        multiple
        no-filter
        auto-select-first
        :hide-no-data="!showEmpty"
        :disabled="disabled || full"
        placeholder="면허 이름으로 찾아 추가"
        variant="outlined"
        density="comfortable"
        hide-details
        autocomplete="off"
        menu-icon=""
        :error="phase === 'error'"
        :aria-invalid="phase === 'error'"
        :aria-describedby="describedBy"
        @update:search="onSearch"
        @update:menu="menuOpen = $event"
        @update:model-value="onPick"
      >
        <template #item="{ item, props: rowProps }">
          <v-list-item
            v-bind="rowProps"
            class="license-field__item"
            :aria-disabled="addedCodes.has(item.raw.code) ? 'true' : undefined"
          >
            <template #append>
              <span v-if="addedCodes.has(item.raw.code)" class="text-caption mr-2">추가됨</span>
              <span class="text-caption text-medium-emphasis">{{ item.raw.code }}</span>
            </template>
          </v-list-item>
        </template>
        <template #no-data>
          <div class="px-4 py-3 text-body-2 text-medium-emphasis">{{ NO_RESULT }}</div>
        </template>
        <template #append-item>
          <div v-if="showMore" class="px-4 py-3 text-caption text-medium-emphasis">
            {{ MORE_RESULTS }}
          </div>
        </template>
      </v-autocomplete>
    </div>
    <div v-if="modelValue.length > 0" class="d-flex flex-wrap ga-2 mt-2">
      <v-chip
        v-for="license in modelValue"
        :key="license.code"
        class="license-field__chip"
        variant="flat"
        closable
        :disabled="disabled"
        :close-label="`${license.name} 빼기`"
        @click:close="remove(license.code)"
      >
        <span class="text-break">{{ license.name }}</span>
      </v-chip>
    </div>
    <p
      v-if="phase === 'error'"
      :id="errorId"
      class="text-caption text-error mb-0"
      :class="modelValue.length > 0 ? 'mt-2' : 'mt-1'"
    >
      {{ SEARCH_FAILED }}
    </p>
    <p
      v-if="full"
      :id="limitId"
      class="text-caption mb-0"
      :class="modelValue.length > 0 ? 'mt-2' : 'mt-1'"
    >
      {{ LIMIT_NOTE }}
    </p>
  </CompanyFormRow>
</template>

<style scoped>
/* 긴 면허 이름은 칩 안에서 줄바꿈해 360px에서도 가로로 넘치지 않는다.
   여러 줄 칩은 알약 모서리(9999px)에 첫 글자가 가려지므로 한 줄 칩 높이의 절반(16px)으로 둥글린다 (한 줄 칩 모양은 그대로) */
.license-field__chip {
  max-width: 100%;
  height: auto;
  min-height: 32px;
  border-radius: var(--radius-sm);
  /* FR-MYPAGE-01.34: 관심 키워드 칩과 같은 색 */
  background: var(--teal-50);
  color: var(--accent-deep);
}
.license-field__chip :deep(.v-chip__content) {
  white-space: normal;
  min-width: 0;
}
</style>

<style>
/* 목록은 화면 맨 위 층에 그려져 scoped 규칙이 닿지 않는다. 긴 이름은 줄바꿈한다 */
.license-field__item .v-list-item-title {
  white-space: normal;
}
</style>
