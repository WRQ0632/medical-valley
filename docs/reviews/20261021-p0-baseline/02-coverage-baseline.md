# 产物二：覆盖率基线

基线：`67d10a2`（见同目录 README）。**本文件的两个子集互不代表；任何数字都不作为项目整体覆盖率引用。**

## 1. 后端（JaCoCo，无数据库子集）

### 运行方式与范围

```
cd medical-valley-server
APP_AI_ENABLED=false APP_AI_MOCK=false \
APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false \
PAGINATION_DB_TEST=false ISOLATION_DB_TEST=false REPAIR_DB_TEST=false APPLY_TASK_DB_TEST=false \
./mvnw clean org.jacoco:jacoco-maven-plugin:0.8.12:prepare-agent \
  test -Dtest='!MedicalValleyServerApplicationTests' \
  org.jacoco:jacoco-maven-plugin:0.8.12:report
```

- 插件版本固定 0.8.12；直接目标调用，未改 `pom.xml`；`clean` 先清除旧产物；pom 中无既有 surefire `argLine`，prepare-agent 的注入不存在参数覆盖问题。
- **范围标识**：无库单元子集。排除 `MedicalValleyServerApplicationTests`（其 `@SpringBootTest` 无门禁、按项目规则需隔离库，本机无 Docker 不具备条件）；DB 门禁测试（`PAGINATION_DB_TEST` 等四开关未开启）按设计跳过。
- 结果：**Tests run: 248, Failures: 0, Errors: 0, Skipped: 53**；BUILD SUCCESS；JaCoCo 分析 218 个类。

### 采集可信性验证（先于任何数字引用）

- 正例（已执行位置应显示覆盖）：`PasswordHasher` 指令覆盖 148/167、分支 11/18 —— 与 `PasswordChangeSessionTest` 等确已执行一致 ✓
- 负例（未执行位置应显示零覆盖）：主类 `MedicalValleyServerApplication` 行 0/3 —— 子集排除了唯一加载它的 `contextLoads`，与预期一致 ✓
- 结论：agent 实际注入测试 JVM，采集与映射可信。

### 数字（无库子集）

总体：**行 1601/3320（48.2%），分支 728/1560（46.7%）**；完全零覆盖类 105 个。未预先排除任何类型（DTO/record/配置类均在分母内）。

按包行覆盖（covered/total）：

| 包 | 覆盖 | 包 | 覆盖 |
|---|---|---|---|
| job | 19/19 (100%) | common | 67/91 (74%) |
| modules.auth | 13/13 (100%) | security | 70/100 (70%) |
| ai.service | 653/943 (69%) | mapper | 34/61 (56%) |
| ai.tool | 170/319 (53%) | config | 35/64 (55%) |
| **service** | **384/1160 (33%)** | controller | 51/282 (18%) |
| service.session | 0/33 (0%) | ai.controller | 12/66 (18%) |

service 包未覆盖最多的类：`SettlementService` 124/159 未覆盖、`ApplyService` 81/81、`RepairService` 69/124、`EnterpriseVerificationService` 58/58、`EnterpriseService` 58/58、`FeedbackService` 49/49、`SpaceService` 47/47。

### 这些数字不代表什么

- 低覆盖集中在 DB 门禁跳过的测试所对应的类（53 项跳过）：`service` 33%、`service.session` 0% 是**子集选择的直接后果**，不能读作"完整套件下这些类没有测试"——CI 完整回归（隔离库）会执行它们，但 CI 不产覆盖率。
- 48.2% 是无库子集的总体数字，不是后端整体覆盖率。**完整套件覆盖率需要隔离库环境，本次不具备，登记为验证盲区。**
- 2026-10-22 复核 Surefire XML：248 为包含跳过的总数，实际执行 195、跳过 53，加排除的 contextLoads 1 项合计 249，与此前 CI 总数一致；原 302 为重复相加，D-10 已关闭。
- 上述复现命令已补显式安全环境约束；并非声称历史执行时已记录这些环境变量。行计数按现存 target/site/jacoco/jacoco.xml 修正为 1601/3320；原文件无固定摘要，历史报告来源无法完全追溯，下一次测量应归档摘要与命令日志。

## 2. 前端（node:test，机制核查结论）

### 测试加载机制（全部 20 个测试文件，grep 核实）

- 绝大多数：`ts.transpileModule`（**无 sourcemap 选项**）→ `data:text/javascript;base64` 动态 import。
- `view-load-errors.test.mjs`：`vm` 求值转译产物，传入**真实文件名**（`evaluate(source, fileURLToPath(url))`，含 `@/` 递归）。
- `permission-config.test.mjs` 等：仅 `readFile` 文本提取，不执行源码。
- 全库无 `sourceURL` / `sourceMappingURL` / `inlineSourceMap` 使用。

### 映射可信性实验（证据）

- **探针**（`/tmp/mv-cov-probe/probe.test.mjs`）：纯 data: URL 无 sourcemap 动态 import → 覆盖率报告**完全不出现该文件**（报告为空，trivial 100%）。
- **实跑** `node --experimental-test-coverage --test tests/*.test.mjs`：报告仅出现 7 个 src 文件（`useListSummary`、`useModelCatalog`、`usePermission`、`useServerList`、`utils/date`、`exportConfirmation`、`exportCsv`）+ 2 个测试辅助文件；机制为 vm 链路的真实文件名。
- **行级矛盾实证**：报告称 `useServerList.ts` 未覆盖行含第 24 行；源码第 24 行为 `const total = ref(0)`，在每次组合式函数实例化时必执行（`server-list.test.mjs` 多次实例化）→ **报告行号是 CommonJS 转译空间（存在头部位移），不是源码行号**。
- 报告总计行 "all files 63.28%" 仅为这 9 个被加载文件的均值。

### 结论与限制登记

1. 现有测试架构下，Node 内建覆盖率**不能产出可信的源文件行级映射**：纯 data: URL 文件不可见；vm 链路可见但行号有位移。
2. src 约 89 个源文件中仅 7 个出现在统计内；Vue SFC、services、stores、router 均无任何测量。
3. 要获得可信覆盖率需改变测试加载方式（统一 vm+filename、转译时注入 sourcemap、或引入支持 Vue 的覆盖率工具链）。**按 P0 定稿：登记为限制，留到下一轮决定，本轮不改测试加载方式。**
4. 前端因此整体登记为**验证盲区**（见处置矩阵），不引用任何百分比。
