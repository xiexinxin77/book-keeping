<script setup>
import { onLaunch } from '@dcloudio/uni-app'
import { hasToken } from './api/http'

onLaunch(() => {
  if (!hasToken()) uni.reLaunch({ url: '/pages/login/login' })
})
</script>

<style>
/* 和 Web 共用同一套设计变量 */
@import '../../packages/shared/src/styles/tokens.css';

page {
  background: var(--sj-bg);
  color: var(--sj-ink);
  font-family: var(--sj-font-body);
}
</style>
