import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
// Element Plus 暗色模式变量（配合 html.dark 类生效）
import 'element-plus/theme-chalk/dark/css-vars.css'
// Element Plus 主题变量覆盖：主色/圆角与全局 --accent 体系对齐
import './styles/element-theme.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import { loadAllDicts } from './services/dict'

const app = createApp(App)

// 注册所有图标
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(createPinia())
app.use(ElementPlus, { locale: zhCn })
app.use(router)

// 预加载字典数据
void loadAllDicts()

app.mount('#app')
