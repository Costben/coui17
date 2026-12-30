# 迁移指南

本指南涵盖两种迁移路径：

- **[从 Material Design 3 迁移到 COUI 17](#从-material-design-3-迁移到-coui-17)**：适用于现有 Compose Material 3 应用整体重塑为 ColorOS 17 风格，重点在于架构底座、材质拓扑、密度作用域与设置分组规范，**不能**靠机械改名完成。
- **[从 Miuix 迁移到 COUI 17](#从-miuix-迁移到-coui-17)**：COUI 与 Miuix 共享 API 结构，大部分工作为坐标、包名与符号替换。

---

## 从 Material Design 3 迁移到 COUI 17

将 Material 3 应用迁移到 COUI 17，最容易踩的坑是「只给 Material 组件换了颜色和圆角，或者把 Material `Scaffold` / `TopAppBar` / `IconButton` / 手写 `Row` 留着不动」——结果往往出现**顶栏无模糊、右上角图标无圆钮外框、底栏图文偏上、设置卡片圆角不匹配、分割线伸到图标下方**等一眼违和的问题。

核心原则只有一条：**COUI 底座永远是第一步**。先按规范接好主题色槽、COUI `Scaffold(edgeToEdge = true)`、Backdrop 拓扑与密度作用域，再逐类替换组件。

### 一、迁移前必须查看什么

动手写代码之前，按以下顺序完成文档核对与目标工程盘点：

#### 1. 必读上游 COUI 文档与源码真源

| 必看文件 | 要查清楚的关键内容 |
| :-- | :-- |
| [实现规范](./specification.md) | §一 系统控件标准映射表、§二 三档密度作用域、§三 Backdrop 接线、§四 `Overlay*` / `Window*` 浮层宿主、§五 反相色槽层级、§六 标准页模板、§七 圆角族与六色功能图标、§八 真机校验标准 |
| [踩坑记录](../../pitfalls.md) | 顶栏渐隐带 `extraHeight` 裁剪、`scrollFraction` 默认回退 `1f` 导致顶部常驻阴影、自采样反馈环、`BottomFloatingNavigationBar` 底边距叠加等真实踩坑 |
| [模糊效果](./blur.md) | `LocalBlurEnabled`、`isBlurEnabled()`、`rememberLayerBackdrop { drawRect(pageColor); drawContent() }` 铺底防色块 |
| `Card.kt` / `Component.kt` | 独立卡片（`CornerRadius = 17.dp`, `Weight = 3.0f`）与偏好分组卡片（`GroupCornerRadius = 24.dp`, `GroupWeight = 2.5f`）的区别；`BasicComponent` + `CardListPosition` 自动绘制缩进分割线机制 |
| `HighlightedIconButton.kt` / `TopAppBar.kt` | 顶栏圆钮（40dp 正圆玻璃 + 高光描边）与 `Modifier.couiTopAppBarActionItem()`、`TopAppBarDefaults.ActionMenuItemSpacing` |
| `BottomFloatingNavigationBar.kt` | `modifier` 实际作用于内层 `FloatingCapsuleRow` 的约束、`navigationBarPadding()` 与 `rememberGalleryDensity()` 用法 |

#### 2. 目标工程 6 维基线盘点

在目标项目中先跑一次全局摸底，记录以下 6 类落点文件：

1. **构建与依赖**：Kotlin / Compose / AGP / Gradle 版本、多模块结构（是否有共享 `presentation-core` / `ui-common`）、是否需要 `exclusiveContent` 隔离 `io.github.costben.coui17` 仓库与 `google()` 过滤。
2. **主题入口**：应用级 `Theme` 函数位置（是否支持浅色 / 深色 / AMOLED 纯黑 / Monet 动态取色 / 多内置配色），以及 Android 原生 `themes.xml` 的 `android:windowBackground`。
3. **全局壳层与脚手架**：根导航壳（底部导航栏 / `NavigationRail` / `HorizontalPager` / Navigation 3）以及公共 `Scaffold` 封装位置。
4. **顶栏与搜索/标签栏**：是否封装了统一 `AppBar`、`SearchToolbar`、`TabbedScreen`、溢出菜单 `DropdownMenu`；列表容器是否存在 `Column(Modifier.padding(top = contentPadding.calculateTopPadding()))` 这种会截断内容、阻止列表滚到顶栏下方的布局。
5. **设置页与偏好框架**：是否存在统一 `PreferenceScreen` / `PreferenceWidget` 层（升级这一层往往能一次性迁移全部 10+ 个设置子页）。
6. **高频基础控件与浮层**：`Switch`、`Checkbox`、`RadioButton`、`Slider`、`PullToRefresh`、`AlertDialog`、`ModalBottomSheet`、底部多选操作栏、封面/卡片圆角与图标来源。

---

### 二、需要迁移什么（Material 3 → COUI 17 全量清单）

#### 1. 主题与反相色槽体系

ColorOS 17 是**灰底 + 白卡 + 白弹窗**体系，与 Material 3 / Miuix 的语义槽位存在反相，务必按表映射：

| 语义角色 | COUI 色槽 | 浅色目标 | 深色目标 | 常见误区 |
| :-- | :-- | :-- | :-- | :-- |
| 页面画布 / `Scaffold` / 顶栏铺底 | `COUITheme.colorScheme.surface` | `#F0F1F2`（浅灰） | `#303030`（柔和深灰）；仅 AMOLED 开关为 `#000000` | 误把 `background` 当页面底致浅色变纯白；或直接沿用 `darkColorScheme()` 默认的 `Color.Black` 导致普通深色页和底栏一片死黑 |
| 卡片容器（`Card`） | `COUITheme.colorScheme.surfaceContainer` | `#FFFFFF`（纯白） | `#454545`（深灰卡）；AMOLED 下 `#1AFFFFFF` | Monet 浅色下 MaterialKolor 会给出 `surface` 比 `surfaceContainer` 更亮，需显式保持「浅淡画布 + 纯白卡片」 |
| 卡片内胶囊 / 滑块标签底 | `COUITheme.colorScheme.surfaceContainerHigh` | `#E6E6E6` | `#595959` | 切勿把底部面板里的整张分组卡片涂成 `surfaceContainerHigh` |
| 弹窗 / 底部表单面板底 | `COUITheme.colorScheme.background` | `#FFFFFF` | `#1E1E1E` | **切勿刷灰**，否则弹窗与 BottomSheet 会整体发灰 |
| 分割线 | `COUITheme.colorScheme.dividerLine` | `#1F000000` | `#33FFFFFF` | 用 Material `outline` 会过粗过黑 |

对仍有残留 Material 3 子组件的中大型项目，在 `COUITheme` 内层同步提供桥接后的 `MaterialTheme(colorScheme = bridgedM3Scheme, shapes = CouiShapes)`，并**必须把 `COUITheme` 的 `LocalIndication` 重新透传进去**（否则 Material 会把 `LocalIndication` 覆写成 `ripple()`，导致 `HoldDownInteraction` 与 COUI 压感失效）：

```kotlin
CompositionLocalProvider(
    LocalBlurEnabled provides (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU),
    LocalSquircleEnabled provides true,
) {
    COUITheme(colors = resolvedCouiColors) {
        val couiIndication = LocalIndication.current
        MaterialExpressiveTheme(
            colorScheme = bridgedM3Scheme, // background/surface -> coui.surface; surfaceContainer -> coui.surfaceContainer
            shapes = CouiShapes,
        ) {
            CompositionLocalProvider(LocalIndication provides couiIndication) {
                content()
            }
        }
    }
}
```

#### 2. `Scaffold`、`edgeToEdge` 与毛玻璃 Backdrop 拓扑

**顶栏没有模糊的最常见根因**：仍在使用 `androidx.compose.material3.Scaffold`，导致 COUI 内部的 `LocalEdgeToEdge.current` 为 `false`，`AppBarBlurOverlay` / `TopAppBar(gradientGlass = true)` 直接静默退化为无模糊普通容器！

必须做到以下 5 点：

1. **脚手架换为 COUI `Scaffold(edgeToEdge = true)`**：自动提供 `LocalEdgeToEdge = true` 与 `COUIPopupHost`（`OverlayListPopup` / `OverlayDialog` / `OverlayBottomSheet` 依赖它渲染，**禁止传空 `popupHost = {}`**）。
2. **录制层与采样方严格兄弟隔离**：
   - `val pageBackdrop = rememberLayerBackdrop { drawRect(containerColor); drawContent() }`（必须先铺不透明底色，否则空区会扩散色块）；
   - 正文内容外挂 `Modifier.layerBackdrop(pageBackdrop)`；
   - `CompositionLocalProvider(LocalBackdrop provides pageBackdrop)` 只包 `topBar` / `bottomBar` / `floatingActionButton`。
3. **双 Backdrop 隔离**：外层主框架底栏持有一个 `homeBackdrop`（挂在 `NavigatorDisplay` / `HorizontalPager` 外层），每个子页 `Scaffold` 持有自己独立的 `pageBackdrop` 供本页顶栏采样；严禁把同一个 `LayerBackdrop` 挂在多个节点上。
4. **内容必须真正滚到顶栏与底栏背后**：列表通过 `contentPadding` 消费顶栏高度与 `LocalHomeBottomBarPadding`，**严禁**在外层 `Column` 上写 `Modifier.padding(top = contentPadding.calculateTopPadding())` 把列表截在顶栏下面（否则永远滚不到顶栏背后，也就看不到模糊）。
5. **两行顶栏共用同一条 `AppBarBlurOverlay`**：带 `TabRowWithContour` 或 `ChipTabGroup` 的页面，把第二行放进顶栏的 `bottomContent` 并使用 `AppBarBlurOverlayDefaults.TwoRowExtraHeight`，不要给第二行单独套第二层模糊。

#### 3. 顶栏与右上角图标按钮

| Material 3 旧写法 | COUI 17 标准写法 | 关键避坑 |
| :-- | :-- | :-- |
| `androidx.compose.material3.TopAppBar` | `TopAppBar(gradientGlass = true)` / `SmallTopAppBar(gradientGlass = true)`，或自定义栏体包 `AppBarBlurOverlay(scrollFraction = ...)` | 必须接入 `scrollBehavior` / 列表滚动量驱动 `scrollFraction`（顶部静止为 `0f` 干净无阴影，滚动经 `AppBarBlurOverlayDefaults.scrollAlpha` 渐显）；多选态（`isActionMode`）与阅读器顶栏同样走 `AppBarBlurOverlay(backgroundColor = null)`，**不要回退实色灰遮罩**；切勿把 `AppBarBlurOverlay` 放在固定高度 `Box` 里用 `matchParentSize()` 裁掉 `extraHeight` 渐隐带 |
| `IconButton`（裸图标无背景） | `HighlightedIconButton(modifier = Modifier.couiTopAppBarActionItem())` | 40dp 正圆玻璃按钮，自带高光描边、光晕投影与按压缩放；相邻按钮间距用 `TopAppBarDefaults.ActionMenuItemSpacing`（10dp） |
| 顶栏密度不区分 | 一级主 Tab 操作键包 `LocalDensity provides rememberGalleryDensity()`；二级设置页保持默认应用密度 | 主 Tab 按钮为 `141px`（相册密度），二级设置页为 `155px`（应用密度），切勿把外层 `padding`/`align` 放进相册密度作用域 |
| `DropdownMenu` + `DropdownMenuItem` | `OverlayListPopup(alignment = PopupPositionProvider.Align.End)` + `ListPopupColumn` + `DropdownImpl(role = Role.Button, groupKey = ...)` | 同一分组内的菜单项传**统一 `groupKey`**，避免每项之间刷满多余分割线；保留默认几何参数与面板物理密度换算，勿覆写 `minWidth` |
| 标题用 `sp` 随系统字体缩放 | 一级页大标题 `32dp`（折叠 `24dp`），二级页 `18dp`、`FontWeight(550)` | 顶栏标题按固定 `dp` 换算 `toSp()`，不随系统字体缩放 |

#### 4. 底部悬浮导航栏（`BottomFloatingNavigationBar`）

**底栏图标和文字明显偏上的根因**：`BottomFloatingNavigationBar(modifier = ...)` 会把 `modifier` 传给内层 `FloatingCapsuleRow`，而胶囊底板 `CapsuleMaterial` 使用 `Modifier.matchParentSize()`。一旦把 `.padding(bottom = navigationBarPadding())` 或 `.fillMaxWidth()` 直接写在 `BottomFloatingNavigationBar` 上，胶囊会被多撑高 `8dp`、宽度被拉满整屏，且图标与文字整体向上偏移 `8dp`！

正确模板：

```kotlin
val navBarBottomPadding = BottomFloatingNavigationBarDefaults.navigationBarPadding()
Box(
    modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .padding(bottom = navBarBottomPadding), // 定位与底边距留在外层应用密度
) {
    CompositionLocalProvider(
        LocalBackdrop provides activeHomeBackdrop,
        LocalDensity provides rememberGalleryDensity(), // 本体进相册密度
    ) {
        BottomFloatingNavigationBar { // 严禁传 fillMaxWidth() 或 padding()
            tabs.forEach { tab ->
                BottomFloatingNavigationBarItem(
                    selected = selected,
                    onClick = onClick,
                    label = tab.title,
                    redDot = if (count > 0) BottomFloatingRedDot.Count(count) else null,
                    icon = tab.icon,
                    selectedIcon = tab.selectedIcon,
                )
            }
        }
    }
}
```

补充约束：
- 底边距统一用 `BottomFloatingNavigationBarDefaults.navigationBarPadding()`，**禁止**再叠加 `Modifier.navigationBarsPadding()`。
- **输入法弹出避让**：在 `HomeScreen` 监听 `WindowInsets.ime`，键盘展开时收起底栏，防止底栏被顶到屏幕正中。
- **收起/多选切换只做位移、不做 alpha 淡入淡出与条件销毁**：`AnimatedVisibility(fadeIn/fadeOut)` 会让 `BottomBarMaterialView` 在滑入/滑出瞬间失去平台毛玻璃材质，条件 `if (visible)` 卸载更易造成恢复后材质彻底丢失；统一保持组件挂载并用 `offset` 动画收放。
- 通过 `LocalHomeBottomBarPadding`（如 `88.dp + navBarBottomPadding`，多选隐藏底栏时动画归 `0.dp`）为列表补足底部滚动余量，并在子 `Scaffold` 内清零防止嵌套双倍留白。
- 平板大屏切换为 COUI `NavigationRail`。

#### 5. 设置页、分组卡片与分割线

**设置圆角不匹配 + 分割线伸到图标下方的根因**：
1. 直接调用 `Card()` 会采用独立卡片的默认参数（`CornerRadius = 17.dp`, `Weight = 3.0f`），而非 ColorOS 17 设置分组卡片的 `24.dp / Lp 2.5`。
2. 手写 `Row` + 手动插 `HorizontalDivider(Modifier.padding(horizontal = 16.dp))` 会让带图标行的分割线从 `16dp` 开始，直接穿到左侧 24dp 图标下方。

标准做法：

```kotlin
SmallTitle(text = groupTitle) // 标题后不额外加 Spacer
Card(
    modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
    cornerRadius = CardDefaults.GroupCornerRadius, // 24.dp
    weight = CardDefaults.GroupWeight,             // Lp 2.5
    insideMargin = PaddingValues(0.dp),            // BasicComponent / *Preference 自带内边距，勿叠加
) {
    items.forEachIndexed { idx, item ->
        val pos = cardListPositionOf(idx, items.size)
        ArrowPreference( // 或 SwitchPreference / CheckboxPreference / BasicComponent
            title = item.title,
            summary = item.summary,
            startAction = { Icon(item.icon, contentDescription = null, tint = semanticTint, modifier = Modifier.size(24.dp)) },
            cardListPosition = pos, // 自动绘制对齐标题左缘的 0.33dp 分割线 + 首尾 2dp 留白
            onClick = item.onClick,
        )
    }
}
Spacer(modifier = Modifier.height(16.dp)) // 组间 16dp 间距归属卡片下方
```

要点：
- **严禁在已传 `cardListPosition` 的行之间再手插 `HorizontalDivider`**。
- **组卡内容列补充 `SquircleShape` 裁剪**：Android 端 `Card` 默认用外接圆角近似做硬件裁剪，若首/尾行或单行卡的 `COUIIndication` 按压/长按置灰铺满整行，会在四角溢出 3–5px；在组卡内部内容列加 `Modifier.clip(SquircleShape(CardDefaults.GroupCornerRadius, squircleEnabled = isSquircleEnabled(), weight = CardDefaults.GroupWeight))`（保持默认 `capsuleCircleBlend = true` 以匹配单行卡着色器圆弧过渡）即可与卡片轮廓逐像素对齐。
- 若使用自定义 `BasicComponent`（如嵌入分段条/预览列表），内容无需再加外层 `horizontal = 16.dp` 造成双重缩进。
- 一级设置/「更多」页图标配色参考 [实现规范 §7.5](./specification.md#_5-设置与一级入口图标功能色规范) 的 6 色功能语义体系（蓝/橙/黄/绿/红/中性灰，亮暗双套值）。

#### 6. 其余常用组件对照表

| Material 3 组件 | COUI 17 对应组件 | 迁移注意事项 |
| :-- | :-- | :-- |
| `PrimaryTabRow` / `SegmentedButtonRow` | 顶栏：`TabRowWithContour(backdrop = LocalBackdrop.current)`；底部面板：`TabRowWithContour` 实心样式（`opaqueTabRowColors` + `backdrop = null` + `containerStroke` + `indicatorStroke`） | 顶栏不传 `backdrop` 会静默退化为平面无高光；底部面板改用实心样式避免玻璃叠加杂乱 |
| `PrimaryScrollableTabRow` / 分类筛选条 | `ChipTabGroup` + `ChipTabData(label, count)` | 自带两端渐隐与选中浮起投影 |
| `Switch` | `io.github.suqi8.coui.kmp.basic.Switch` / `SwitchPreference` | 设置行优先直接用 `SwitchPreference` |
| `Checkbox` | `io.github.suqi8.coui.kmp.basic.Checkbox` / `CheckboxPreference` | 参数为 `state: ToggleableState` 与 `onClick: (() -> Unit)?`，不是 `checked: Boolean`；底部面板筛选项推荐文字左对齐 + 复选框右置 |
| `RadioButton` | `io.github.suqi8.coui.kmp.basic.RadioButton` | 单选列表/面板分组优先收为 Dropdown 行，避免堆砌大段平铺标签页 |
| `Slider` | `io.github.suqi8.coui.kmp.basic.Slider` | 原生 20dp 粗轨与按压放大手感；配合进度浮岛直接嵌进 `BottomFloatingCapsule`，禁止用 `material3.Slider` 搭配自绘矩形底 |
| `PullToRefreshBox` | `PullToRefresh` + `rememberPullToRefreshState()` | 传 `contentPadding = padding` 让刷新球停在顶栏下方；提示胶囊避让底栏，不要被底栏挡住；带封面模糊背板的详情页需将背板锚在 `y = 0` 顶部并随下拉位移延伸，勿放进 `LazyColumn` 首项被一起下推留白 |
| `ElevatedCard` / 独立卡片 | `Card(insideMargin = PaddingValues(16.dp))` | 默认 `insideMargin` 为 `0.dp`，自拼内容必须显式传内边距；默认 `17dp / Lp 3.0` |
| `AlertDialog` | `WindowAlertDialog` / `OverlayDialog` / `SquircleShape(28.dp)` | `OverlayDialog` 不自带内容内边距，需自行包 `24.dp` |
| `ModalBottomSheet` | `OverlayBottomSheet` / `WindowBottomSheet` | 靠父级 `COUIPopupHost` 提供 `LocalBackdrop` 渲染半透明毛玻璃底；内部卡片维持 `CardDefaults.defaultColors()` 纯白，卡片内控件/胶囊用 `surfaceContainerHigh` |
| `OutlinedTextField` / 填表单 | `InputView`（页面/弹窗卡片输入）/ `TopAppBarSearchBar` | **禁止**在 ColorOS 17 新表单中再用 `TextFieldMode.Rectangle` 细线框或裸细底线；搜索点击就在顶栏原地平滑展开 |
| 右侧拖动滚动条 | `VerticalScrollBar` + `rememberScrollBarAdapter` | `coui-ui` 已内置支持列表与设置页快速拖拽，勿手写 Material `Scrollbar` |
| `FloatingActionButton` / 独立圆钮 | `BottomFloatingAccessoryBall` / COUI `FloatingActionButton` | 进度切章圆钮、主浮动圆球复用 `BottomFloatingAccessoryBall` 与底栏共用平台材质，勿自绘高斯背景 |
| 文件路径 / 格式角标 / 空态 | `BreadcrumbBar` / `TagView` / `EmptyState` | 顶栏下方只保留单行「左源下拉 + 透明底纯文字 `BreadcrumbBar`」，不要三行胶囊叠罗汉 |
| 列表分组标题 | `SmallTitle` | 12sp Medium、`onBackgroundVariant`，下方紧贴卡片不加 Spacer |

#### 7. COUI 17 当前库侧不完善点与实操避坑（完整复盘）

以下基于大型 Material 3 应用（Mihon COUI，含书架/详情/阅读器/本地与 WebDAV·SMB 文件浏览/全量设置页）完整 60 轮真机打磨沉淀，集中列出 **COUI 17 库侧仍存在的不完善/机制限制** 与 **业务侧必须落地的工程收口**：

##### 7.1 COUI 17 库侧当前不完善点与业务规避对照表

| 领域 | 库侧现状 / 不完善之处 | 真实表现 | 业务侧当前规避方案 |
| :-- | :-- | :-- | :-- |
| `Card` Android 硬件圆角裁剪 | `SquircleBackground` 在 Android 端用 `squircleHardwareClipRadius` 圆弧近似裁剪子内容，外肩比 Lp-2.5 超椭圆宽 3–5px | 组卡首尾行或 52dp 单行卡按压/长按置灰时，四角向外露出暗色月牙边 | 组卡内部内容列加 `Modifier.clip(SquircleShape(CardDefaults.GroupCornerRadius, squircleEnabled = isSquircleEnabled(), weight = CardDefaults.GroupWeight))`（**保持默认 `capsuleCircleBlend = true`**，勿设为 `false`） |
| `DropdownPositionProvider` 定位 | `ListPopupDefaults.DropdownPositionProvider` 无视 `alignment` 参数，恒对锚点横向居中 | 全宽设置行传 `Align.End` 时，弹出菜单漂在屏幕正中 | 优先使用带 `preciseClickAnchor` 的 `OverlayDropdownPreference`；自建行将锚点 `Box` 收紧到右侧值+箭头并配合 `clickSelectMenuPositionProvider(...)` / `ContextMenuPositionProvider` |
| 混合主题 `LocalIndication` 覆写 | `COUITheme` 与 `MaterialTheme` / `MaterialExpressiveTheme` 混用时，后者会静默覆盖 `LocalIndication` 为 `ripple()` | 自建可点击行退回水波纹，且 `HoldDownInteraction.HoldDown()` 完全失效（弹窗打开时行不保持置灰） | 在 `COUITheme` 中暂存 `couiIndication = LocalIndication.current` 并在 Material 主题内重新 `LocalIndication provides couiIndication`，自定义下拉行随展开态发射 `HoldDown` / `Release` |
| `TabRowWithContour` 预设缺口 | 顶栏玻璃态默认 `backdrop = null` 易静默变平；底部面板「实心（Solid）」样式无一行工厂函数 | 浏览页顶栏易漏模糊高光；面板内实心样式需手动拼 4 组参数 | 顶栏显式传 `backdrop = LocalBackdrop.current`；底部面板按 Demo 传入 `opaqueTabRowColors(selectedBackgroundColor = if (isDark) Color(0xFF5D5D5D) else Color(0xFFF6F7F7))`、`backdrop = null`、`containerStroke(isDark)`、`indicatorStroke(isDark)` |
| `darkColorScheme()` 深色底色 | 默认 `surface = Color.Black`，无独立的「ColorOS 柔和深灰」预设 | 默认深色模式下页面与底栏一片死黑，与微博/酷安/BiliCO 观感不符 | 业务主题将普通深色覆写为 `surface = #303030`、`surfaceContainer = #454545`、`surfaceContainerHigh = #595959`，仅在显式 AMOLED 纯黑开关下使用 `#000000` |
| `BottomFloatingNavigationBar` `modifier` 落点 | `modifier` 透传到内层 `FloatingCapsuleRow` 而非外层定位壳；卸载重建仍建议避免 | 直接传 `padding(bottom = ...)` 或 `fillMaxWidth()` 会拉高胶囊导致图文偏上；`fadeIn`/`if (visible)` 易闪透明 | 定位与底边距放在外层应用密度 `Box`，本体裸挂进 `rememberGalleryDensity()`；显隐只做 `offset` 动画并监听 `WindowInsets.ime` |
| `PullToRefresh` 与顶部封面背板 | `PullToRefresh` 整体下推列表内容，无顶部背景钉死能力 | 漫画/媒体详情页下拉刷新时，封面模糊剪影随首项下移，顶部露出整条纯色空白 | 将模糊背板抽离到 `PullRefresh` 外部锚定于 `y = 0`，监听列表 `positionInParent().y` 动态延伸背板高度 |
| ColorOS 17 预测性返回 OS 限制 | `coui-nav` 未自动清除 ColorOS 17.0.1 `ViewRootImpl` 置位的 `PRIVATE_FLAG_APP_PROGRESS_GENERATION_ALLOWED` (`0x80`) | 边缘侧滑仅震动、画面冻结不跟手，松手后瞬跳 | 在 `BaseActivity.onAttachedToWindow()` 的 `window.decorView.post` 中调用 `windowManager.updateViewLayout(window.decorView, window.attributes)`；`targetSdk = 37` + `enableOnBackInvokedCallback="true"` |
| 缺失过渡背板与液态玻璃 Toast 封装 | 库侧尚未内置带羽化/全屏超椭圆裁切的卡片展开模糊背板与避让底栏的液态玻璃 Snackbar | 详情页返回时底层缩小模糊画面露直角黑边；下拉刷新提示被底栏遮挡 | 业务侧封装 `featheredCardExpandBackdrop`（两级降采样模糊 + 四边羽化 + 全屏 `SquircleShape` 裁剪）与抬升于 `LocalHomeBottomBarPadding` 之上的 `CouiSnackbarHost` |
| `DropdownImpl` 未选中项尾宽与菜单分割线 | 仅选中排序项带 `hint` 箭头时会引起弹窗宽幅轻微跳动；未传统一 `groupKey` 时每项间自动画分割线 | 切换排序选项时菜单宽度跳变；「更多」菜单充满密集横线 | 未选中排序项在 `hint` 留 `Spacer(18.dp)` 占位；普通溢出菜单统一传入相同 `groupKey` |
| `COUIPopupHost` 依赖与 `OverlayDialog` 零内边距 | `OverlayBottomSheet` 默认挂根 `COUIPopupHost`；`OverlayDialog` 故意不带正文内边距 | 根壳漏传 `LocalBackdrop` 致面板全白；弹窗正文直接贴边 | 根 `Scaffold` 对主体挂 `layerBackdrop(rootBackdrop)` 并传给 `COUIPopupHost()`；统一封装应用级 `AppDialog` 包 `24.dp` 内容留白 |

*(注：本轮已在 `coui-ui` 库侧直接补齐并修复的项包括：上游 ColorOS 17 `VerticalScrollBar` 迁入、`BottomSheetContentLayout` + `OverlayListPopup`/`OverlayCascadingListPopup` 的 `LocalOverlayPopupBackdrop` 嵌套防穿透模糊、面板头部 `LocalCouiToolbarBackdrop` 供给、`DropdownImpl` `hint + indicator` 右缘合组防箭头漂移、`BottomBarMaterialView` 附着重绑修复，以及共享平台材质的 `BottomFloatingCapsule` 与 `BottomFloatingAccessoryBall`。)*

##### 7.2 典型实操踩坑与工程收口

1. **浮层宿主 `COUIPopupHost` 缺失根 `Backdrop`，导致底部面板退化发白且卡片对比反转**
   - `OverlayBottomSheet` 与 `OverlayDialog` 默认 `renderInRootScaffold = true`，真实组合在根 `Scaffold` 的 `COUIPopupHost` 槽位内。若根界面只给 `topBar` / `bottomBar` 传了 `LocalBackdrop`，却漏掉用 `CompositionLocalProvider(LocalBackdrop provides rootBackdrop) { COUIPopupHost() }`（并给页面主体套 `Modifier.layerBackdrop(rootBackdrop)`），全应用所有底部面板都会退化为实心纯白板。
   - 同时切忌因此将面板内分组卡片 `colors` 改写成 `surfaceContainerHigh` 灰底：正确层级始终是**外部根页面提供透出底色的半透明毛玻璃面板 + 卡片本身保持 `CardDefaults.defaultColors()` 纯白 + 卡片内单选胶囊/数值胶囊使用 `surfaceContainerHigh`**。
   - **防止打开顶栏「更多」菜单时底栏闪一帧透明**：避免用根 `layerBackdrop` 把主导航与底栏绑在同一消费切换边界上，确保 `hasConsumers` 首次翻转为 `true` 时不触发底栏离屏重建闪烁。

2. **`OverlayBottomSheet` 内部再弹 `OverlayListPopup` 时模糊穿透面板、居中漂移与行未保持灰态**
   - **模糊穿透**：`coui-ui` 现已在 `BottomSheetContentLayout` 用 `rememberLayeredBackdrop` 录制包含遮罩、面板与白卡的 `sheetPopupBackdrop`，经 `LocalOverlayPopupBackdrop` 优先供给嵌套弹窗采样。
   - **弹出居中**：自建下拉行必须把弹窗锚点收紧至右侧值与箭头 `Box`，并配合 `clickSelectMenuPositionProvider(ClickSelectMenuDefaults.placementOf(...))` 或 `ContextMenuPositionProvider` 让 `Align.End` / `Align.Start` / `Align.TopEnd` 真正对齐触发控件。
   - **行置灰与角裁剪**：在 `COUITheme { MaterialExpressiveTheme { ... } }` 中恢复 `LocalIndication`，下拉行发射 `HoldDownInteraction.HoldDown()` / `Release`，同时组卡内部列补 `SquircleShape(CardDefaults.GroupCornerRadius, squircleEnabled, weight = CardDefaults.GroupWeight)` 裁剪。

3. **底部面板右上角 `⋮` 按钮出现双重模糊晕圈 & 面板行字号不一致**
   - 若直接手动缩小尺寸或外包描边/背景来绕过 `HighlightedIconButton(modifier = Modifier.couiTopAppBarActionItem())`，会破坏 `TopAppBarButton` 原生玻璃材质路径。直接复用标准的 `40dp` `HighlightedIconButton`（由 `BottomSheetContentLayout` 提供的纯面板底图 `LocalCouiToolbarBackdrop` 驱动即可实现与顶栏一致的边缘光晕与点击反馈），并统一使用 `textStyles.title4`（标题）、`textStyles.headline1`（行标题）与 `textStyles.body2`（行右值）三档字号。

4. **原生平台材质底栏（`BottomBarMaterialView`）因条件销毁永久变透明，与阅读器/进度条材质割裂**
   - **切勿用 `if (barVisible)` 销毁重构 `BottomFloatingNavigationBar` / `BottomFloatingAccessoryNavigationBar`**（例如在阅读器设置切至「滤镜」回调隐藏底栏时）：统一保持视图挂载，用动画 `offset` + `clearAndSetSemantics` 收起/展开。
   - 页码胶囊与独立切章圆钮统一使用 `BottomFloatingCapsule` 与 `BottomFloatingAccessoryBall`，直接共享同一套系统材质、高光边缘与焦散阴影，避免自绘 `Box + textureBlur` 造成材质割裂。

5. **表单、搜索框与多行顶栏误用**
   - **禁用细线框表单**：`TextFieldMode.Rectangle` 或裸底线仅用于老样式兼容，新表单（服务器配置、参数弹窗等）统一用无描边圆角卡片 `InputView`。
   - **就地展开搜索**：主列表搜索按钮应常驻挂载 `TopAppBarSearchBar` 原地平滑变形展开（配合 `FocusRequester` 自动弹出键盘与右侧「取消」键），禁止用条件分支硬切两个组件或单独跳转到额外搜索页。
   - **多行胶囊精简**：浏览/筛选页禁止出现「分段标签 + 来源切换 + 灰底 `BreadcrumbBar`」三排叠罗汉；合并为单行「左置源下拉按钮 + 无底框 `Color.Transparent` 纯文本 `BreadcrumbBar`」，并由 `AppBarBlurOverlay` 统一承接顶栏模糊。

6. **导航层级动画、一镜到底、ColorOS 17 预测性返回与系统权限**
   - **层级与圆角裁剪**：同级主 Tab 切换应改用 `HorizontalPager` 水平左右滑动，不可复用上下级缩放退场动效；内嵌 `BackHandler` 必须按顶层路由门控，防止截胡二级页返回；列表封面进入详情配合共享元素一镜到底展开，底层缩放模糊背板加羽化与全屏 `SquircleShape` 裁剪。
   - **ColorOS 17 `onBackProgressed` 截断修复（必加）** + 转场节奏统一（`ROUTE_SLIDE_MILLIS = 320`、`CubicBezierEasing(0.3f, 0f, 0.1f, 1f)`、`-25%` 视差与 `predictiveBackBackgroundScrim`）：
     ```kotlin
     override fun onAttachedToWindow() {
         super.onAttachedToWindow()
         window.decorView.post {
             if (!isDestroyed && window.decorView.isAttachedToWindow) {
                 windowManager.updateViewLayout(window.decorView, window.attributes)
             }
         }
     }
     ```
     （原理：消除 `ViewRootImpl.setView` 在 ColorOS 17 `DecorView` 上置位的 `PRIVATE_FLAG_APP_PROGRESS_GENERATION_ALLOWED` (`0x80`)，让 `WindowOnBackInvokedDispatcher` 正常连续派发跟手进度事件，避免出现“只有震动、画面不动、松手瞬跳”的现象；另注意非 ADB 安装渠道在部分 ColorOS 17 机型上需确认 `settings secure debug_package`。）
   - **权限与工程细节**：「更多」等一级列表图标统一升级为 COUI 双色面性分段透明风格；「关于」页面补齐 COUI 17 / COUI-Kit / 上游仓库开源归属，更新日志面板底部动作键留出导航栏安全区；在 Android 17（`SDK 37`）涉及局域网发现/WebDAV/SMB 时显式声明并运行时申请 `ACCESS_LOCAL_NETWORK`；真机测试全程使用 `adb install -r --no-incremental` 覆盖安装以保留用户数据。

---

### 三、迁移验收体系（静态审计 + 实机复核）

迁移是否真正完成，**以真机视觉与交互验收为准，绝不以「编译通过」为准**。按以下三阶段逐项勾选：

#### 阶段 1：静态代码门禁（先扫干净残留 Material 控件与典型误用）

在业务代码目录运行以下检查，逐条确认无遗漏（刻意保留兼容的除外）：

```bash
# 1. 排查残留 Material 3 顶栏、底栏、开关、分段条与手写分割线
grep -rnE "material3\.(TopAppBar|IconButton|Switch|Checkbox|RadioButton|Slider|NavigationBar|PrimaryTabRow|PrimaryScrollableTabRow|SingleChoiceSegmentedButtonRow|MultiChoiceSegmentedButtonRow|HorizontalDivider)" app/src/ presentation-core/src/

# 2. 排查 BottomFloatingNavigationBar 误传 modifier（导致图文偏上 / 胶囊拉满）与条件销毁失活
grep -rn "BottomFloatingNavigationBar(" app/src/ -A 4

# 3. 排查设置分组卡片是否漏传 GroupCornerRadius / GroupWeight 或漏传 cardListPosition
grep -rn "Card(" app/src/ -A 6
grep -rn "cardListPosition" app/src/

# 4. 排查残留 Rectangle 细线框表单及根 Scaffold COUIPopupHost 的 LocalBackdrop 注入
grep -rn "TextFieldMode.Rectangle" app/src/ presentation-core/src/
grep -rn "COUIPopupHost" app/src/

# 5. 排查 OverlayListPopup 是否在全宽行传 Align.End 却遗漏 alignment 感知的 PopupPositionProvider
grep -rn "OverlayListPopup(" app/src/ presentation-core/src/ -A 5
```

#### 阶段 2：四态主题与动态交互检查

- [ ] **默认浅色**：页面画布 `#F0F1F2`、卡片纯白 `#FFFFFF`、弹窗纯白 `#FFFFFF`、底部面板为透出底层色的半透明毛玻璃（其上分组卡片保持纯白、`surfaceContainerHigh` 灰胶囊清晰对比）。
- [ ] **默认深色 & AMOLED 纯黑**：页面底深黑/深灰、卡片略提亮可见轮廓、弹窗不透底不发灰、分割线清晰不刺眼。
- [ ] **莫奈动态取色（浅色 & 深色）**：浅色下卡片仍高于画布（纯白浮于淡莫奈底），强调色随壁纸生效。
- [ ] **顶栏滚动毛玻璃**：列表位于最顶部时顶栏干净无阴影；向下滚动后文字/封面从顶栏背后穿过并呈现平滑渐进模糊，下沿无硬切接缝、无黑块闪烁；搜索图标就地动画展开带取消键。
- [ ] **底栏保活与穿透显隐**：阅读器/滤镜页隐藏再恢复底栏时胶囊材质、实时模糊与高光依然完好；列表最后一项可完整滚出悬浮胶囊上方，进度胶囊与切章圆钮与底栏材质一致。
- [ ] **嵌套浮层不穿透、定位不居中**：在 `OverlayBottomSheet` 内点击下拉项或右上角 `⋮` 时，弹出菜单必须**模糊面板与其上的纯白卡片**（禁止穿透显示面板背后底层页面色彩），且菜单靠触发值/图标端对齐展开（不飘在屏幕正中），排序指示箭头在短长文案下右缘对齐不跳宽。
- [ ] **预测性返回与一镜到底**：开启预测性返回后侧滑只震不动的现象消除，底层缩放模糊层完整具备圆角裁剪；同级主 Tab 水平滑动、详情页封面一镜到底展开自然。

#### 阶段 3：真机截图与像素验收清单（参照机 OnePlus PLK110 / PKT110，ColorOS 17）

- [ ] **双密度适配（`560dpi` + `wm density 620` ~328dp）**：在标准密度与高显示缩放（`620dpi`）下核对详情页按钮组、面板标签与长文案，确认无截断（如 `Web VI...`）、无折行挤压。
- [ ] **顶栏按钮**：返回键与右上角操作键均为 40dp 正圆玻璃圆钮（带淡描边与柔和光晕），主 Tab 页约 `141px`（相册密度）、二级设置页约 `155px`（应用密度），多选态与阅读器顶栏同样无实色灰罩、无裸图标。
- [ ] **底栏胶囊与输入法避让**：高度 `56dp`（相册密度约 `198px`），**图标与文字在胶囊内垂直居中**，底部距屏底约 `24dp`（手势导航），无偏上、无贴底、无横向拉满；输入法弹出时自动隐藏；打开顶栏「更多」菜单与阅读器滤镜切换后均不闪透明。
- [ ] **设置分组卡片、长按置灰与 1px 圆角采样**：圆角为 `24dp` 超椭圆（`CardDefaults.GroupCornerRadius` / `GroupWeight`）；带图标行的分割线**起点与标题文字左边缘齐平，绝不伸到图标下方**；弹窗打开时触发行稳定保持 `[224,224,224]`（浅色）/ `[106,106,106]`（深色）且关闭后复原，单行卡与多行卡四角 1px 曲线采样呈单调过渡，零外溢暗月牙。
- [ ] **面板实心分段栏 vs 顶栏玻璃分段栏**：底部面板内分段栏呈实心轨 `#E2E3E4`/`#353535` + 滑块 `#F6F7F7`/`#5D5D5D`（无底层模糊穿透）；顶栏（如「浏览」）分段栏保持毛玻璃透明高光与高光描边。
- [ ] **下拉刷新封面连续性**：详情页下拉过程中采样 `y = 0` 至内容区像素，模糊封面背板无缝延续至状态栏顶部，无纯色断层接缝。
- [ ] **字体与内边距**：中文设置项标题字重适中不过粗；自拼卡片已设 `insideMargin` 无贴边，`BasicComponent` / `*Preference` 行无双重缩进；`SmallTitle` 紧贴下方卡片，卡片间距 `16dp`。
- [ ] **运行时稳定性**：覆盖安装（`adb install -r --no-incremental`，不卸载不清数据）后遍历全部主 Tab、详情页、设置子页与阅读器，`logcat -d -s AndroidRuntime:E` 无崩溃、无 ANR。

---

## 从 Miuix 迁移到 COUI 17

COUI 基于 [Miuix](https://github.com/compose-miuix-ui/miuix) 构建，并保持了同样的整体 API 结构，因此将现有 Miuix 项目迁移到 COUI 基本上只是机械式的替换：更换依赖坐标、更新包名前缀、再重命名少量 `Miuix*` 符号为对应的 `COUI*`。本节逐步说明每个步骤。

::: tip 提示
迁移后应用可继续使用同一套组件，但视觉风格将从 Xiaomi HyperOS 切换为 ColorOS 设计（颜色、圆角、动效曲线、按压反馈）。详见下方[行为与视觉差异](#_7-行为与视觉差异)。
:::

### 1. 更新依赖

将 Miuix 的 Maven 坐标（`top.yukonga.miuix.kmp`）替换为 COUI 17 的坐标（`io.github.costben.coui17`）。每个模块都有 1:1 的对应关系：

| Miuix 模块 | COUI 模块 |
| :-- | :-- |
| `top.yukonga.miuix.kmp:miuix-ui` | `io.github.costben.coui17:coui-ui` |
| `top.yukonga.miuix.kmp:miuix-preference` | `io.github.costben.coui17:coui-preference` |
| `top.yukonga.miuix.kmp:miuix-icons` | `io.github.costben.coui17:coui-icons` |
| `top.yukonga.miuix.kmp:miuix-blur` | `io.github.costben.coui17:coui-blur` |
| `top.yukonga.miuix.kmp:miuix-squircle` | `io.github.costben.coui17:coui-squircle` |
| `top.yukonga.miuix.kmp:miuix-nav` | `io.github.costben.coui17:coui-nav` |
| `top.yukonga.miuix.kmp:miuix-shader` | `io.github.costben.coui17:coui-shader` |
| `top.yukonga.miuix.kmp:miuix-core` | `io.github.costben.coui17:coui-core` |

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.costben.coui17:coui-ui:1.2.0")
            // 可选模块，模式相同：
            implementation("io.github.costben.coui17:coui-preference:1.2.0")
            implementation("io.github.costben.coui17:coui-icons:1.2.0")
        }
    }
}
```

COUI 还额外提供 `io.github.costben.coui17:coui-navigation3-ui`，用于集成 androidx Navigation 3 — 参见[Navigation 3](../guide/navigation3.md)。

### 2. 更新包名前缀

所有包从 `top.yukonga.miuix.kmp.*` 迁移到 `io.github.suqi8.coui.kmp.*`，子包结构保持不变（`basic`、`theme`、`utils`、`icon`、`extra`/`preference`、`blur`、`nav` 等）。对源码做一次全局查找替换即可：

```shell
# macOS / Linux（在项目根目录执行）
grep -rl "top.yukonga.miuix.kmp" src | xargs sed -i 's/top\.yukonga\.miuix\.kmp/io.github.suqi8.coui.kmp/g'
```

在 Windows 上，可使用 IDE 的「在文件中替换」（Android Studio / IntelliJ 中为 `Ctrl+Shift+R`），将 `top.yukonga.miuix.kmp` 替换为 `io.github.suqi8.coui.kmp`。

### 3. 重命名的 API

所有 `Miuix*` 前缀的符号都重命名为 `COUI*`，映射完全 1:1：

| Miuix | COUI |
| :-- | :-- |
| `MiuixTheme`（可组合函数 + object） | `COUITheme` |
| `MiuixIndication` | `COUIIndication` |
| `MiuixPopupUtils` | `COUIPopupUtils` |
| `MiuixPopupHost` | `COUIPopupHost` |
| `MiuixScrollBehavior` | `COUIScrollBehavior` |
| `MiuixIcons` | `COUIIcons` |
| `MiuixOverscrollEffect` | `COUIOverscrollEffect` |
| `MiuixOverscrollFactory` | `COUIOverscrollFactory` |
| `NavTransitions.MiuixDefault` | `NavTransitions.COUIDefault` |
| `BadgedBox` | `BadgeBox`（签名也有变化，见下文） |

再做一次 `MiuixTheme` → `COUITheme`、`MiuixIcons` → `COUIIcons` 等查找替换即可覆盖。`folmeSpring` 缓动函数（原位于 `MiuixEasing.kt`，现为 `COUIEasing.kt`）名称不变，无需修改代码。

### 4. 有变化的 API

少数组件为 ColorOS 重新构建，签名有所不同。

#### Badge

Miuix 的 `Badge` 接受任意内容；COUI 的 `Badge` 改为基于数字并自动选择形态 — `count <= 0` 时显示圆点，正数显示数字胶囊，数字过大时显示省略号形态。`BadgedBox` 重命名为 `BadgeBox`，并新增 `overhang` 参数控制角标超出内容的距离。

```kotlin
// Miuix
BadgedBox(badge = { Badge { Text("8") } }) { Icon(...) }

// COUI
BadgeBox(badge = { Badge(count = 8) }) { Icon(...) }
```

#### TextField

COUI 的 `TextField` 新增 `backgroundMode: TextFieldMode` 参数，默认使用 `Line`（底部下划线，ColorOS 17 弹窗与行内编辑形态），卡片内表单推荐使用 [InputView](../components/inputview.md) 或 `Card` + `None`（无背景装饰），搜索或悬浮输入场景请使用 [SearchBar](../components/searchbar.md) / 胶囊悬浮材质输入条；`Rectangle`（描边圆角矩形）仅保留作旧版 `COUIEditText` 兼容，**不建议在 ColorOS 17 新界面中直接使用**。相关的默认值变化与新增参数：

- `useLabelAsPlaceholder` 默认值改为 `true`（ColorOS 输入框使用提示文本而非浮动标签；Miuix 默认为 `false`）。
- 新增参数：`justShowFocusLine`、`isError`、`maxCount`（字数统计）、`showClearButton`、`showPasswordToggle`。
- `insideMargin` 和 `textStyle` 的默认值现在随所选形态变化。

如需 ColorOS 的「卡片输入框」（字段上方带独立标题），请使用新组件 [InputView](../components/inputview.md)。

#### PressFeedbackType

`PressFeedbackType`（`Card` 等可按压组件使用）新增 `Tint` 值——COUI 的按压蒙层反馈。原有穷举式 `when` 会因此编译失败，需补上新分支（或 `else`）：

```kotlin
when (pressFeedbackType) {
    PressFeedbackType.None -> ...
    PressFeedbackType.Sink -> ...
    PressFeedbackType.Tilt -> ...
    PressFeedbackType.Tint -> ... // COUI 新增
}
```

#### 弹窗内容内边距

`OverlayDialog` / `WindowDialog` **有意**不给 `content` 槽加内边距，以便按钮行和分割线能贯通弹窗全宽（与 ColorOS 一致）。如果你的 Miuix 弹窗依赖内置内容边距，请自行包一层——水平 `24.dp` 与 COUI 的标题/摘要边距对齐：

```kotlin
OverlayDialog(show = showDialog, title = "标题", onDismissRequest = { ... }) {
    Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
        // 弹窗内容
    }
}
```

弹窗调用点较多时，建议封装一个自己的 `AppDialog` 组合项统一处理，而不是每处都写内边距。

#### TopAppBar

导航图标自带 `16.dp` 的 `navigationIconPadding`。如果你在 Miuix 下为返回按钮额外加过 start 内边距，请移除，否则图标离屏幕边缘会过宽。

#### TabRow

`TabRow` 在视觉上重建为 ColorOS 分段按钮。签名保持兼容，但有细微差异：`itemSpacing` 默认值改为 `0.dp`（原为 `9.dp`；`TabRowWithContour` 原为 `5.dp`），普通 `TabRow` 默认使用透明背景并新增 `indication` 参数，`TabRowWithContour` 新增 `contourPadding` 参数。

#### Switch

`Switch` 新增 `isLoading: Boolean = false` — 加载中时滑块显示 COUI 加载指示器且无法切换（对应 ColorOS 异步生效的设置项）。

### 5. 从旧版 Miuix 迁移（`extra` 包）

较早的 Miuix 版本有一个 `top.yukonga.miuix.kmp.extra` 包，内含 `Super*` 前缀组件。Miuix 与 COUI 后来都对其做了拆分；如果你的项目仍在使用 `extra.*`，按下表映射：

| 旧版 Miuix（`extra.*`） | COUI |
| :-- | :-- |
| `SuperDialog` | `overlay.OverlayDialog`（或 `window.WindowDialog`）——`show` 参数由 `MutableState<Boolean>` 改为普通 `Boolean` |
| `SuperCheckbox` | `coui-preference`：`preference.CheckboxPreference` |
| `SuperSwitch` | `coui-preference`：`preference.SwitchPreference` |
| `SuperArrow` | `coui-preference`：`preference.ArrowPreference` |
| `SuperDropdown` | `coui-preference`：`preference.OverlayDropdownPreference` / `WindowDropdownPreference` |
| `SuperSpinner` | `coui-preference`：`preference.OverlaySpinnerPreference` / `WindowSpinnerPreference` |
| `CheckboxLocation` | `coui-preference`：`preference.CheckboxLocation` |
| `WindowBottomSheet` | `window.WindowBottomSheet`（仅包名变化） |

Preference 系组件位于独立的 `coui-preference` 构件中——如果你之前只依赖 `miuix`，记得补上依赖。旧版直接暴露的样式参数（如 `TextField` 的 `backgroundColor`）大多已移入对应的 `Defaults.…Colors(...)` 工厂。

### 6. 自定义配色方案

`Colors` 构造器保持了 Miuix 的参数顺序，按位置传参构建的完整自定义配色可原样迁移、继续编译。不过更建议直接删掉自定义配色——`lightColorScheme()` / `darkColorScheme()` 现在返回的就是原生 ColorOS 配色，通常正是 COUI 应用想要的效果；一次真实迁移借此删掉了约 220 行自定义颜色。

### 7. 行为与视觉差异

API 保持熟悉的形态，但每个组件都已按 ColorOS 17 重新设计：

- **颜色**：配色方案数值遵循 ColorOS（强调色、容器色与表面色与 HyperOS 不同）；继续使用 `COUITheme.colorScheme.*`，代码会自动获得新数值。
- **形状与尺寸**：圆角、内边距与组件尺寸遵循 ColorOS 规范。
- **动效**：动画曲线与按压反馈（缩放/着色）遵循 COUI 动效设计。
- **动态取色**：仍然通过 `ThemeController` 支持 Monet / 动态取色（`ColorSchemeMode.MonetSystem`、`MonetLight`、`MonetDark`），与之前完全一致 — 参见[主题系统](../guide/theme.md)。

### 8. 新增组件

迁移后还可以使用 Miuix 中不存在的组件：

- [Chip](../components/chip.md) — 胶囊形可选中的筛选标签。
- [TopTips](../components/toptips.md) — 页面顶部的提示横幅。
- [Stepper](../components/stepper.md) — 加减号整数步进器。
- [InputView](../components/inputview.md) — 带标题与错误提示的 ColorOS 卡片输入框。
- [CodeTextField](../components/codetextfield.md) — 逐位分格的验证码输入框。
- [DatePicker](../components/datepicker.md) — 年/月/日滚轮选择器。
- [TimePicker](../components/timepicker.md) — 时/分（及上下午）滚轮选择器。
- [FullPageStatement](../components/fullpagestatement.md) — 首次启动的用户协议页面。
- [ColorSwatchPicker](../components/colorswatchpicker.md) — 色板式颜色选择器。
- [LoadingButton](../components/loadingbutton.md) — 内置加载圆点的按钮。
- [LoadingDialog](../components/loadingdialog.md) — 旋转加载对话框（Overlay/Window 两种变体）。
- [SecurityDialog](../components/securitydialog.md) — 安全声明对话框（Overlay/Window 两种变体）。
- 新增偏好设置组件：[ButtonPreference](../components/buttonpreference.md)、[ListPreference / MultiSelectListPreference](../components/listpreference.md)、[MarkPreference](../components/markpreference.md)、[RecommendedPreference](../components/recommendedpreference.md)、[SwitchLoadingPreference](../components/switchloadingpreference.md)。
