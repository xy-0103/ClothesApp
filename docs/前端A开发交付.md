# 前端 A 开发交付与联调契约

负责人：李心怡。分支：feature/lixinyi-outfit-flow。范围依据：分工.md、需求文档1.0.md、接口文档1.0.md。

## 已完成的前端代码

| 分工 | 实现与入口 |
| --- | --- |
| 首页、事件、天气、单次条件 | HomeScreen / ConditionsForm；城市日期校验、室内外、着装要求、手填天气、异步查询及失败降级 |
| 指定、推荐、锁定、替换、手动搭配 | HomeViewModel；提前指定单品、保留其他单品替换、结果理由与穿法、无解提示、手动选择、重新校验有效 ID |
| 叠穿页面 | 内层和外层顺序、加外套、独立锁定/替换/移除；移除会破坏基础组合时拒绝并提示；叠穿生图尚未开放 |
| 本人照片 | 系统文档选图、本机预览、更换/移除、用途与服务方留存确认；没有用户确认不调用 createTryOnJob |
| 预览生命周期 | 提交、排队、生成中、成功、失败、安全重试、取消、超时；draftId/revision/jobId 与本地 epoch 校验 |
| 图片展示和管理 | 本地 URI / 资源加载、加载失败重试、部分入图单品标记、保存到业务层、系统文档导出 PNG、删除确认与失败恢复 |
| 收藏与实际穿戴 | 两套独立提交状态，幂等键、重复点击防护、失败重试；实际日期、最终衣物修改、反馈及是否长期记忆 |
| 导航与主题 | 三个主入口、详情返回、系统返回、切换 tab 保留页面状态、主页刷新衣橱；主题及应用图标 |

## 不属于本分工的实现

王修宇的 ui/wardrobe、ui/profile 未改。刘枭屹的 domain、data、backend 未改。真实天气、推荐、试穿、数据库、云端任务和文件存储仍由 C 实现。

目前应用入口注入 DemoOutfitActions：界面明确标记演示模式。示例推荐只验证选衣约束；预览使用带 DEMO 水印的内置示意图，不是用户本人试穿成果；收藏与穿戴保存在演示进程内。用户主动导出可以得到真实 PNG 文件，但示意图水印不会去除。

因此前端可独立验收，但不能把本 APK 作为真实 AI 服务已完成的产品宣称。叠穿画面只有在 C 确认支持组合后开放；当前确认框明确只提交上装+下装或连衣裙，并排除鞋子、外套和配饰。

## 给 C 的接口

OutfitActions.kt 是临时前端端口，全部 suspend 方法。不取代 C 的共享业务模型；C 提供 Adapter 映射本地用例即可。HomeViewModel 构造接受 OutfitActions，可以通过 ViewModelProvider.Factory 注入。默认构造仅服务演示。

- candidates：返回当前可穿衣物，包含稳定 ID、slot、名称、原图或抠图的本地 imageUri。返回首页调用刷新；删除/不可穿导致旧搭配失效。
- recommend：接收当次条件、lockedIds 和 excludedIds。换某件时其他单品一并锁定，旧单品排除。返回 1–2 个 OutfitProposal（items/reason/tips）及 issues。C 必须将自然语言个人条件与已确认档案映射为推荐约束。
- getWeather：城市、日期；返回天气与更新时间。界面支持失败后手填。当前 UI DTO 为单温度字符串，预报最低/最高温请由 Adapter 格式化或共同扩展 DTO，不能直接传入无法解析的区间温度。
- create/get/cancelTryOnJob：按接口文档映射。create 必须沿用 request.idempotencyKey；transport 重试保留 key，新生成换 key。草稿修订在换衣/换本人照片时递增。C 应遵守协程取消并负责没有拿到 jobId 时的服务端清理。
- TryOnJob.image：将签名 URL 下载为受控本地 URI 后交给前端；前端不请求第三方服务。garmentIds 必须是实际入图的非重复 ID。SUCCESS 不带有效图片/ID 会拒绝显示。
- uploadPolicy：部署时填写实际服务方、用途和留存方式，禁止沿用演示文案。
- saveOutfit / recordWear：使用给定 key 实现幂等，写入共享数据源。实际穿戴按最终衣物及用户确认日期保存；feedback/remember 分开处理。
- savePreview：下载保存到应用本地并返回 URI。deletePreview：清理云端结果及传入的本地保存 URI。导出到用户文档目录的副本由用户管理，不擅自删除。

暂定图片范围仍以接口文档为准（JPEG/PNG、2 MiB、最长边 2048）；原照压缩/大小校验由 C 的图片上传用例统一负责。UI 解码采用采样避免加载超大位图，不能代替上传校验。

## 给 B 的导航约定

ClothesNavigation(model, wardrobe = { B衣橱页() }, profile = { B我的页() })。

主页跳转衣橱或档案直接切 tab，不重建 HomeViewModel。每个 tab 使用 SaveableStateHolder 保留滚动/详情状态。非首页系统返回回首页；首页详情返回条件页，再返回退出。当前两个 B 页面默认显示明确联调占位，不冒充完整实现。

若 B 从收藏打开搭配，可通过共享调用方执行 model.select(OutfitProposal(...))，再切主页；需要自动打开详情的路由参数可在接线时增加。数据不应从 DemoOutfitActions 读取，真实版必须注入 C 的共享数据。

## 测试与运行

HomeViewModelTest 包含异步预览取消/旧响应防护、同键重试、错误修订拒绝、锁定与叠穿、保存失败恢复、记录幂等、无效输入和无效 ID 等测试。构建与 Lint 通过后，按以下设备流程复核：

1. 首页生成 → 打开方案 → 锁定上衣 → 换下装 → 加/移除外套。
2. 选择图片 → 查看原照 → 上传确认 → 等待 → 显示示意图与部分预览 → 保存/导出/删除。
3. 生成中更换单品或取消，再等待，确认无旧图覆盖。
4. 收藏不会增加穿戴；确认实际日期与单品后才记穿戴。
5. 演示工具依次切衣物不足、断网、约束冲突、预览失败、部分预览、保存失败，检查可恢复。
6. 切换 tab 后返回，确认草稿和详情不丢；系统返回顺序正确。

Gradle 共用配置新增 junit 与 kotlinx-coroutines-test，仅供自动测试；AndroidManifest 新增应用图标。没有更改构建版本、包名或权限，请工程初始化负责人合并时审核这些共用改动。

## 本次验收结果

- 2026-12-03：assembleDebug、assembleDebugAndroidTest、lintDebug、testDebugUnitTest 通过。
- 16 项 JVM 状态测试全部通过，0 失败。
- Android 11 / API 30 / Pixel 2 隔离模拟器上，两条 Compose 端到端测试全部通过：搭配锁定与分层、收藏和导航；照片确认、部分预览、保存删除及穿戴隔离。
- 实际启动 MainActivity，检查首页与详情中文、输入框、滚动、底部导航和返回入口。预览使用明确标记的内置测试图，不代表真实生成质量。
- 当前 Lint 无错误；仅保留团队已锁定依赖的新版本提示。未为了消除更新提示升级团队依赖版本。
- 本机已配置 JDK、SDK、Gradle、adb 和独立模拟器；工作区根 build-clothes.ps1 可重复构建。W: 仅为解决 Windows 中文路径的本机映射，不提交到仓库。
- APK：android-app/app/build/outputs/apk/debug/app-debug.apk。
- 真实供应商接口、照片留存、数据库共享及 B 页面需要团队联调，不在本次前端独立验收中假称通过。
