<script setup>
// FR-USER-03.12·03.13 회사 프로필 4칸 폼 (회사명·사업자번호·소재 지역 두 칸·업종)과 저장.
// 칸 글자는 처음 한 번 불러온 프로필로 채운다. 지역만 목록(regions)이 준비되는 때마다 불러온 region으로 두 칸을 다시 채운다
// (목록이 프로필보다 늦거나 「다시 시도」로 늦게 와도 같은 값). 다른 칸은 건드리지 않는다.
// 저장(03.13): 검사(회사명 → 사업자번호 → 업종, 오류는 모두 보이고 첫 오류 칸에 포커스) → saveProfile 한 번
// → 성공하면 응답으로 칸을 다시 채우고 헤더 회사명을 바꾼 뒤, 주소에 from=signup이 있으면 /company/conditions로 간다.
// 보유 면허(03.14): 칩 목록(licenses)을 처음 한 번 불러온 프로필로 채우고, 저장 때 코드만 칩 순서대로 보낸다. 성공하면 응답 licenses로 칩을 다시 채운다.
// 기업 규모·직접생산확인증명서·직접생산 품목(FR-BID-06.11): 서버 06.5 키(scale·directProduction·directProductionItems).
//   PUT은 전체 교체라 세 키를 늘 보낸다. 품목 칸이 숨어 있어도 불러온 값을 그대로 보내 지우지 않는다.
// 사업자번호 변경 확인(FR-REVIEW-04.11): 저장된 번호가 있는데 다른 번호로 바꾸거나 비우고 저장하면 검사 뒤 확인 창을 먼저 띄운다.
//   「바꾸기」면 같은 요청을 보내고, 「취소」면 보내지 않는다. 같은 번호(하이픈 무시)·처음 넣을 때는 창이 없다.
// FR-MYPAGE-01.33: cancelable이면 저장 바로 왼쪽에 「취소」(ConditionsForm과 같은 버튼)를 두고 cancel을 올린다.
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useDisplay } from 'vuetify'

import { saveProfile } from '@/api/companies'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import CompanyExtraFields from '@/components/company/CompanyExtraFields.vue'
import CompanyFormRow from '@/components/company/CompanyFormRow.vue'
import LicenseField from '@/components/company/LicenseField.vue'
import RegionField from '@/components/company/RegionField.vue'
import UiInfoNote from '@/components/ui/UiInfoNote.vue'
import { useAuthStore } from '@/stores/auth'
import { companyMenuNames, isPersonalMenu } from '@/utils/memberMenu'
import {
  formatBusinessNo,
  joinRegion,
  readBusinessNo,
  readIndustry,
  splitRegion,
} from '@/utils/companyProfileForm'
import { validateSignupCompanyName } from '@/utils/signupRules'

// 서버가 준 면허 [{ code, name }]에서 두 키만 칩으로 쓴다 (없으면 칩 없음)
function readLicenses(list) {
  return (list ?? []).map(({ code, name }) => ({ code, name }))
}

const INVALID_ERROR = '입력한 내용을 다시 확인해 주십시오'
const DUPLICATED_BUSINESS_NO_ERROR = '이미 다른 회사가 등록한 사업자번호입니다'
const FORBIDDEN_ERROR = '대표만 수정할 수 있습니다'
const TRY_LATER = '잠시 후 다시 시도해 주십시오'

const props = defineProps({
  // 불러온 프로필 (9키 객체)
  profile: { type: Object, required: true },
  // 지역 목록 [{ name, districts }]와 불러오기 상태 (프로필과 따로 부른다)
  regions: { type: Array, default: () => [] },
  // 'loading' | 'ready' | 'error'
  regionsPhase: { type: String, default: 'loading' },
  regionsRetrying: { type: Boolean, default: false },
  // 「취소」를 둘지 (FR-MYPAGE-01.33, 가입 직후에는 없다)
  cancelable: { type: Boolean, default: false },
})

// FR-USER-03.15: 가입 직후가 아니면 저장 뒤 saved(응답)를 올려 화면이 보기로 돌아간다
const emit = defineEmits(['retry-regions', 'saved', 'cancel'])

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const { smAndDown } = useDisplay()
// FR-REVIEW-04.7 (D-106) 개인 회원도 사업자번호 (선택) 칸이 있고 검사·저장 본문이 기업과 같다. 개인 회원에게만 「개인사업자라면 …」 안내를 붙인다.
// 회원 종류를 받기 전(FR-USER-07.17)에는 기업처럼 칸 자리만 잡고 가린다.
const personal = computed(() => isPersonalMenu(auth))
const pending = computed(() => companyMenuNames(auth).pending)

const name = ref(props.profile.name ?? '')
const businessNo = ref(formatBusinessNo(props.profile.businessNo))
// FR-REVIEW-04.11 서버에 저장된 번호(숫자 10자리 또는 null). 저장에 성공하면 응답 값으로 바뀐다.
const savedBusinessNo = ref(readBusinessNo(props.profile.businessNo ?? '').value)
const industry = ref(props.profile.industry ?? '')
const licenses = ref(readLicenses(props.profile.licenses))

// 06.11 세 칸 (없으면 null, 품목 칸은 빈 글자)
const scale = ref(props.profile.scale ?? null)
const directProduction = ref(props.profile.directProduction ?? null)
const directProductionItems = ref(props.profile.directProductionItems ?? '')
const isOwner = computed(() => auth.member?.role === 'OWNER')

// 불러온 region 원래 값 (목록을 못 불러온 채 저장하면 이 값을 그대로 보낸다, 정한 것 25번). 저장에 성공하면 응답 값으로 바뀐다.
const originalRegion = ref(props.profile.region ?? null)
const province = ref(null)
const district = ref(null)
// 목록에 없는 불러온 지역이면 그 글자 (시·도를 고르면 지운다, 정한 것 35번). 목록이 준비된 뒤에만 판정한다.
const missingRegion = ref(null)

watch(
  () => props.regionsPhase,
  (phase) => {
    if (phase !== 'ready') return
    const split = splitRegion(originalRegion.value, props.regions)
    province.value = split.province
    district.value = split.district
    missingRegion.value = split.missing ? originalRegion.value : null
  },
  { immediate: true },
)

const nameField = ref(null)
const businessNoField = ref(null)
const industryField = ref(null)

const nameError = ref('')
const businessNoError = ref('')
const industryError = ref('')
const formError = ref('')
const saved = ref(false)
const saving = ref(false)
// FR-REVIEW-04.11 확인 창이 열려 있는지, 「바꾸기」에서 보낼 요청 본문
const confirmOpen = ref(false)
let pendingBody = null
let unmounted = false

onBeforeUnmount(() => {
  unmounted = true
})

// 사람이 칸을 고칠 때만 부른다 (저장 뒤 칸을 다시 채우는 것은 해당 없음). 그 칸 문구·폼 오류·「저장했습니다」를 지운다.
const fieldErrors = { name: nameError, businessNo: businessNoError, industry: industryError }
function edit(field) {
  if (field) fieldErrors[field].value = ''
  formError.value = ''
  saved.value = false
}

function pickProvince(value) {
  province.value = value
  district.value = null
  missingRegion.value = null
  edit()
}

function pickDistrict(value) {
  district.value = value
  edit()
}

// 보낼 지역: 목록이 준비되지 않았으면(부르는 중·실패) 불러온 값 그대로, 준비됐으면 두 칸 값을 합친다
// (35번 안내가 뜬 채 고르지 않았으면 두 칸이 비어 null)
function regionToSend() {
  if (props.regionsPhase !== 'ready') return originalRegion.value
  return joinRegion(province.value, district.value)
}

// 폼 오류 문구 (서버 message는 쓰지 않는다)
function failureMessage(error) {
  if (error?.status === 403 && error?.code === 'FORBIDDEN') return FORBIDDEN_ERROR
  if (error?.status === 400 && error?.code === 'INVALID_INPUT') return INVALID_ERROR
  return TRY_LATER
}

// 저장 성공: 응답(GET과 같은 모양)으로 칸을 다시 채우고 헤더 회사명을 응답 name으로 바꾼다
function applySaved(result) {
  name.value = result.name ?? ''
  businessNo.value = formatBusinessNo(result.businessNo)
  savedBusinessNo.value = readBusinessNo(result.businessNo ?? '').value
  industry.value = result.industry ?? ''
  originalRegion.value = result.region ?? null
  licenses.value = readLicenses(result.licenses)
  if (props.regionsPhase === 'ready') {
    const split = splitRegion(originalRegion.value, props.regions)
    province.value = split.province
    district.value = split.district
    missingRegion.value = split.missing ? originalRegion.value : null
  }
  scale.value = result.scale ?? null
  directProduction.value = result.directProduction ?? null
  directProductionItems.value = result.directProductionItems ?? ''
  if (auth.member) auth.setMember({ ...auth.member, companyName: result.name })
}

async function save() {
  if (saving.value) return
  formError.value = ''
  saved.value = false

  // 검사: 오류는 모두 동시에 보이고, 화면 순서(회사명 → 사업자번호 → 업종)의 첫 오류 칸에 포커스한다
  nameError.value = validateSignupCompanyName(name.value) ?? ''
  const business = readBusinessNo(businessNo.value)
  businessNoError.value = business.error ?? ''
  const industryResult = readIndustry(industry.value)
  industryError.value = industryResult.error ?? ''
  if (nameError.value) return nameField.value?.focus()
  if (businessNoError.value) return businessNoField.value?.focus()
  if (industryError.value) return industryField.value?.focus()

  const body = {
    name: name.value.trim(),
    businessNo: business.value,
    region: regionToSend(),
    industry: industryResult.value,
    licenses: licenses.value.map(({ code }) => ({ code })),
    scale: scale.value,
    directProduction: directProduction.value,
    // 앞뒤 공백을 빼고 빈 글이면 null (서버 06.5 3번과 같음)
    directProductionItems: directProductionItems.value.trim() || null,
  }
  // FR-REVIEW-04.11 저장된 번호가 있는데 다른 번호로 바꾸거나 비우면 확인 창을 먼저 띄운다
  if (savedBusinessNo.value && business.value !== savedBusinessNo.value) {
    pendingBody = body
    confirmOpen.value = true
    return
  }
  await send(body)
}

// FR-REVIEW-04.11 「바꾸기」: 창을 닫고 검사를 마친 그 요청을 보낸다
async function confirmChange() {
  confirmOpen.value = false
  const body = pendingBody
  pendingBody = null
  if (body) await send(body)
}

async function send(body) {
  saving.value = true
  let result
  try {
    result = await saveProfile(body)
  } catch (error) {
    if (unmounted) return
    saving.value = false
    // 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다. 그 경우(로그인 상태가 빔)는 문구를 띄우지 않는다.
    // 재발급은 됐는데 다시 보낸 요청이 또 401이면 로그인 상태가 그대로라 일반 실패와 같이 보인다.
    if (error?.status === 401 && !auth.isLoggedIn) return
    // FR-REVIEW-04.7 다른 회사가 쓰는 사업자번호(409)는 폼 오류 대신 그 칸 아래에 보이고 그 칸에 포커스한다
    if (error?.status === 409 && error?.code === 'BUSINESS_NO_DUPLICATED') {
      businessNoError.value = DUPLICATED_BUSINESS_NO_ERROR
      businessNoField.value?.focus()
      return
    }
    formError.value = failureMessage(error)
    return
  }
  // 요청 중에 화면을 떠났으면 칸을 채우지도 이동하지도 않는다 (저장은 그대로 됐다)
  if (unmounted) return
  saving.value = false
  applySaved(result)
  // 가입 직후(from=signup)만 내 조건으로 보낸다. 그 밖은 saved를 올려 보기 화면으로 돌아간다 (FR-USER-03.15 2번, 옛 정한 것 33번 대신)
  if (route?.query?.from === 'signup') router.push('/company/conditions')
  else {
    saved.value = true
    emit('saved', result)
  }
}

defineExpose({ name, businessNo, industry, province, district, missingRegion, originalRegion })
</script>

<template>
  <!-- FR-MYPAGE-01.29 보기 화면과 같은 흰 카드 (v-card는 테두리 · 그림자를 덮어 쓰지 않는다) -->
  <div class="ui-card pa-6">
    <!-- 폼 제출은 쓰지 않는다 (저장은 버튼 클릭으로만 부른다, 정한 것 28번) -->
    <form novalidate @submit.prevent>
      <CompanyFormRow>
        <!-- FR-USER-07.26 개인 회원은 「이름 *」. 회원 종류를 받기 전에는 기업 글자로 자리만 잡고 가린다 -->
        <template #name>
          <label
            for="company-name"
            class="d-block text-body-2 font-weight-medium"
            :class="{ 'company-form__pending': pending }"
          >
            {{ personal ? '이름 *' : '회사명 *' }}
          </label>
        </template>
        <v-text-field
          id="company-name"
          ref="nameField"
          v-model="name"
          type="text"
          variant="outlined"
          density="comfortable"
          hide-details
          autocomplete="off"
          :readonly="saving"
          :error="Boolean(nameError)"
          :aria-invalid="Boolean(nameError)"
          :aria-describedby="nameError ? 'company-name-error' : undefined"
          @update:model-value="edit('name')"
        />
        <p v-if="nameError" id="company-name-error" class="text-caption text-error mt-1 mb-0">
          {{ nameError }}
        </p>
      </CompanyFormRow>
      <CompanyFormRow size="short" :class="{ 'company-form__pending': pending }">
        <template #name>
          <label for="company-business-no" class="d-block text-body-2 font-weight-medium">
            사업자번호 (선택)
          </label>
        </template>
        <v-text-field
          id="company-business-no"
          ref="businessNoField"
          v-model="businessNo"
          type="text"
          placeholder="000-00-00000"
          inputmode="numeric"
          variant="outlined"
          density="comfortable"
          hide-details
          autocomplete="off"
          :readonly="saving"
          :error="Boolean(businessNoError)"
          :aria-invalid="Boolean(businessNoError)"
          :aria-describedby="businessNoError ? 'company-business-no-error' : undefined"
          @update:model-value="edit('businessNo')"
        />
        <p
          v-if="businessNoError"
          id="company-business-no-error"
          class="text-caption text-error mt-1 mb-0"
        >
          {{ businessNoError }}
        </p>
        <UiInfoNote v-if="personal" class="mt-2">개인사업자라면 입력해 주십시오</UiInfoNote>
      </CompanyFormRow>
      <RegionField
        id-base="company-region"
        :province="province"
        :district="district"
        :regions="regions"
        :loading="regionsPhase === 'loading'"
        :failed="regionsPhase === 'error'"
        :retrying="regionsRetrying"
        :missing-region="missingRegion"
        :saved-region="originalRegion"
        :disabled="saving"
        @update:province="pickProvince"
        @update:district="pickDistrict"
        @retry="$emit('retry-regions')"
      />
      <CompanyFormRow>
        <template #name>
          <label for="company-industry" class="d-block text-body-2 font-weight-medium">업종</label>
        </template>
        <v-text-field
          id="company-industry"
          ref="industryField"
          v-model="industry"
          type="text"
          placeholder="예: 소프트웨어 개발"
          variant="outlined"
          density="comfortable"
          hide-details
          autocomplete="off"
          :readonly="saving"
          :error="Boolean(industryError)"
          :aria-invalid="Boolean(industryError)"
          :aria-describedby="industryError ? 'company-industry-error' : undefined"
          @update:model-value="edit('industry')"
        />
        <p
          v-if="industryError"
          id="company-industry-error"
          class="text-caption text-error mt-1 mb-0"
        >
          {{ industryError }}
        </p>
      </CompanyFormRow>
      <LicenseField
        v-model="licenses"
        input-id="company-licenses"
        :disabled="saving"
        @update:model-value="edit()"
      />
      <CompanyExtraFields
        v-model:scale="scale"
        v-model:direct-production="directProduction"
        v-model:direct-production-items="directProductionItems"
        :editable="isOwner"
        :disabled="saving"
        :hide-scale="personal"
        @edit="edit()"
      />
      <!-- 폼 오류는 버튼 위 한 줄. 버튼은 카드 오른쪽 아래, 「저장했습니다」는 그 왼쪽 (360px는 버튼이 가로 꽉 참) -->
      <p v-if="formError" role="alert" class="text-body-2 text-error mt-4 mb-0">{{ formError }}</p>
      <div class="d-flex align-center justify-end flex-wrap ga-3 mt-6">
        <span v-if="saved" role="status" class="text-body-2 text-success">저장했습니다</span>
        <!-- 「취소」: 저장 중에는 막는다. 좁은 화면에서는 글자 폭이고 저장 버튼이 나머지를 채운다 -->
        <v-btn
          v-if="cancelable"
          type="button"
          variant="outlined"
          size="large"
          :disabled="saving"
          @mousedown.prevent
          @click="emit('cancel')"
        >
          취소
        </v-btn>
        <!-- mousedown 기본 동작을 막아 누를 때 입력 칸이 blur되지 않게 한다 (내 조건 화면과 같다) -->
        <v-btn
          type="button"
          color="grey-darken-4"
          size="large"
          :block="smAndDown && !cancelable"
          :style="cancelable && smAndDown ? 'flex: 1 1 0' : undefined"
          :loading="saving"
          @mousedown.prevent
          @click="save"
        >
          저장
        </v-btn>
      </div>
    </form>
    <ConfirmDialog
      v-model="confirmOpen"
      title="사업자번호를 바꾸시겠습니까?"
      message="번호를 바꾸면 확인된 입찰 참가 이력이 모두 지워지고, 리뷰의 입찰 참가 배지도 사라집니다"
      confirm-text="바꾸기"
      cancel-text="취소"
      @confirm="confirmChange"
    />
  </div>
</template>

<style scoped>
/* FR-USER-07.17 회원 종류를 받기 전: 사업자번호 칸 자리만 잡고 가린다 */
.company-form__pending {
  visibility: hidden;
}
</style>
