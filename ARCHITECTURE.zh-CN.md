# AE2 Tag Craft 开发者导读（1.3.0）

> 面向想修改、修复或移植 AE2 Tag Craft 的开发者。
> 这不是逐类 API 文档；先读“核心语义”和“Mixin 风险”，再按需要查具体文件。

**本文档最后核对：** 1.3.0 · Minecraft 1.21.1 · NeoForge 21.1.248+ · AE2 19.2.18+

| Mod | Minecraft | NeoForge | AE2 |
|---|---|---|---|
| 1.3.0 | 1.21.1 | 21.1.248+ | 19.2.18+ |

相关文档：

- [ARCHITECTURE.md](ARCHITECTURE.md)：English developer guide
- [README.md](README.md)：面向玩家的功能与安装说明
- [test-datapack](test-datapack/)：测试配方和测试标签

---

## 1. 范围与设计目标

AE2 原生样板按“具体物品键”规划、发货和执行。AE2 Tag Craft 在不改 AE2 原生样板组件的前提下，给样板增加一层**标签池语义**：

- 样板输入可以表示“这个槽位接受某个标签的任意成员”；
- 处理样板输出可以表示“本次产出是该标签的随机成员”；
- 玩家可以请求“标签中的任意一个物品”；
- ME Interface、AE2 原版 Import Bus / Export Bus，以及复用接口逻辑的 ExtendedAE ME 扩展接口 / ME 超大接口可以在配置槽中配置标签，并按标签池工作；
- Data Energistics 的非三位一体请求宿主（Data Sanctum Interface 及其 Large/Part 形态，以及红石调谐样板供应器的自动请求）使用同一套标签语义；
- AdvancedAE 的量子计算机、高级处理样板和量子合成器使用同一套标签语义（见兼容层）；
- ExtendedAE-Plus 的超级 / 终极超级装配矩阵保留标签输入的完整成员池；
- 合成计算、发货、CPU 交付和计划界面都使用同一套保守规则。

### 明确不做 / 暂不支持

以下内容不在 1.3.0 范围内，除非先设计并更新本文档：

- 流体和化学品标签的请求/合成语义；
- NeoECOAE 的 CPU/样板/执行逻辑适配；
- Data Energistics 三位一体合成系统适配；
- Data Sanctum Interface 的 unlimited 映射槽标签聚合；
- Storage Level Emitter（它不是合成请求发起者）；
- AdvancedAE 的 ME 输入输出总线（ImportExportBus）、ME 高级 IO 总线（AdvancedIOBus）、库存输出总线（StockExportBus）的标签兼容；
- ExtendedAE 的扩展输入/输出端口标签兼容（该模组已有标签输入/输出端口）；
- 为合成、切石、锻造样板增加标签输出（目前仅处理样板支持标签输出）。

AE2 原有样板数据组件（`ENCODED_*`）保持不变；标签信息挂在自定义组件上，旧样板没有该组件时行为不变。

### 兼容层分层

可选模组的兼容代码放在独立层级，不混入核心包：

- 核心通过通用接口 `ae2.TagAwarePatternDetails`（`ae2tagcraft$hasTagOutputs()` / `ae2tagcraft$resolveOutput(GenericStack, List<AEKey>)`）识别标签样板，不要求可选模组包装器继承 `TaggedPatternDetails`；核心的标签请求、规划、CPU 执行和网络样板索引都按该接口判断；
- **Data Energistics**：Mixin 配置为 `ae2_tagcraft_de.mixins.json`，包为 `compat.de`（含 `DataEnergisticsCompatPlugin`、`compat.de.mixin` 和 `compat.de.client`）；普通反射辅助类位于独立包 `compat.de_support.DataEnergisticsCompat`，核心 Mixin 只调用该辅助类；
- **AdvancedAE**：Mixin 配置为 `ae2_tagcraft_advanced_ae.mixins.json`，包为 `compat.advancedae`（含 `AdvancedAECompatPlugin` 与 `compat.advancedae.mixin`）；普通包装/辅助类位于独立包 `compat.advancedae_support`（`TaggedAdvProcessingPattern`、`TaggedAECraftingPattern`、`QuantumCrafterCompat`）；
- **ExtendedAE-Plus**：Mixin 配置为 `ae2_tagcraft_extendedae_plus.mixins.json`，包为 `compat.extendedaeplus`（含 `ExtendedAEPlusCompatPlugin` 与 `compat.extendedaeplus.mixin`）；
- **ExtendedAE**：ME 扩展接口 / ME 超大接口复用 AE2 `InterfaceLogic`，不建立额外兼容包，也没有 ExtendedAE 专用 Mixin 或 `mods.toml` 依赖声明（仅列入已验证兼容环境）；不兼容其扩展输入/输出端口；
- 可选模组只作为 `compileOnly` 依赖，不打包进本模组；`mods.toml` 中声明为 `optional` 的依赖是 Data Energistics `[3.3.5,)`、AdvancedAE `[1.6.12,)`、ExtendedAE-Plus `[1.6.3,)`、NeoECOAE `[21.2.3,)`；前三者带专用 Mixin 配置并由对应的 `...CompatPlugin` 在目标模组不存在时跳过，NeoECOAE 仅保留依赖声明，未安装时不影响加载；
- **Mixin 包约束**：`ae2_tagcraft*.mixins.json` 中 `package` 指定的包及其子包都是 Mixin 包。不要把普通辅助类放在这些包里再被其它 Mixin/类引用，否则加载时会抛出 `IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly`。这些包内只保留已登记的 Mixin 类和配置插件；辅助类放 `compat.advancedae_support`、`compat.de_support` 这类平级独立包。移动包名后要同时清理 IDEA 工程中的旧源文件和旧 class 输出；
- Data Energistics 不触碰三位一体类；覆盖普通 AE2 CPU、虚拟输出完成、处理样板匹配、Data Sanctum Interface 与红石调谐样板供应器自动请求；在 Data Energistics 样板编码最终返回点（`EncodedPatternRecipeReference.applyProcessingRecipeMetadata` 与 `PackagedPatternEncoding.complete`）补写标签数据；
- AdvancedAE 兼容覆盖量子计算机执行层、高级处理样板（编码器、方向保留、tooltip）、量子合成器（仅合成样板）；AdvancedAE 自带的 ME 输入输出总线、ME 高级 IO 总线、库存输出总线不做兼容（AE2 原版 Import Bus / Export Bus 仍按核心层兼容）；
- ExtendedAE-Plus 兼容只保留严格分子装配机样板输入的完整标签成员池。

---

## 2. 核心语义（必须写死）

这一节是代码和测试的契约。修改规划、库存匹配或 CPU 交付时必须先核对这里。

### 2.1 需求集合 S 与标签产出 T

合成树中的一个需求可以表示为一个可接受物品集合 `S`：

- 请求具体物品时，`S` 只有该物品；
- 请求标签时，`S` 是该标签的全部成员；
- 输入槽是标签时，该槽的可接受集合同样是标签的全部成员。

标签输出 `T` 表示“本次产出是 `T` 的随机成员”。保守规则是：

```text
T 能保证满足 S  <=>  T 的全部成员都在 S 中  <=>  T ⊆ S
```

实现入口是 `core/TagRules.guaranteedCovers(produced, demand)`。部分重叠不按可行路径处理，不能把“有时能抽到需要的成员”当成“保证完成”。

推论：

- 请求具体物品时，其他标签成员不能算完成；
- 请求标签/标签输入时，任意标签成员都可以完成；
- 标签输出的可用性由 `CraftingTreeProcessMixin` 和 `TaggedPatternDetails.ae2tagcraft$resolveOutput` 共同执行。

### 2.2 样板输入

- 处理样板可以通过“替换为标签物品”把输入槽绑定为标签池；
- 配方类样板（合成、切石、锻造）编码时从配方自动记录标签配料；
- 标签输入按成员凑量，允许混用同标签的多个成员；
- 标签槽和具体物品槽不能混算。新样板会保存 `slotTags`（槽位 → 标签 id）；旧样板没有槽位映射时按旧路径兼容。
- 编码终端的“标签替换”开关只影响之后的编码；关闭后只记录具体物品。

### 2.3 标签输出与等待

- 产出标签 `T` 只有 `T ⊆ S` 时才计入规划；
- 规划中使用一个代表成员作为索引/模拟键，但只有当该标签的全部成员都在需求集合中时，分支才合法；
- CPU 的等待表 `waitingFor` 中可能同时有具体物品键和 `AETagKey`；
- 当实际返回某个具体物品键时，CPU 会消耗匹配的具体等待键和包含该成员的标签等待键；
- 任务最终产出是具体物品时，必须精确匹配；最终产出是标签键时，任意成员都算最终产出；
- 旧存档或异常计划中若返回了不满足需求的产出，CPU 会退回库存、重算剩余产出，最多重试 6 次；无法补齐则取消任务，不能永久挂起。

### 2.4 CPU 完成计数（1.1.0）

CPU 的 `remainingAmount` 初始为 `plan.finalOutput().amount()`，也就是**请求数量**。每次实际返回最终产物时：

```text
remainingAmount = max(0, remainingAmount - 本次实际返回数量)
```

只有归零才 `finishJob(true)`。当前行为与 AE2 原生 `CraftingCpuLogic.insert` 对齐：

- 不按样板总产出预扣；
- 不按请求者实际接收量扣；
- 一次返回一堆 N 个就按 N 扣；逐个返回就逐个扣；
- `CraftingCpuLogicMixin` 只接管涉及标签等待或标签最终产出的任务，其他任务继续走 AE2 原生 `insert`，以免影响其他模组对 `insert` 的注入。

独立任务（终端请求，`CraftingLink.isStandalone()`）的最终产物由调用方（ME 网络存储）接收；请求者未接收的部分也由调用方继续落库，不吞物品。

> 注意：1.0.0 曾使用的 `finalExpected` 预扣逻辑已在 1.1.0 移除。不要再从旧文档或旧提交里恢复它。

### 2.5 非终端请求宿主

- 只有显式配置为标签目标的宿主才使用标签池语义；配置为具体物品时按原版精确匹配。
- **ME Interface**：配置槽齿轮界面可把配置槽转成标签；接口存储中该标签全部成员的库存合计为标签库存；混合成员可使用未配置的存储槽位作为溢出，缺少多少就请求标签任意成员；返回的任意成员都计入（若所有槽位都被其他配置占用，则仍受单槽类型限制，见第 8 节）。
- **Import Bus（AE2 原版）**：配置槽中键可转成标签；导入过滤器接受该标签全部成员；Import Bus 没有合成卡升级。
- **Export Bus（AE2 原版）**：配置槽中键可转成标签；正常导出时从标签成员中任取可用成员；缺货或处于 CRAFT_ONLY 且装有合成卡时，向网络请求标签。
- **ExtendedAE ME 扩展接口 / ME 超大接口**：复用 AE2 `InterfaceLogic`，标签配置、库存聚合和缺料自动请求直接沿用上述接口逻辑，不新增专用 Mixin。
- **AdvancedAE 总线不做兼容**：AdvancedAE 的 ME 输入输出总线（ImportExportBus）、ME 高级 IO 总线（AdvancedIOBus）、库存输出总线（StockExportBus）均不接入标签兼容；核心 Mixin 对 `net.pedroksl.advanced_ae.*` 子类做了排除保护。AE2 原版 Import Bus / Export Bus 仍保留标签兼容。
- 配置槽本身仍保存原版物品键，标签 id 存放在该物品的 `SLOT_TAG` 组件中，因此可以恢复成普通物品。
- 自动请求宿主的配置槽选择器在未安装合成卡时列出该物品所属的全部标签；安装合成卡（Interface / Export Bus）时只列出至少有一个成员能合成的标签；Import Bus 没有合成卡升级，列出全部标签；终端请求标签选择器仍只列出网络能通过标签产出样板直接产出的标签。
- AdvancedAE 高级处理样板 tooltip 会把标签输入替换被覆盖的具体输入并显示为输入行（保留方向后缀，例如 `使用: 4 x #c:gems (U)`）；普通 AE2 样板 tooltip 仍使用“标签需求 / 标签产出”属性行。

### 2.6 标签成员归一

成员集合完全相同的多个标签，统一取 id 字典序最小的那个（客户端按成员集合反查，服务端按 `TagValue` 归一）。这是为了客户端显示和服务端编码一致；修改归一规则会改变已编码样板的标签 id。

---

## 3. 分层结构

源码位于 `src/main/java/com/xing_yu_dragon/ae2tagcraft/`。

### core/

尽量不依赖 AE2；`TagRules` 是纯逻辑，`TagStack` 使用 Minecraft 的 `ResourceLocation`/Codec 定义数据形状。

- `TagStack`：标签 id + 数量的数据记录；
- `TagRules`：`guaranteedCovers(produced, demand)`，即 `T ⊆ S`。

### mc/

Minecraft 原版标签和配方访问，不依赖 AE2：

- `ItemTagMembers`：标签成员缓存、成员集合反查标签、`TagsUpdatedEvent` 清缓存、成员集合相同时的字典序归一；
- `RecipeTags`：从原版 `Ingredient` 提取标签；服务端优先 `TagValue`，客户端按成员集合反查兜底；
- `SmithingIngredients`：读取锻造配方“模板 / 基底 / 附加”三个配料（原版不通过 `getIngredients()` 暴露）。

### ae2/

AE2 适配、标签键、样板数据和计算辅助：

- `AETagKey` / `TagKeys` / `TagKeyType`：绑定到 AE2 `AEKeyType` 的标签键；
- `TagPatternComponents`：`TAG_PATTERN`（样板附加数据）和 `SLOT_TAG`（配置槽标记）；
- `TagPatternData` / `SlotTag`：样板上的标签输入、标签输出、槽位 → 标签绑定；
- `TagAwarePatternDetails`：通用标签样板能力接口（`ae2tagcraft$hasTagOutputs` / `ae2tagcraft$resolveOutput`），核心检查不再要求具体包装器继承 `TaggedPatternDetails`；
- `TaggedPatternDetails`：输入池拆分（具体池 + 标签池）、输出标签解析，以及供 tooltip 使用的标签替换输入列表（`ae2tagcraft$getTooltipInputs`）；
- `TaggedMolecularPatternDetails`：合成/切石/锻造样板对 `IMolecularAssemblerSupportedPattern` 的实现；
- `TagPatterns`：从样板物品包装/解码出上述样板详情；
- `TagConfigKeys`：ME Interface / Import Bus / Export Bus 及复用接口逻辑的配置槽的标签组件解析和恢复；
- `TagRequestSupport`：自动请求宿主的候选标签计算、网络访问辅助；
- `TagAwarePartitionList`：Import Bus 过滤器包装，让标签成员通过；
- `CraftingTreeProcessTagExt`、`CraftingProviderIndexSupport`：规划/样板索引辅助；
- `TagSlotLookup`、`TagSubstitutionToggle`：编码终端和界面的小接口。

### client/

只在客户端加载：

- `TagKeyClientSetup` / `TagKeyRenderHandler`：标签键渲染；
- `TagSelectionScreen`：处理样板槽位选择标签（带成员预览/恢复入口）；
- `TagRequestPickerScreen`：终端标签请求和配置槽标签选择的统一选择器；
- `TagSelectionStyle`、`TagSlotMemory`：界面样式和打开数量界面时的槽位语义记忆。

### net/

客户端/服务端数据：

- `TagListPayload`：终端标签请求候选列表；
- `ConfigTagListPayload`：自动请求宿主配置槽的候选列表（槽位、当前标签、候选标签）；
- `ClientTagListHandler`：在客户端打开对应的标签选择器。

### compat/

可选模组兼容层，按目标模组分包；各包的 `...CompatPlugin` 在目标模组不存在时跳过对应 Mixin 配置：

- `compat/advancedae/mixin`：`AdvCraftingCPULogicInvoker`、`AdvCraftingCPULogicMixin`、`AdvElapsedTimeTrackerInvoker`、`AdvExecutingCraftingJobAccessor`、`AdvTaskProgressAccessor`、`TagPatternsAdvancedAEMixin`、`AdvPatternEncoderMenuMixin`、`AdvProcessingPatternTooltipMixin`、`QuantumCrafterEntityMixin`，客户端 `AdvPatternEncoderScreenMixin`；
- `compat/advancedae_support`：`TaggedAdvProcessingPattern`（继承 `AdvProcessingPattern`，保留方向映射）、`TaggedAECraftingPattern`（继承 `AECraftingPattern`）、`QuantumCrafterCompat`（量子合成器解码入口）；
- `compat/extendedaeplus/mixin/StrictMolecularAssemblerPatternMixin`：严格分子装配机样板输入保留完整标签成员池；
- `compat/de/mixin` 与 `compat/de/client`：Data Energistics 编码、样板元数据、Data Sanctum Interface、红石调谐自动请求与界面兼容；
- `compat/de_support/DataEnergisticsCompat`：核心 Mixin 调用的反射辅助（跳过 Requester 交付、复制数量模式）。

### mixin/

按职责分为 Accessor/Invoker、能力/界面适配、核心逻辑改写，详见第 5 节。

---

## 4. 数据流 / 调用链

### 4.1 编码

```text
PatternEncodingTermMenuMixin
  ├─ 从配方 Ingredient 收集标签（RecipeTags / ItemTagMembers）
  ├─ 记录处理样板的槽位标签（SlotTag）
  └─ 写入 TagPatternData（ae2_tagcraft:tag_pattern 组件）
        ↓
PatternDetailsHelperMixin / EncodedPatternItemMixin
  └─ 解码时识别带标签组件的样板并包装
        ↓
TagPatterns.wrap / wrapDecoded
  ├─ 普通处理样板 → TaggedPatternDetails
  ├─ 合成/切石/锻造样板 → TaggedMolecularPatternDetails
  └─ AdvancedAE 高级处理样板 → TaggedAdvProcessingPattern（TagPatternsAdvancedAEMixin）

高级样板编码器（AdvPatternEncoderMenuMixin / AdvPatternEncoderScreenMixin）
  ├─ 读取带标签的标准 AE2 处理样板并转换为高级处理样板，复制 TagPatternData
  ├─ update 修改方向时捕获/恢复 TagPatternData
  ├─ 输入行按 TagPatternData 补画 # 标记
  └─ tooltip：标签输入替换具体输入并保留方向后缀，标签产出按标签显示

量子合成器（QuantumCrafterEntityMixin → QuantumCrafterCompat）
  └─ 带标签的合成样板 → TaggedAECraftingPattern（继承 AECraftingPattern）
```

### 4.2 规划与执行

```text
合成请求（CraftAmountMenu / CraftConfirmMenu）
  ↓
CraftingTreeNodeMixin
  └─ 节点需求 S：遍历全部可接受成员，按 S 找样板/扣产出/递归检测
  ↓
CraftingTreeProcessMixin
  └─ 标签输入限量/容器判定；标签输出 T⊆S 判定 + 解析代表成员
  ↓
NetworkCraftingProvidersProviderStateMixin
  └─ 把标签输出样板额外索引到标签全部成员键下（只是查找索引；样板可用性仍由 T⊆S 判定）
  ↓
CraftingPlanSummaryMixin
  └─ 计划界面按标签全部成员库存汇总可用量
  ↓
ExecutingCraftingJob（waitingFor / finalOutput / remainingAmount）
  ↓
CraftingCpuLogicMixin.insert
  ├─ 匹配具体/标签等待键
  ├─ 更新 ElapsedTimeTracker
  ├─ 最终产物：按实际返回数量扣 remainingAmount
  └─ 停滞处理：退回库存 → 重规划剩余产出（最多 6 次）
```

### 4.3 自动请求宿主

```text
ME Interface:
  SetStockAmountScreen（齿轮界面）
    → SetStockAmountMenuMixin 选择标签 / 恢复
    → TagRequestPickerScreen（ConfigTagListPayload）
    → 配置槽物品带 SLOT_TAG 组件
    → InterfaceLogicMixin
        ├─ 标签成员库存汇总
        ├─ 从网络补标签成员
        └─ 缺货 → MultiCraftingTracker → 标签请求

ExtendedAE ME 扩展接口 / ME 超大接口：
SetStockAmountScreen（齿轮界面）
→ SetStockAmountMenuMixin 选择标签 / 恢复
→ TagRequestPickerScreen（ConfigTagListPayload）
→ 配置槽物品带 SLOT_TAG 组件
→ InterfaceLogicMixin（复用 AE2 InterfaceLogic）
    ├─ 标签成员库存汇总
    ├─ 从网络补标签成员
    └─ 缺货 → MultiCraftingTracker → 标签请求

Export Bus（AE2 原版）：
AEBaseScreenMixin（中键配置槽）
→ IOBusMenuMixin 选择标签 / 恢复
→ TagRequestPickerScreen
→ ExportBusPartMixin.doBusWork
        ├─ 正常导出：从标签成员任取可用成员
        └─ 缺货/CRAFT_ONLY：requestCrafting(AETagKey)

Import Bus（AE2 原版）：
AEBaseScreenMixin（中键配置槽）
→ IOBusMenuMixin 选择标签 / 恢复
→ TagRequestPickerScreen
→ IOBusPartMixin.getFilter → TagAwarePartitionList（接受任意标签成员）

AdvancedAE 的 ME 输入输出总线 / ME 高级 IO 总线 / 库存输出总线：
不兼容（核心 Mixin 对 net.pedroksl.advanced_ae.* 子类排除）。

AdvancedAE 量子计算机：
AdvCraftingCPULogicMixin（及任务类 Accessor/Invoker）
    ├─ 标签产出等待匹配
    ├─ 最终产物为标签的匹配
    ├─ Requester 交付与停滞重规划
    └─ 与核心 CraftingCpuLogicMixin 使用相同的标签等待/重规划语义

Data Energistics：
Data Sanctum Interface / Large Interface / Redstone Tuning 自动请求
    → 复用 TagConfigKeys / TagRequestPickerScreen / 标签样板接口
    → DataSanctumInterfaceStockMixin / DataSanctumLargeInterfaceMenuMixin / RedstoneTuningAutoRequestMixin
```

### 4.4 终端标签请求

```text
CraftAmountScreenMixin（“转为请求标签”按钮）
  ↓
CraftAmountMenuMixin（服务端动作：列出可产出标签 / 转换为标签请求）
  ↓ TagListPayload
ClientTagListHandler → TagRequestPickerScreen
  ↓
重新打开 CraftAmountMenu，目标替换为 AETagKey
```

---

## 5. Mixin 清单与风险

### 5.1 Accessor / Invoker（升级 AE2 时最先检查）

这些类只暴露 AE2 私有字段/方法，签名或字段名变化就会导致 mixin 失败。

| Mixin | 目标 | 用途 |
|---|---|---|
| `AEBaseMenuInvoker` | `AEBaseMenu` | 注册/发送客户端动作、获取 action host |
| `AEBaseScreenAccessor` | `AEBaseScreen` | 访问界面控件容器 |
| `AbstractContainerScreenAccessor` | `AbstractContainerScreen` | 记住打开数量界面的槽位语义 |
| `AESubScreenInvoker` | `AESubScreen` | 调用 `returnToParent` |
| `CraftAmountMenuInvoker` | `CraftAmountMenu` | 设置待合成目标 |
| `CraftAmountScreenAccessor` | `CraftAmountScreen` | 读取数量输入控件 |
| `CraftingCalculationAccessor` / `CraftingCalculationInvoker` | `CraftingCalculation` | 读取/设置计算内部状态 |
| `CraftingCpuLogicInvoker` | `CraftingCpuLogic` | 调用 `postChange` / `finishJob` |
| `CraftingTreeNodeInvoker` | `CraftingTreeNode` | 调用节点内部方法 |
| `CraftingTreeProcessAccessor` | `CraftingTreeProcess` | 读取过程详情 |
| `ElapsedTimeTrackerInvoker` | `ElapsedTimeTracker` | 扣减进度计数 |
| `ExecutingCraftingJobAccessor` | `ExecutingCraftingJob` | 访问 `waitingFor`、`finalOutput`、`remainingAmount`、`link`、`timeTracker` |
| `NetworkCraftingProvidersAccessor` | `NetworkCraftingProviders` | 访问可合成物品表/列表 |
| `TaskProgressAccessor` | `ExecutingCraftingJob$TaskProgress` | 读取任务进度字段 |
| `AECraftingPatternAccessor` | `AECraftingPattern` | 读取稀疏输入、定位信息、槽位映射 |
| `SmithingTransformRecipeAccessor` | `SmithingTransformRecipe` | 读取锻造三配料 |
| `SmithingTrimRecipeAccessor` | `SmithingTrimRecipe` | 读取纹饰锻造三配料 |
| `MultiCraftingTrackerInvoker` | `MultiCraftingTracker` | 查询槽位请求是否忙碌 |
| `IOBusPartInvoker` | `IOBusPart` | 调用 protected 的 `availableSlots` |

### 5.2 能力 / 界面适配

| Mixin | 用途 / 风险点 |
|---|---|
| `PatternDetailsHelperMixin`、`EncodedPatternItemMixin` | 在 AE2 两个解码入口外层包装带标签组件的样板；AE2 改解码入口时容易漏包或重复包。 |
| `PatternEncodingTermMenuMixin` | 收集配方/槽位标签并写入组件；实现 `TagSlotLookup`、`TagSubstitutionToggle`。构造器注入写了完整签名，AE2 改构造器会直接断。 |
| `PatternEncodingTermScreenMixin`、`ScreenStyleMixin` | 编码终端的“标签替换”开关；`ScreenStyleMixin.getWidget` 提供自定义控件布局，控件 id 不能随意改。 |
| `SetProcessingPatternAmountScreenMixin` | 处理样板数量界面的“替换为标签物品”按钮。 |
| `AbstractContainerScreenMixin` | 客户端按槽位语义显示标签成员/提示。 |
| `CraftAmountScreenMixin` | 合成数量界面的“转为请求标签”按钮。 |
| `CraftAmountMenuMixin` | 标签列表/转换动作，以及“仅合成缺少数量”的 HEAD 接管；Data Energistics 的数量模式通过兼容层辅助方法复制，标签请求使用 AE2 原生确认路径以保留标签库存汇总，改这里要复核兼容。 |
| `CraftingPlanSummaryMixin` | 计划界面把标签条目可用量改为成员库存汇总。 |
| `NetworkCraftingProvidersProviderStateMixin` | 把标签输出样板额外登记到标签全部成员键下；只影响样板查找索引，不能替代 `T⊆S` 判定。 |
| `SetStockAmountMenuMixin`、`SetStockAmountScreenMixin` | ME Interface 齿轮/数量界面的标签转换与恢复；必须保持原版“配置键 == whatToStock”保存校验成立。 |
| `IOBusMenuMixin`、`AEBaseScreenMixin` | AE2 原版 Import/Export Bus 配置槽的中键点击、标签列表与设置/恢复动作。 |
| `IOBusPartMixin` | 在导入总线原版过滤器之外增加标签成员过滤（排除 AdvancedAE 总线）。 |

### 5.3 核心逻辑改写

这些方法改变 AE2 的规划/执行语义，移植时必须逐条对照反编译源码。

| Mixin | 改写的语义 |
|---|---|
| `CraftingTreeNodeMixin` | 把节点需求当成集合 `S`：遍历全部成员找上游、按 `S` 扣产出、按 `S` 递归检测。 |
| `CraftingTreeProcessMixin` | 标签输入在限量/容器判定中的处理；标签输出 `T⊆S` 与代表成员解析。 |
| `CraftingCpuLogicMixin` | 标签等待匹配、最终产物计数/交付、停滞重规划、`tagOutputUsed`/`replanAttempts` 持久化。 |
| `CraftAmountMenuMixin` | 终端标签请求列表与“仅合成缺少数量”确认路径。 |
| `InterfaceLogicMixin` | Interface 标签库存过滤、汇总、网络补货、标签请求。 |
| `ExportBusPartMixin` | AE2 原版 Export Bus 标签成员导出、标签请求、目标容量模拟（排除 AdvancedAE 总线）。 |

### 5.4 已知脆弱点

1. **`ExecutingCraftingJob` 反射重建**  
   `CraftingCpuLogicMixin.ae2tagcraft$createJob` 通过反射检查 `CraftingDifferenceListener` 是接口，并调用构造器 `(ICraftingPlan, CraftingDifferenceListener, CraftingLink, Integer)`。AE2 改构造器/监听器类型时，重规划会返回 `null` 并打印警告，任务可能无法继续。  
   反射失败不应静默吞掉；移植时优先改为直接编译期构造器（如果 AE2 提供公开入口）。

2. **标签输出样板的代表成员/索引**  
   `TaggedPatternDetails.getPrimaryOutput()` 用标签第一个成员作为代表键；`NetworkCraftingProvidersProviderStateMixin` 再把样板登记到所有成员键下。查找索引和“是否满足需求”的 `T⊆S` 判定是两回事，改索引不能放宽判定。  
   标签成员顺序、成员缓存刷新和客户端反查归一都会影响代表键。

3. **满背包/部分交付与计数**  
   1.1.0 的 `remainingAmount` 按本次实际返回的 `available` 扣减，不按 `link.insert` 返回值扣减；请求者未接收的部分由调用方回网络。这是与原版 `CraftingCpuLogic.insert` 对齐的行为。不要用“请求者实际接收量”重新实现预扣，否则会回到 1.0.0 的旧 bug。

4. **CPU NBT 持久化**  
   `CraftingCpuLogicMixin` 持久化 `tag_output_used`、`replan_attempts`、`stall_ticks`。读档时旧任务/新任务切换、重规划后替换 `job`、`trackedJob` 同步都要检查。AE2 改 `writeToNBT`/`readFromNBT` 字段结构时 NBT 兼容性要一起改。

5. **只接管标签任务**  
   `ae2tagcraft$shouldHandleInsert(job)` 只对包含标签等待/标签最终产出的任务接管 `insert`。普通任务必须继续走 AE2 原生路径，否则可能破坏其他模组（例如 README 中提到的 Data Energistics `@WrapOperation`）。

6. **标签成员缓存与运行时重载**  
   `ItemTagMembers` 在 `TagsUpdatedEvent` 清缓存；已编码样板里的 `TagStack` 只存 id，成员在执行时重新解析。数据包重载可能导致同一任务前后看到不同成员；编码/测试时不要在任务运行中修改标签。

7. **配置槽标签标记**  
   Interface / Export Bus 等自动请求宿主的标签配置是“原版物品 + `SLOT_TAG` 组件”，不是直接存 `AETagKey`。这保留了原版物品槽、`FakeSlot` 和 `SetStockAmountMenu` 的保存校验；改动配置槽 UI 时不要在保存前把 `config` 和 `whatToStock` 的相等等式弄坏。

8. **继承成员的 Shadow**  
   `@Shadow` 不会解析只在目标类父类中声明的方法/字段。1.1.0 的 Import/Export Bus 兼容层曾在 `ExportBusPart.availableSlots()` 上踩到：该方法实际声明在 `IOBusPart`，客户端启动时报 `@Shadow method availableSlots ... was not located in the target class`。这种情况应在声明该成员的父类上加 `@Invoker`/Accessor（例如 `IOBusPartInvoker`）。新增 Shadow 时按实际目标类核对，不要只看继承链。

9. **注入目标存在重载**  
   `InterfaceLogic` 的 `@Inject(method = "updatePlan")` 会解析到无参重载 `updatePlan()`，而不是 `updatePlan(int)`，导致 Mixin 拒绝处理器签名。对重载方法必须写完整描述符（例如 `updatePlan(I)V`），并让处理器参数与该重载一致。

10. **Interface 标签池溢出槽位**  
    标签配置槽对应的单个存储槽仍然只能存一种物品。`InterfaceLogicMixin` 允许未配置的其他存储槽位存放标签成员，并阻止 `updatePlan` 把这些成员当普通库存退回网络。若所有存储槽位都被其他配置占用，混合标签池仍受单槽类型限制。

11. **Mixin 包隔离**  
    `ae2_tagcraft*.mixins.json` 的 `package` 及其子包都被 Mixin 视为 Mixin 包。普通辅助类（例如包装器、反射桥）放在这些包中并被其它 Mixin 直接引用，会触发 `IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly`。AdvancedAE 的 `TaggedAdvProcessingPattern` 等与 Data Energistics 的 `DataEnergisticsCompat` 都因此迁到了 `compat.advancedae_support` / `compat.de_support`。新增可选兼容层时，包内只放 Mixin 和配置插件，辅助类放平级独立包。

12. **IDEA 构建残留与运行中重编译**  
    IDEA 测试工程的 `build/classes` 会残留已删除/迁移的旧 class；移动包后要同时删除旧源文件和旧 class 输出，否则 jar/运行时仍可能加载旧包类触发 Mixin 包错误。另外不要在 `runClient` 运行时重新构建 IDEA 工程：Gradle 清理/重写 `build/classes` 期间，运行中的客户端懒加载类会抛 `NoClassDefFoundError`。应先关闭客户端再构建。

### 5.5 可选兼容 Mixin 清单

**AdvancedAE**（`ae2_tagcraft_advanced_ae.mixins.json`，`compat.advancedae.mixin`）：

| Mixin | 用途 / 风险点 |
|---|---|
| `AdvCraftingCPULogicInvoker`、`AdvCraftingCPULogicMixin`、`AdvElapsedTimeTrackerInvoker`、`AdvExecutingCraftingJobAccessor`、`AdvTaskProgressAccessor` | 量子计算机执行层：标签产出等待匹配、最终产物匹配、Requester 交付、停滞重规划，与核心 CPU 语义保持一致。 |
| `TagPatternsAdvancedAEMixin` | `TagPatterns.create` 遇到 `AdvProcessingPattern` 时返回 `TaggedAdvProcessingPattern`，保留方向映射并委托标签输入/输出。 |
| `QuantumCrafterEntityMixin` | 重定向 `makeCraftingRecipeList` 的样板解码，把带标签的合成样板转换为 `TaggedAECraftingPattern`（量子合成器只接受合成样板）。 |
| `AdvPatternEncoderMenuMixin` | 让高级样板编码器读取带标签的标准 AE2 处理样板并转换为高级处理样板，复制 `TagPatternData`；`update` 修改方向前后捕获/恢复标签数据。 |
| `AdvPatternEncoderScreenMixin`（client） | 高级样板编码器输入行按 `TagPatternData` 补画 `#` 标记。 |
| `AdvProcessingPatternTooltipMixin` | 高级处理样板 tooltip：按 `TaggedPatternDetails` 的显示输入替换被覆盖的具体输入，标签键查询方向映射以保留方向后缀，标签产出按标签显示。 |

**ExtendedAE-Plus**（`ae2_tagcraft_extendedae_plus.mixins.json`，`compat.extendedaeplus.mixin`）：

| Mixin | 用途 / 风险点 |
|---|---|
| `StrictMolecularAssemblerPatternMixin` | 严格分子装配机样板输入保留完整标签成员池，避免只剩一个代表成员。 |

**Data Energistics**（`ae2_tagcraft_de.mixins.json`，`compat.de.mixin` / `compat.de.client`）：

| Mixin | 用途 / 风险点 |
|---|---|
| `DataEnergisticsProcessingPatternEncodingMixin`、`DataEnergisticsPackagedPatternEncodingMixin`、`DataEnergisticsPatternMetadataTagMixin` | 在 DE 样板编码最终返回点写入 `TagPatternData`。 |
| `DataSanctumInterfaceStockMixin`、`DataSanctumLargeInterfaceMenuMixin`、`RedstoneTuningAutoRequestMixin` | DE 接口标签库存/自动请求与红石调谐请求。 |
| `CraftAmountScreenCompatMixin`、`InterfaceSlotSettingsScreenCompatMixin`（client） | DE 界面中的标签转换/选择入口。 |

> 1.3.0 已移除 AdvancedAE 库存输出总线相关 Mixin（`StockExportBus*`）；AdvancedAE 自带的 ME 输入输出总线（ImportExportBus）、ME 高级 IO 总线（AdvancedIOBus）、库存输出总线（StockExportBus）不做标签兼容。AE2 原版 Import Bus / Export Bus 的标签兼容仍保留在核心 Mixin（`AEBaseScreenMixin`、`IOBusMenuMixin`、`IOBusPartMixin`、`ExportBusPartMixin`、`IOBusPartInvoker`、`TagAwarePartitionList`），并对 `net.pedroksl.advanced_ae.*` 子类加了排除保护。

---

## 6. 移植清单（AE2 / Minecraft 大版本升级）

先按以下顺序检查；不要只修编译错误就认为移植完成。

### AE2 API 与注册

- [ ] `AEKeyType` 注册 API、`TagKeyType` 的 `AEKeyType` 注册键是否变化；
- [ ] `AEKey` 的 `getType` / `getAmountPerUnit` / 比较与序列化约定；
- [ ] `TagKeys` 的注册和网络同步；
- [ ] 自定义 `DataComponentType` 是否仍需 `persistent/networkSynchronized/cacheEncoding`。

### 样板解码与编码

- [ ] `PatternDetailsHelper` 解码入口；
- [ ] `EncodedPatternItem.decode` 等直接解码路径（两个入口都要包）；
- [ ] `PatternEncodingTermMenu` 构造器、模式、配方槽位、`ConfigInventory` 字段；
- [ ] `EncodedPatternItem` / `AECraftingPattern` / `AEStonecuttingPattern` / `AESmithingTablePattern` 的内部字段与访问器；
- [ ] `IMolecularAssemblerSupportedPattern` 的 `isItemValid`、`fillCraftingGrid`、`assemble`、`getRemainingItems`；
- [ ] `PatternDetailsTooltip` 与样板 tooltip 路径（包括 AdvancedAE 高级处理样板的 `getTooltip` / 方向后缀）；
- [ ] 核心标签判断全部经过 `TagAwarePatternDetails`；若新增核心调用点，不要重新写死 `instanceof TaggedPatternDetails`。

### 可选模组兼容接口

- [ ] `compat.advancedae`：`AdvProcessingPattern` / `IAdvPatternDetails` 方向映射、`AdvPatternDetailsEncoder.encodeProcessingPattern`、`AdvPatternEncoderMenu.decodeInputPattern` / `update`、`AECraftingPattern` 可继承性、`QuantumCrafterEntity.makeCraftingRecipeList`、`EncodedPatternItem` 的 `getTooltipEntryLine`；
- [ ] `compat.advancedae_support`：确认包装器未被移入 Mixin 包，`getDefinition` / `getInputs` / `getOutputs` / 方向查询仍委托正确；
- [ ] `compat.extendedaeplus`：`StrictMolecularAssemblerPattern` 对输入成员池的严格检查；
- [ ] `compat.de`：Data Energistics 编码返回点、Data Sanctum Interface 与红石调谐样板供应器签名；`DataEnergisticsCompat` 保持在 `compat.de_support`；
- [ ] `mods.toml` 可选依赖与各 `...CompatPlugin` 的目标模组判断；未安装可选模组时不应加载对应 Mixin。

### 计算树

- [ ] `CraftingTreeNode`、`CraftingTreeProcess` 构造器与内部字段；
- [ ] `CraftingCalculation` / `CraftingSimulationState` 的递归、扣产出和计划生成；
- [ ] `NetworkCraftingProviders` / `ProviderState` 的内部类与 `mount`；
- [ ] `PatternDetailsTooltip` 的输出显示；
- [ ] `CraftingPlanSummary.fromJob` 的条目结构。

### CPU 执行

- [ ] `CraftingCpuLogic.insert` 的签名和顺序；
- [ ] `ExecutingCraftingJob` 构造器、`CraftingDifferenceListener`、`waitingFor`、`finalOutput`、`remainingAmount`；
- [ ] `ElapsedTimeTracker.decrementItems`；
- [ ] `CraftingLink.insert` 和 `isStandalone` 行为；
- [ ] `writeToNBT` / `readFromNBT`、重规划后的 `job` 替换；
- [ ] `CraftingCpuLogicMixin` 的反射构造器（见第 5.4 节）；
- [ ] AdvancedAE `AdvCraftingCPULogic` 及其 `ExecutingCraftingJob` 对标签等待/最终产物/停滞重规划的移植是否仍完整。

### 界面与网络

- [ ] `CraftAmountMenu` / `CraftAmountScreen`；
- [ ] `SetProcessingPatternAmountScreen`；
- [ ] `SetStockAmountMenu` / `SetStockAmountScreen`；
- [ ] `IOBusMenu` / `IOBusScreen` / `ExportBusScreen` 的实际类名和继承关系；确认 `ExportBusPartMixin` / `IOBusPartMixin` 的 `net.pedroksl.advanced_ae.*` 排除保护仍有效；
- [ ] `ScreenStyle` 控件布局与 `getWidget` 注入；
- [ ] NeoForge `RegisterPayloadHandlersEvent`、payload 注册和客户端 handler 隔离；
- [ ] `ClientTagListHandler` 对不同屏幕类型的判断（避免误把配置槽列表当成终端请求列表）。
- [ ] AdvancedAE 高级样板编码器屏幕 `AdvPatternEncoderScreen` / `AdvPatternEncoderMenu` 的控件与输入行渲染；
- [ ] AdvancedAE 自带的 ME 输入输出总线 / ME 高级 IO 总线 / 库存输出总线不接入标签兼容；AE2 原版 Import/Export Bus 标签兼容保留。

### 数据与缓存

- [ ] `TagsUpdatedEvent` 是否仍可用于清成员缓存；
- [ ] 客户端配方是否仍把 `Ingredient.TagValue` 展开成物品列表（`RecipeTags` 的成员集合反查兜底是否有效）；
- [ ] 标签成员相同 id 集合时的归一规则与客户端/服务端一致性。

### 不要忘记的验证

- [ ] 构建通过不代表 mixin 注入成功；启动客户端，打开编码终端、合成数量界面、ME Interface 配置、Import Bus 配置、Export Bus 配置、ExtendedAE ME 扩展接口 / ME 超大接口配置；
- [ ] 分别安装 AdvancedAE、ExtendedAE-Plus 时验证高级样板编码器、量子合成器、量子计算机与超级装配矩阵；也验证不安装这些可选模组时能正常启动（插件应跳过对应 Mixin）；
- [ ] 普通（无标签）AE2 合成仍正常；
- [ ] 带标签任务与普通任务可并行；
- [ ] 旧存档/旧样板加载无崩溃；
- [ ] 项目打包和 IDEA 构建中没有旧包 class 残留。

---

## 7. 测试与复现

### 测试环境

开发/测试工程使用 `runClient`（单人存档）和 `runServer`。`devmods/` 放运行时依赖；需要测试可选兼容层时放入 Data Energistics、AdvancedAE、ExtendedAE、ExtendedAE-Plus 以及它们需要的 geckolib、ae2wtlib、Glodium 等依赖；测试配方和测试标签位于 `test-datapack/`。

将 `test-datapack/` 复制到存档的 `datapacks/` 目录后进入存档。当前数据包包含：

- 配方：`test_custom_tag`、`test_diamond_emerald_netherite`、`test_mixed_tag_member`、`test_multi_node_same_tag`、`test_smithing_tag`、`test_stonecutting_tag`；
- 标签：`ae2_tagcraft:test_planks`。

### 构建

```bash
# 需要 JDK 21；按本机环境设置 JAVA_HOME
./gradlew --no-daemon build
# 离线环境可加 --offline
# Windows 使用 gradlew.bat
```

需要 JDK 21。编译依赖放在 `devmods/`（默认，已被 Git 忽略），或用 `-Pae2tagcraft.modsDir=/path/to/mods` 指向整合包 `mods` 目录。产物为 `build/libs/ae2_tagcraft-1.3.0.jar`。
改代码后需要重启客户端；只跑 `compileJava` 不等于完成构建。

### 关键回归用例

1. **具体请求 × 标签输出**
   - 请求橡木木板，样板随机产出 `#planks`；
   - 期望：`T ⊄ {oak_planks}`，该样板不能作为可行路径，不能拿其他木板成员完成。

2. **标签请求 × 任意成员**
   - 请求 `#planks`；
   - 期望：任意木板成员都能完成；`remainingAmount` 按实际返回数量扣减。
   - 请求 1 个、样板一次产出 4 个并一次返回：剩余 1 → 0，多余 3 个留在网络；
   - 请求 4 个、逐个返回：4 → 3 → 2 → 1 → 0。

3. **混合配方**
   - 标签槽允许标签成员，具体槽必须匹配具体物品；
   - 期望：不能把具体槽当成标签槽，也不能重复计数。

4. **单产多 + 满背包/满存储**
   - 请求者背包或目标存储满时；
   - 期望：不丢物品，未接收部分回网络；CPU 计数按实际返回数量（见 2.4），不是按样板总产出预扣。

5. **非终端请求宿主**
- ME Interface（方块 + Part）：齿轮数量界面 → “转为请求标签” → 选择标签 → 保存；接口库存按标签成员合计，缺料时请求标签；
- Import Bus（AE2 原版）：中键配置槽 → 选择标签；导入接受标签任意成员；列出全部物品标签；
- Export Bus（AE2 原版）：中键配置槽 → 选择标签 → 正常导出/缺货合成卡请求；无合成卡列出全部物品标签，有合成卡只列出可合成标签；
- 再次打开选择器可恢复普通物品；空 Import/Export Bus 配置槽不弹选择器；
- ExtendedAE ME 扩展接口 / ME 超大接口：复用 Interface 配置流程；翻页后各页配置槽、标签库存汇总、任意成员出货与缺料请求正常；
- **不再测试/不支持**：AdvancedAE 自带的 ME 输入输出总线（ImportExportBus）、ME 高级 IO 总线（AdvancedIOBus）、库存输出总线（StockExportBus）；ExtendedAE 扩展输入/输出端口（该模组已有标签输入/输出端口）；
- Storage Level Emitter 不接入（不是请求发起者）。

6. **CPU 存档/重载**
   - 标签任务执行中途保存、退出、重进；
   - 期望：`waitingFor`、剩余数、标签任务状态正确恢复，继续交付；不因旧 `finalExpected` NBT 字段或重规划状态崩溃。

7. **重规划兜底**
   - 使用旧计划或人为制造不满足需求的产出；
   - 期望：退回库存 → 重算剩余 → 最多 6 次；无法补齐时取消任务而不是卡死。

8. **界面**
   - 标签选择器标题与提示不重叠；
   - 不同 GUI 缩放/中英文/长标签名；
   - 空候选列表、滚轮翻页、恢复按钮；
   - 数量界面转换标签后数量保留（终端请求和 Interface 数量界面分别验证）。

9. **并发任务隔离**
   - 标签任务与普通无标签任务同时运行；
   - 期望：普通任务仍走 AE2 原生 `insert`，计数和交付不受标签任务影响。

10. **AdvancedAE 高级处理样板**
   - 高级样板编码器读取带标签的标准 AE2 处理样板，转换为高级处理样板并保留 `TagPatternData`；
   - 在编码器中修改输入方向后标签数据不丢失；输入行显示 `#` 标记；
   - tooltip 中标签输入替换被覆盖的具体输入并保留方向后缀（如 `使用: 4 x #c:gems (U)`，不再出现被替换的数据水晶）；标签产出按标签显示；
   - 在高级样板供应器 / 量子计算机任务中按标签池匹配方向与输出。

11. **AdvancedAE 量子合成器**
   - 放入带标签的合成样板：应被识别并按标签成员池取料、产出；
   - 处理样板不适用于量子合成器（只接受合成样板）。

12. **AdvancedAE 量子计算机**
   - 带标签最终产出/标签请求在量子计算机上能等待、匹配、交付并完成；停滞时能按核心相同规则重规划。

13. **ExtendedAE-Plus 超级 / 终极超级装配矩阵**
   - 标签输入保留完整成员池，任意成员都能被消耗，不会只接受标签的第一个成员。

14. **可选模组缺失**
   - 移除 AdvancedAE / ExtendedAE-Plus / Data Energistics 等可选模组时，模组仍能启动；对应 Mixin 配置由插件跳过，不出现类加载或 Mixin 注入错误。

---

## 8. 已知限制（与 README 同步）

- 标签输出目前仅支持处理样板；合成、切石、锻造样板的输出槽尚未支持标签。
- 标签输出匹配保守（`T ⊆ S`）；部分重叠的标签输出不会被视为可行路径。
- 自动请求宿主已做部分适配：当前覆盖 AE2 的 ME Interface、Import Bus、Export Bus，ExtendedAE 的 ME 扩展接口 / ME 超大接口，以及 Data Energistics 的 Data Sanctum Interface 与红石调谐样板供应器；Storage Level Emitter 与 AdvancedAE 的总线物品未适配。
- **AdvancedAE 的 ME 输入输出总线（ImportExportBus）、ME 高级 IO 总线（AdvancedIOBus）、库存输出总线（StockExportBus）不做标签兼容**；**ExtendedAE 的扩展输入/输出端口不做额外兼容**（该模组已有标签输入/输出端口）；AE2 原版 Import Bus / Export Bus 仍支持标签。
- AdvancedAE 量子计算机、高级处理样板和量子合成器已适配（量子合成器仅支持合成样板、不支持处理样板）；AdvancedAE 总线物品未适配；NeoECOAE 兼容层未实现。
- Data Energistics 兼容不包含三位一体合成系统；Data Sanctum Interface 的 unlimited 映射槽不做标签聚合；红石自动请求只在标签产出位于主输出/第一输出位置时生效；Data Energistics 长数字确认下的标签请求受 AE2 的 `int` 数量路径限制。
- AE2 存储槽仍只能存一种物品；Interface 会把未配置的槽位作为标签溢出，但如果所有槽位都被其他配置占用，混合标签池仍受限制。
- Export Bus 需要合成时每次按 1 个标签单位发起请求。
- 终端请求标签的选择器只列出存在“直接产出标签”样板的标签；自动请求宿主配置槽在无合成卡时列出全部物品标签，有合成卡（Interface / Export Bus）时只列出可合成标签。
- AdvancedAE 高级处理样板 tooltip 把标签输入作为输入行显示并替换被覆盖的具体输入（方向后缀如 `(U)` 挂在标签行）；普通 AE2 样板 tooltip 仍使用“标签需求 / 标签产出”属性行。
- 标签 id 归一规则是：成员集合相同的多个标签取字典序最小 id；改变此规则会影响已编码样板。
- 标签成员在运行时由数据包/注册表解析；任务运行中修改标签可能导致规划与执行不一致。
