# AE2 Tag Craft 1.0.0 / 发行说明

**Minecraft 1.21.1 · NeoForge 21.1.248+ · AE2 19.2.18+ · AGPL-3.0-or-later**

---

## English

AE2 Tag Craft adds tag-aware inputs, outputs, and requests to AE2 patterns. Instead of binding a pattern to one concrete item when it is encoded, patterns can work with the whole tag pool during crafting calculation and automatic dispatch.

### Tag inputs

- Tag inputs (`#namespace:path`) are supported on crafting, processing, stonecutting, and smithing patterns.
- Processing patterns expose a "replace with tag" action from the middle-click amount screen.
- Recipe-based patterns capture tag ingredients automatically when encoded.
- The encoding terminal has a "tag replacement" toggle with all four pattern modes; turn it off to encode only concrete items.
- Dispatch combines members of the tag when a single item is insufficient, and refuses the whole push if the simulated total cannot be met.
- Mixed tag and concrete inputs stay distinct per slot, so concrete slots are neither treated as tag slots nor counted twice.

### Tag outputs (processing patterns)

- A processing pattern output can be marked as a tag, meaning "this craft returns a random member of this tag".
- Pattern tooltips identify tag outputs.
- A tag output is usable only when every member of the output tag is acceptable for the demand (`T ⊆ S`). Concrete item requests are never satisfied by another member of the same tag.
- When the demand itself is a tag (a tag request or a tag input), any member of that tag satisfies the waiting output; a concrete item request still requires that exact item.
- If a plan made with an older version or an irregular path produces a member that does not satisfy the demand, the CPU returns its inventory to the network and replans the remaining output. Up to six retries are attempted, and a job that still cannot be completed is cancelled rather than left hanging.
- For multi-output patterns, the whole craft's outputs count; progress follows the amount actually accepted by the requester, and leftovers are returned to the network instead of being lost.

### Requesting a tag

- The vanilla amount screen gains a "request tag" action. The resulting request accepts any member of the tag.
- Only tags that the current item belongs to and that have patterns able to produce them are offered.
- "Craft only what is missing" pools stock across all members of the tag.
- Missing items are reported under the tag key and displayed as a pooled amount in the plan screen.

### Requirements and installation

- Minecraft 1.21.1
- NeoForge 21.1.248 or newer
- AE2 19.2.18 or newer
- Put `ae2_tagcraft-1.0.0.jar` in the `mods` folder. Both client and server need the mod.
- No additional dependencies. NeoECOAE 21.2.3+ is declared as an optional dependency, but its compatibility layer is not implemented yet.

### Known limitations

- Tag outputs are supported for processing patterns only; crafting, stonecutting, and smithing pattern outputs cannot be tagged yet.
- Tag output matching is conservative (`T ⊆ S`); partially overlapping tag outputs are not treated as valid paths.
- AdvancedAE's quantum computer uses its own `AdvCraftingCPULogic`; tag outputs and tag requests do not work there yet. Wrapping an `AdvProcessingPattern` with a tag currently loses its direction mapping.
- The Data Energistics trinity crafting system is not supported.
- NeoECOAE compatibility is not implemented yet.
- Tags are resolved from the runtime data pack / registries. After a data pack reload, cached members in already-decoded patterns may differ from those used by planning and execution; reinsert patterns after tag changes, or avoid changing tags while jobs are running.
- Tags with identical member sets are normalized to the lexicographically smallest tag id, consistently on client and server.

### License

AGPL-3.0-or-later.

---

## 中文

AE2 Tag Craft 为 AE2 样板加入标签（tag）语义：样板不再在编码时绑定到某一个具体物品，而是在合成计算和自动发货阶段按整个标签池工作。

### 标签输入

- 合成、处理、切石、锻造四种样板都支持 `#namespace:path` 形式的标签输入。
- 处理样板可从中键数量界面执行「替换为标签物品」，从物品所属标签中选择。
- 配方类样板在编码时会自动记录配方中的标签配料。
- 编码终端右上角提供「标签替换」开关，覆盖四种样板模式；关闭后只记录具体物品。
- 发货时按标签成员凑量，一种不够会自动换用其他成员；先模拟汇总，汇总不足时整单不推送。
- 标签与具体物品混合的配方按槽位区分，具体物品槽不会被当成标签槽，也不会重复计数。

### 标签产出（处理样板）

- 处理样板的输出槽可以标记为标签，语义是「本次产出是该标签的随机成员」。
- 样板提示中会标明标签产出。
- 合成计算中，标签输出只有在全部成员都属于需求集合（`T ⊆ S`）时才计入；请求具体物品时，同标签的其他成员不算。
- CPU 等待标签产出时，只有需求本身是标签（根请求为标签，或输入为标签需求）才接受该标签内的任意成员；请求具体物品时必须返回该具体物品。
- 旧版本计划或异常路径中若实际产出不满足需求，CPU 会把库存退回网络并重算剩余产出；最多重试 6 次，无法补齐时取消任务而不是卡死。
- 单产多配方或样板会按整批产出计算；进度按请求者实际接收量推进，多余产出退回网络，不会吞物品。

### 请求标签

- 原版「合成数量」界面新增「转为请求标签」按钮，结果接受标签内的任意成员。
- 只列出当前物品所属、且网络中存在能直接产出该标签的样板的标签。
- 「仅合成缺少数量」会按标签全部成员的库存汇总扣减。
- 缺料记在标签键名下，计划界面按标签成员池汇总显示可用量。

### 环境与安装

- Minecraft 1.21.1
- NeoForge 21.1.248 及以上
- AE2 19.2.18 及以上
- 将 `ae2_tagcraft-1.0.0.jar` 放入 `mods` 目录，客户端与服务端都需要安装。
- 无额外必需依赖。NeoECOAE 21.2.3+ 作为可选依赖声明，但兼容适配尚未实现。

### 已知限制

- 标签产出目前仅支持处理样板；合成、切石、锻造样板的输出槽尚未开放标签。
- 标签输出采用保守匹配（要求 `T ⊆ S`）；部分重叠的标签输出不会被视为可行路径。
- AdvancedAE 的量子计算机使用独立的 `AdvCraftingCPULogic`，目前不支持标签产出与标签请求；带方向映射的高级处理样板（`AdvProcessingPattern`）套标签后会丢失方向信息。
- 数据能源学的三位一体合成系统尚未适配。
- NeoECOAE 兼容适配尚未实现。
- 标签成员由运行时的数据包与注册表决定。数据包重载后，已解码样板缓存中的成员可能与合成计算、执行时读取的成员不一致；建议标签变更后重新装回样板，或避免在任务执行期间修改标签。
- 成员集合完全相同的多个标签会按 id 字典序取最小者归一，客户端与服务端行为一致。

### 许可

AGPL-3.0-or-later。
