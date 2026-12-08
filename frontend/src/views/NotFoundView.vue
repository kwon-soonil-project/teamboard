<template>
  <div class="page-container">
    <el-result
      icon="warning"
      title="페이지를 찾을 수 없어요"
      sub-title="주소를 다시 확인해 주세요."
    >
      <template #extra>
        <el-button type="primary" @click="$router.push('/')">홈으로</el-button>
      </template>
    </el-result>
  </div>
</template>
