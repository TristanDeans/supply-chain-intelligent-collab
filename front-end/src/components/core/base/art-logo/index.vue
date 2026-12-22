<!-- 系统logo -->
<template>
  <div
    class="linkshu-logo"
    :style="{ width: sizePx, height: sizePx, fontSize: Math.round(sizePx * 0.52) + 'px' }"
  >
    链
  </div>
</template>

<script setup lang="ts">
  defineOptions({ name: 'ArtLogo' })

  interface Props {
    /** logo 大小 */
    size?: number | string
  }

  const props = withDefaults(defineProps<Props>(), {
    size: 36
  })

  const sizePx = computed(() => `${Number(props.size) || 36}px`)
</script>

<style scoped>
  .linkshu-logo {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    border-radius: 26%;
    background: linear-gradient(135deg, var(--el-color-primary), var(--el-color-primary-dark-2, #2563eb));
    color: #fff;
    font-weight: 700;
    line-height: 1;
    letter-spacing: 0;
    box-shadow: 0 4px 12px rgba(64, 100, 255, 0.28);
    user-select: none;
  }
</style>