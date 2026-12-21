# AE2 Tag Craft 1.1.0 / 发行说明

**Minecraft 1.21.1 · NeoForge 21.1.248+ · AE2 19.2.18+ · AGPL-3.0-or-later**

---

## English

### Tag requests in automatic request hosts

- AE2 ME Interface (block and part): the gear menu that sets the stock amount now has a "Request Tag" button.
- AE2 Export Bus: middle-clicking a config slot opens the tag picker.
- A config slot stores the original item with a tag marker, so the normal item UI remains usable and the slot can be restored to a concrete item.
- The Interface counts all members of the configured tag in its storage as pooled stock, requests the missing amount as a tag, and accepts any tag member returned.
- The Export Bus exports any available member of the configured tag; when none is available and a Crafting Card is installed, it requests the tag.
- Only tags that the slot's item belongs to and that the network can directly produce are offered.

### CPU completion counter

- The CPU remaining counter now follows vanilla AE2's `CraftingCpuLogic.insert` behavior.
- `remainingAmount` starts at the requested amount and is reduced by the amount of final output actually returned.
- A job completes only when `remainingAmount` reaches zero; the old `finalExpected` pre-deduction logic was removed.
- For standalone terminal requests, the returned final items are delivered to ME network storage.

### UI

- Fixed overlapping text in the tag request picker: header and hint are on separate lines, and the panel width accounts for both.

### Requirements and installation

- Minecraft 1.21.1
- NeoForge 21.1.248 or newer
- AE2 19.2.18 or newer
- Put `ae2_tagcraft-1.1.0.jar` in the `mods` folder. Both client and server need the mod.

### Known limitations

- Tag requests in automatic hosts are implemented for AE2's ME Interface and Export Bus only.
- Storage Level Emitter is not a crafting requester and is not included.
- ExtendedAE, AdvancedAE, and Data Energistics request hosts are not adapted yet.
- Interface tag stock is pooled across the Interface's storage slots. AE2 storage slots still hold one item type each, so a large mixed-member tag pool may need more than one slot.
- Export Bus requests the configured tag one unit at a time when it has to craft.
- The tag picker only offers tags that have patterns directly producing the tag.

### License

AGPL-3.0-or-later.

---

## 中文

### 自动请求宿主支持标签请求

- AE2 ME Interface（方块和 Part）：设置库存数量的齿轮界面新增「转为请求标签」按钮。
- AE2 Export Bus：鼠标中键点击配置槽打开标签选择界面。
- 配置槽仍保存原物品并附带标签标记，所以原版物品界面仍可使用，也可以恢复成普通物品。
- Interface 把接口存储内该标签的全部成员合计为库存，按缺少数量请求标签，任何成员返回都计入。
- Export Bus 导出时从标签成员中任取可用成员；没有可用成员且装有合成卡时请求标签。
- 只列出当前物品所属、且网络内能直接产出的标签。

### CPU 完成计数

- CPU 剩余数改为完全按原版 `CraftingCpuLogic.insert` 的语义。
- `remainingAmount` 初始为请求数量，每次按实际返回的最终产物数量扣减。
- 只有 `remainingAmount` 归零才完成任务；移除了旧的 `finalExpected` 预扣逻辑。
- 终端独立请求的产物交回 ME 网络存储。

### 界面

- 修复标签选择界面文字重叠：标题和提示分成两行，面板宽度同时考虑两行文字。

### 环境与安装

- Minecraft 1.21.1
- NeoForge 21.1.248 及以上
- AE2 19.2.18 及以上
- 将 `ae2_tagcraft-1.1.0.jar` 放入 `mods` 目录，客户端与服务端都需要安装。

### 已知限制

- 自动请求宿主的标签支持只做到 AE2 的 ME Interface 与 Export Bus。
- Storage Level Emitter 不是合成请求发起者，本次不接入。
- ExtendedAE、AdvancedAE、Data Energistics 的自动请求宿主尚未适配。
- Interface 的标签库存跨接口存储槽位合计；AE2 存储槽仍只能存一种物品，大数量混装可能需要多个槽位。
- Export Bus 需要合成时每次按 1 个标签单位发起请求。
- 标签选择界面目前只列出存在「直接产出标签」样板的标签。

### 许可

AGPL-3.0-or-later。
