import { createApp } from 'vue'
import { createPinia } from 'pinia'

import { installElementPlus } from './plugins/element-plus'

// Element Plus 暗色模式变量（配合 html.dark 类生效）
import 'element-plus/theme-chalk/dark/css-vars.css'
// 双端共享的浅色/深色主题变量
import './styles/theme-tokens.css'
// Element Plus 主题变量覆盖：主色/圆角与全局 --accent 体系对齐
import './styles/element-theme.css'
import './styles/theme-transition.css'
import './styles/park-controls.css'

import App from './App.vue'
import router from './router'
import { loadAllDicts } from './services/dict'

const app = createApp(App)

app.use(createPinia())
installElementPlus(app)
app.use(router)

// 预加载字典数据
void loadAllDicts().catch(() => { /* App 显示失败状态并提供重试入口。 */ })

app.mount('#app')
