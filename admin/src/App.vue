<template>
  <RouterView />
</template>

<style lang="less">
html,
body {
  margin: 0;
  font-family: 'PingFang SC', 'Microsoft YaHei', system-ui, sans-serif;
  background: #f3f2f8;
}
/* Element Plus 主色换成葡萄紫 */
:root {
  --el-color-primary: #5847e8;
  --el-color-primary-light-3: #8a7ef0;
  --el-color-primary-light-5: #aba3f3;
  --el-color-primary-light-7: #cdc8f8;
  --el-color-primary-light-8: #ddd9fa;
  --el-color-primary-light-9: #eeecfd;
  --el-color-primary-dark-2: #4639ba;
}
</style>
