<script setup>
// FR-USER-05.8 마이페이지 「내 정보」 카드 (불러오기 상태 + 표시)
// 불러오기(getMe)는 MyPageView가 하고, 이 카드는 상태와 응답 값을 받아 그린다.
// FR-USER-05.9 이름 수정(그 자리 편집): 편집 상태와 저장 요청(updateName)은 이 카드가 갖는다.
// 성공하면 응답 member를 'updated'로 올리고, 화면·스토어 갱신은 MyPageView가 한다.
import { computed, nextTick, ref } from 'vue'

import { updateName } from '@/api/members'
import RetryNotice from '@/components/RetryNotice.vue'
import { formatRole } from '@/utils/roleText'
import { useAuthStore } from '@/stores/auth'
import { NAME_MESSAGE, validateSignupName } from '@/utils/signupRules'

const props = defineProps({
  // 'loading' | 'ready' | 'error'
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'ready', 'error'].includes(value),
  },
  // 응답으로 받은 내 정보. status가 'ready'일 때만 쓴다.
  member: { type: Object, default: null },
  // 다시 부르는 중인가. status가 'error'일 때만 뜻이 있다.
  retrying: { type: Boolean, default: false },
})

const emit = defineEmits(['retry', 'updated'])

const auth = useAuthStore()

const ROW_COUNT = 4
const FORM_INVALID = '입력한 내용을 다시 확인해 주십시오'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

const editing = ref(false)
const draft = ref('')
const nameError = ref('')
const formError = ref('')
const saving = ref(false)
let nameInput = null
const setNameInput = (el) => {
  nameInput = el
}

// 네 줄: 글자 → 값. member가 비어 있어도 깨지지 않는다.
const rows = computed(() => [
  { key: 'name', label: '이름', value: props.member?.name },
  { key: 'email', label: '이메일', value: props.member?.email },
  { key: 'company', label: '회사', value: props.member?.companyName },
  { key: 'role', label: '역할', value: formatRole(props.member?.role, auth.memberType) },
])

function startEdit() {
  draft.value = props.member?.name ?? ''
  nameError.value = ''
  formError.value = ''
  editing.value = true
  nextTick(() => nameInput?.focus())
}

function cancelEdit() {
  if (saving.value) return
  editing.value = false
  nameError.value = ''
  formError.value = ''
}

function onNameInput(value) {
  draft.value = value
  nameError.value = ''
}

async function save() {
  if (saving.value) return
  formError.value = ''
  const problem = validateSignupName(draft.value)
  if (problem) {
    nameError.value = NAME_MESSAGE
    nameInput?.focus()
    return
  }
  const name = draft.value.trim()
  // 지금 이름과 같으면 요청 없이 읽기 상태로 돌아간다
  if (name === props.member?.name) {
    editing.value = false
    return
  }

  saving.value = true
  try {
    const result = await updateName(name)
    emit('updated', result)
    editing.value = false
  } catch (error) {
    // 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다. 그 경우(로그인 상태가 빔)는 문구를 띄우지 않는다.
    // 재발급은 됐는데 다시 보낸 요청이 또 401이면 로그인 상태가 그대로라 인터셉터가 보내지 않는다. 이때는 일반 실패와 같이 보인다.
    if (error?.status === 401 && !auth.isLoggedIn) return
    formError.value =
      error?.status === 400 && error?.code === 'INVALID_INPUT' ? FORM_INVALID : TRY_LATER
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <v-card
    data-testid="mypage-card-profile"
    variant="flat"
    class="my-info-card mypage-section mb-10"
  >
    <form novalidate @submit.prevent="save">
      <!-- 제목 줄: 제목 왼쪽, 「정보 수정」 오른쪽 (360px에서도 한 줄). 버튼은 불러온 뒤에만 보인다.
         편집 중에는 같은 자리에 「저장」·「취소」 -->
      <div class="d-flex align-center justify-space-between ga-2">
        <h2 class="mypage-section__title">내 정보</h2>
        <template v-if="status === 'ready'">
          <v-btn
            v-if="!editing"
            type="button"
            class="flex-shrink-0"
            color="grey-darken-4"
            variant="outlined"
            @click="startEdit"
          >
            정보 수정
          </v-btn>
          <div v-else class="d-flex flex-shrink-0 ga-2">
            <v-btn
              type="submit"
              color="grey-darken-4"
              variant="flat"
              :loading="saving"
              :disabled="saving"
            >
              저장
            </v-btn>
            <v-btn
              type="button"
              color="grey-darken-4"
              variant="outlined"
              :disabled="saving"
              @click="cancelEdit"
            >
              취소
            </v-btn>
          </div>
        </template>
      </div>

      <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤 조각은 감춘다 -->
      <div v-if="status === 'loading'" class="mt-4" role="status">
        <span class="d-sr-only">내 정보를 불러오는 중입니다</span>
        <div aria-hidden="true">
          <v-skeleton-loader v-for="n in ROW_COUNT" :key="n" boilerplate type="text" />
        </div>
      </div>

      <RetryNotice
        v-else-if="status === 'error'"
        message="내 정보를 불러오지 못했습니다"
        :retrying="retrying"
        @retry="emit('retry')"
      />

      <template v-else>
        <dl class="my-info-card__list mt-3">
          <template v-for="row in rows" :key="row.key">
            <v-row
              tag="div"
              no-gutters
              class="my-info-card__row"
              :data-testid="`my-info-row-${row.key}`"
            >
              <v-col tag="dt" cols="12" sm="3" class="my-info-card__col my-info-card__name">
                <label v-if="editing && row.key === 'name'" for="my-info-name">{{
                  row.label
                }}</label>
                <template v-else>{{ row.label }}</template>
              </v-col>
              <v-col
                tag="dd"
                cols="12"
                sm="9"
                class="my-info-card__col my-info-card__value text-break"
              >
                <template v-if="editing && row.key === 'name'">
                  <v-text-field
                    id="my-info-name"
                    :ref="setNameInput"
                    :model-value="draft"
                    type="text"
                    variant="outlined"
                    density="comfortable"
                    hide-details
                    :readonly="saving"
                    :error="Boolean(nameError)"
                    :aria-invalid="Boolean(nameError)"
                    :aria-describedby="nameError ? 'my-info-name-error' : undefined"
                    @update:model-value="onNameInput"
                  />
                  <p
                    v-if="nameError"
                    id="my-info-name-error"
                    class="text-caption text-error mt-1 mb-0"
                  >
                    {{ nameError }}
                  </p>
                </template>
                <template v-else>{{ row.value }}</template>
              </v-col>
            </v-row>
          </template>
        </dl>
        <p v-if="formError" role="alert" class="text-body-2 text-error mt-2 mb-0">
          {{ formError }}
        </p>
      </template>
    </form>
  </v-card>
</template>

<style scoped>
.mypage-section {
  padding: 0;
  overflow: visible;
  background: transparent !important;
}

.mypage-section__title {
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
}

/* 디자인 시안 v2 E6 377:8813 (FR-USER-03.16): 굵은 윗선 + 회색 이름 칸 표 */
.my-info-card__list {
  border-top: 1px solid var(--line);
}

.my-info-card__row {
  border-bottom: 1px solid var(--line);
}

.my-info-card__col {
  min-width: 0;
  padding: 12px 16px !important; /* v-row no-gutters가 칸 여백을 0으로 덮는다 */
}

.my-info-card__name {
  display: flex;
  align-items: center;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
  background: var(--bg);
}

.my-info-card__value {
  font-size: var(--fs-body);
  color: var(--ink);
}
</style>
