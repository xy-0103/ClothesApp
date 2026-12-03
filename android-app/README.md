# 衣尽其用 Android 客户端

客户端使用 Kotlin、Java 和 Jetpack Compose。目录按界面、业务逻辑和数据访问划分，便于同一个页面同时使用手机本地数据和云端能力。

## 打开与构建

1. 在 Android Studio 中选择 **Open**，打开仓库下的 `android-app/`。
2. 安装 Android SDK Platform 36，并将项目的 Gradle JDK 设为 JDK 21。等待 Gradle 同步。
3. 选择 `app` 运行配置和模拟器或手机，点击 **Run**。启动页显示「衣尽其用」。

在 Windows PowerShell 中也可从 `android-app/` 运行：

```powershell
.\gradlew.bat :app:assembleDebug
```

APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。项目使用 Gradle 8.13、AGP 8.13.0、Kotlin 2.2.21 和 Compose BOM 2025.10.01。编译与目标 SDK 为 36，最低支持 API 24。依赖版本集中在 `gradle/libs.versions.toml`。

左侧 **Android** 视图按模块和源码类型展示文件。切换到 **Project** 视图查看实际路径。例如 `app → manifests → AndroidManifest.xml` 对应 `app/src/main/AndroidManifest.xml`，`app → kotlin → com.clothesapp → ui` 对应 `app/src/main/kotlin/com/clothesapp/ui/`。`res (generated)` 来自构建，`Gradle Scripts` 汇总不同目录下的构建文件。

## 目录

```text
app/src/main/
├── kotlin/com/clothesapp/
│   ├── ui/
│   │   ├── home/          场合与天气、搭配结果、试穿预览、实际穿戴确认
│   │   ├── wardrobe/      衣橱列表、搜索、筛选、衣物录入和详情
│   │   ├── calendar/      独立日历预留目录
│   │   ├── profile/       个人档案、收藏和实际穿戴历史
│   │   ├── auth/          登录页面预留目录
│   │   ├── navigation/    页面导航
│   │   └── components/    多个页面共用的 Compose 组件
│   ├── domain/
│   │   ├── model/         衣物、个人档案、搭配和穿戴记录等业务模型
│   │   └── usecase/       生成搭配、确认穿戴等跨数据源业务流程
│   └── data/
│       ├── local/
│       │   ├── db/        Room 数据库、实体和 DAO
│       │   └── files/     衣物照片的本地文件管理
│       ├── remote/        应用后端 API 的客户端
│       └── repository/    管理本地读写和远程调用，对上层提供统一入口
├── java/com/clothesapp/domain/rules/
│                          可独立测试的纯业务规则
└── res/
    ├── drawable/          应用内置图标和图片
    └── values/            字符串等 Android 资源
```

## 前端分工

下表的 `ui/` 位于 `app/src/main/kotlin/com/clothesapp/`。A、B 为两位前端同学的分工代号，团队可按人认领。

| 负责人 | 负责目录 | 首版任务 |
| --- | --- | --- |
| 前端 A | `ui/home/`、`ui/navigation/`，负责 `MainActivity.kt` 的应用入口接线 | 首页「帮我搭一套」、场合和天气输入、搭配结果、锁定与替换、试穿发起与状态、收藏和确认实际穿戴。负责首页、衣橱、「我的」之间的导航。 |
| 前端 B | `ui/wardrobe/`、`ui/profile/` | 衣橱列表、筛选、详情、照片选择、衣物录入与编辑、识别标签确认、抠图预览。负责个人档案编辑、收藏列表和实际穿戴历史。 |
| 两人共用 | `ui/components/`、`app/src/main/res/` | A 维护主题和导航共用组件，B 可提交表单和衣物卡片等可复用组件。页面专用组件留在各自目录。 |

1. **首轮用假数据跑通页面。** A 跑通「选场合 → 查看方案 → 替换 → 预览 → 收藏或记穿戴」，覆盖衣物不足、生成失败和更换衣物后显示正确预览。B 跑通「选图 → 确意识别结果 → 保存 → 衣橱列表」，覆盖识别或抠图失败时手动保存，并能编辑档案。
2. **联调时共用业务接口。** 前端负责 Compose、ViewModel、页面状态和用户交互。后端同学落地 `domain/`、`data/` 和仓库根目录的 `backend/`，提供统一业务模型与可替换的数据实现。A 提交的收藏与穿戴记录，由 B 的「我的」页面读取同一份本地数据。按[接口文档 1.0](../docs/接口文档1.0.md)对齐方法和输入输出。
3. **主线完成后实现叠穿。** A 在 `ui/home/` 支持内搭和外套的顺序、锁定与替换，预览图在试穿能力验收后开放。`ui/calendar/` 和 `ui/auth/` 暂作预留。首版范围见[需求文档 1.0](../docs/需求文档1.0.md)。

## 功能调用边界

- 衣橱、个人档案、收藏和实际穿戴记录由本地数据层保存。收藏与实际穿戴确认各有入口。
- 推荐使用当次候选衣物的 ID、属性和搭配条件。App 校验返回的衣物 ID 并显示本地图片。断网或推荐失败时可手动搭配。
- 衣物识别、抠图使用当次选中的图片。本人照片在用户主动发起试穿并确认后上传。各项云端能力都由自有后端转接，见[技术文档 1.0](../docs/技术文档1.0.md)。
