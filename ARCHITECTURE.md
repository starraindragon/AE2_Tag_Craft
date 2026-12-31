# AE2 Tag Craft Developer Guide (1.3.0)

> For developers who want to modify, fix, or port AE2 Tag Craft.
> This is not a class-by-class API reference. Read **Core Semantics** and **Mixin Risks** first, then look up individual files as needed.

**Last verified against:** 1.3.0 · Minecraft 1.21.1 · NeoForge 21.1.248+ · AE2 19.2.18+

| Mod | Minecraft | NeoForge | AE2 |
|---|---|---|---|
| 1.3.0 | 1.21.1 | 21.1.248+ | 19.2.18+ |

Related documents:

- [README.md](README.md): player-facing features and installation
- [ARCHITECTURE.zh-CN.md](ARCHITECTURE.zh-CN.md): 简体中文开发者导读
- [test-datapack](test-datapack/): test recipes and test tags

---

## 1. Scope and Design Goals

AE2's native patterns plan, dispatch, and execute in terms of concrete item keys. AE2 Tag Craft adds a **tag-pool layer** without changing AE2's native pattern components:

- A pattern input slot can mean "any member of this tag is acceptable";
- A processing pattern output can mean "this craft returns a random member of this tag";
- A player can request "any one item from this tag";
- The ME Interface, vanilla AE2 Import Bus / Export Bus, and the ExtendedAE ME Ex Interface / ME Oversize Interface (which reuse AE2 `InterfaceLogic`) can hold a tag in a config slot and work against the tag pool;
- Data Energistics' non-trinity request hosts (Data Sanctum Interface and its Large/Part variants, plus redstone-tuned automatic pattern provider requests) use the same tag semantics;
- AdvancedAE's quantum computer, advanced processing patterns, and Quantum Crafter use the same tag semantics (see the compatibility layer);
- ExtendedAE-Plus's super/ultimate super molecular assemblers keep the full tag-member pool for tag inputs;
- Crafting calculation, dispatch, CPU delivery, and the plan screen all use the same conservative rules.

### Explicitly out of scope / not supported yet

Unless the design and this document are updated first, the following are outside 1.3.0:

- tag requests/crafting semantics for fluids and chemicals;
- NeoECOAE CPU, pattern, and execution logic;
- Data Energistics trinity crafting system support;
- Data Sanctum Interface unlimited mapping slots with tag aggregation;
- the Storage Level Emitter (it is not a crafting requester);
- tag compatibility for AdvancedAE's own ME Import/Export Bus (`ImportExportBus`), ME Advanced IO Bus (`AdvancedIOBus`), and Stock Export Bus (`StockExportBus`);
- tag compatibility for ExtendedAE's Extended Import/Export ports (the mod already provides tag input/output ports);
- tag outputs for crafting, stonecutting, and smithing patterns (only processing patterns support tag outputs today).

AE2's native encoded pattern components (`ENCODED_*`) are left untouched. Tag data is stored in a custom component; old patterns without that component keep their original behavior.

### Compatibility layer

Optional-mod compatibility is kept out of the core packages:

- The core recognizes tag-aware patterns through the common interface `ae2.TagAwarePatternDetails` (`ae2tagcraft$hasTagOutputs()` / `ae2tagcraft$resolveOutput(GenericStack, List<AEKey>)`). Core call sites do not require a wrapper to extend `TaggedPatternDetails`; tag requests, planning, CPU execution, and network pattern indexing all check this interface;
- **Data Energistics**: Mixin config `ae2_tagcraft_de.mixins.json`, package `compat.de` (`DataEnergisticsCompatPlugin`, `compat.de.mixin`, `compat.de.client`). The ordinary reflection helper lives outside the Mixin package in `compat.de_support.DataEnergisticsCompat`; core mixins only call this helper;
- **AdvancedAE**: Mixin config `ae2_tagcraft_advanced_ae.mixins.json`, package `compat.advancedae` (`AdvancedAECompatPlugin` plus `compat.advancedae.mixin`). Ordinary wrappers/helpers live in `compat.advancedae_support` (`TaggedAdvProcessingPattern`, `TaggedAECraftingPattern`, `QuantumCrafterCompat`);
- **ExtendedAE-Plus**: Mixin config `ae2_tagcraft_extendedae_plus.mixins.json`, package `compat.extendedaeplus` (`ExtendedAEPlusCompatPlugin` plus `compat.extendedaeplus.mixin`);
- **ExtendedAE**: the ME Ex Interface and ME Oversize Interface reuse AE2 `InterfaceLogic`, so no additional compatibility package, dedicated mixin, or `mods.toml` dependency declaration is needed (it is a tested compatibility environment only); Extended Import/Export ports are not targeted;
- Optional mods are `compileOnly` dependencies and are not bundled. The dependencies declared `optional` in `mods.toml` are Data Energistics `[3.3.5,)`, AdvancedAE `[1.6.12,)`, ExtendedAE-Plus `[1.6.3,)`, and NeoECOAE `[21.2.3,)`. The first three have dedicated Mixin configs guarded by their `...CompatPlugin` and are skipped when the target mod is absent; NeoECOAE has only the dependency declaration and no compatibility layer yet, and absence of any of them does not affect loading;
- **Mixin package rule**: every package named by a `package` field in `ae2_tagcraft*.mixins.json` (and its subpackages) is a Mixin package. Do not put ordinary helper classes there and reference them from other mixins/classes: loading fails with `IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly`. Keep only registered Mixin classes and the config plugin in those packages; place helpers in sibling packages such as `compat.advancedae_support` and `compat.de_support`. When moving a package, also remove the old source files and old `.class` outputs from the IDEA project;
- Data Energistics compatibility does not touch trinity classes. It covers ordinary AE2 CPU, virtual output completion, processing-pattern matching, Data Sanctum Interface, and redstone-tuned pattern-provider requests. Pattern-encoding finalization points (`EncodedPatternRecipeReference.applyProcessingRecipeMetadata` and `PackagedPatternEncoding.complete`) are wrapped so crafting, stonecutting, smithing, and processing patterns receive `TagPatternData` on the actual encoding paths;
- AdvancedAE compatibility covers the quantum computer execution layer, advanced processing patterns (encoder, direction retention, tooltip), and the Quantum Crafter (crafting patterns only); AdvancedAE's own ME Import/Export Bus, ME Advanced IO Bus, and Stock Export Bus are deliberately not supported (vanilla AE2 Import Bus / Export Bus remain supported by the core layer);
- ExtendedAE-Plus compatibility preserves the full tag-member pool on strict molecular assembler pattern inputs.

---

## 2. Core Semantics (the contract)

This section is the contract for code and tests. Check it before changing planning, stock matching, or CPU delivery.

### 2.1 Demand set S and tag output T

A demand in the crafting tree is the set `S` of acceptable items:

- a concrete item request: `S` contains only that item;
- a tag request: `S` contains every member of the tag;
- a tag input slot: its acceptable set is also every member of the tag.

A tag output `T` means "this craft returns a random member of `T`". The conservative rule is:

```text
T guarantees satisfying S  <=>  every member of T is in S  <=>  T ⊆ S
```

The implementation entry point is `core/TagRules.guaranteedCovers(produced, demand)`. Partial overlap is not a valid path; "sometimes the random roll gives us the right member" is not "guaranteed to complete".

Consequences:

- a concrete item request is not completed by a different member of the same tag;
- a tag request or tag input accepts any member of that tag;
- tag-output usability is enforced jointly by `CraftingTreeProcessMixin` and `TaggedPatternDetails.ae2tagcraft$resolveOutput`.

### 2.2 Pattern inputs

- Processing patterns can bind an input slot to a tag pool through "Replace With Tag";
- recipe-based patterns (crafting, stonecutting, smithing) record tag ingredients from the recipe during encoding;
- tag inputs combine members of the tag and allow mixing different members;
- a tag slot and a concrete item slot must not be merged. Newly encoded patterns store `slotTags` (slot to tag id); old patterns without slot bindings use the legacy fallback path;
- the encoding terminal's "Tag Substitution" toggle only affects future encodings. When disabled, only concrete items are recorded.

### 2.3 Tag outputs and waiting outputs

- a tag output `T` participates in planning only when `T ⊆ S`;
- planning uses a representative member as an index/simulation key, but the branch is valid only when every member of the tag is in the demand set;
- the CPU waiting inventory (`waitingFor`) can contain both concrete item keys and `AETagKey`;
- when a concrete item is returned, the CPU consumes matching concrete waiting keys and tag waiting keys that contain that member;
- if the job's final output is a concrete item, it must match exactly; if the final output is a tag key, any member counts as final output;
- if an old save or unusual plan returns an output that does not satisfy the demand, the CPU returns its inventory to the network and replans the remaining output, up to 6 retries. If it still cannot complete, the job is cancelled instead of hanging forever.

### 2.4 CPU completion counter (1.1.0)

The CPU's `remainingAmount` starts at `plan.finalOutput().amount()`, which is the **requested amount**. On each returned final output:

```text
remainingAmount = max(0, remainingAmount - amount actually returned in this insert)
```

Only when it reaches zero does the job call `finishJob(true)`. Current behavior matches AE2's native `CraftingCpuLogic.insert`:

- it is not pre-deducted from total pattern output;
- it is not reduced by what the requester accepted (`link.insert` return value);
- returning a stack of N deducts N; returning one item at a time deducts one at a time;
- `CraftingCpuLogicMixin` only intercepts jobs with tag waiting entries or a tag final output. Other jobs keep using AE2's native `insert`, so injections from other mods (for example Data Energistics' `@WrapOperation`) are preserved.

For a standalone terminal request (`CraftingLink.isStandalone()`), the caller (ME network storage) receives the final items; whatever the requester did not accept is also stored by the caller, so no items are voided.

> Note: the `finalExpected` pre-deduction logic introduced in 1.0.0 was removed in 1.1.0. Do not restore it from old docs or commits.

### 2.5 Automatic request hosts

- Only hosts explicitly configured with a tag target use tag-pool semantics; a concrete item config uses vanilla exact matching.
- **ME Interface**: the gear menu for a config slot can convert it to a tag. All members of the tag in Interface storage are pooled as tag stock; missing stock triggers a request for any member of the tag; any returned member counts. Mixed members can overflow into unconfigured storage slots; if all slots are configured, AE2's one-item-type-per-storage-slot limit still applies (see section 8).
- **Import Bus (vanilla AE2)**: middle-clicking a config slot can convert it to a tag. The import filter accepts every member of the configured tag. The Import Bus has no Crafting Card upgrade.
- **Export Bus (vanilla AE2)**: middle-clicking a config slot can convert it to a tag. Normal export picks any available tag member; when none is available, or in CRAFT_ONLY mode with a Crafting Card, it requests the tag from the network.
- **ExtendedAE ME Ex Interface / ME Oversize Interface**: these reuse AE2 `InterfaceLogic`, so tag configuration, member-pool stock aggregation, and missing-stock automatic requests follow the Interface path above with no dedicated Mixin.
- **AdvancedAE buses are not supported**: AdvancedAE's own ME Import/Export Bus (`ImportExportBus`), ME Advanced IO Bus (`AdvancedIOBus`), and Stock Export Bus (`StockExportBus`) are not tag-compatible; the core mixins exclude `net.pedroksl.advanced_ae.*` subclasses. Vanilla AE2 Import Bus / Export Bus keep tag support.
- The config slot still stores the original item key, with the tag id in that item's `SLOT_TAG` component, so it can be restored to a concrete item.
- Automatic-host config pickers list every tag the configured item belongs to when no Crafting Card is installed. With a Crafting Card (Interface / Export Bus), they list only tags that have at least one member with a crafting pattern; Import Bus has no Crafting Card and lists all tags. The terminal tag-request picker still limits candidates to tags the network can directly produce through a tag-output pattern.
- AdvancedAE advanced processing pattern tooltips replace the covered concrete input with the tag input line (keeping direction suffixes, e.g. `Uses: 4 x #c:gems (U)`). Ordinary AE2 pattern tooltips still use the `Tag Requirement` / `Tag Output` property rows.

### 2.6 Tag member normalization

When several tags have identical member sets, the lexicographically smallest id is used consistently: the client identifies tags by member set, while the server uses the `TagValue` id. This keeps client display and server encoding consistent. Changing the normalization rule changes the tag ids stored in already encoded patterns.

---

## 3. Architecture

Sources live under `src/main/java/com/xing_yu_dragon/ae2tagcraft/`.

### core/

Mostly independent of AE2. `TagRules` is pure logic; `TagStack` uses Minecraft `ResourceLocation` and codecs for its data shape.

- `TagStack`: tag id plus amount;
- `TagRules`: `guaranteedCovers(produced, demand)`, i.e. `T ⊆ S`.

### mc/

Minecraft tag and recipe access, independent of AE2:

- `ItemTagMembers`: member cache, reverse lookup by member set, cache clearing on `TagsUpdatedEvent`, and lexicographic tie-breaking for identical member sets;
- `RecipeTags`: extracts tags from vanilla `Ingredient`; uses `TagValue` on the server and member-set fallback on the client;
- `SmithingIngredients`: reads the template/base/addition ingredients of smithing recipes (vanilla does not expose them through `getIngredients()`).

### ae2/

AE2 adaptation, tag keys, pattern data, and calculation helpers:

- `AETagKey` / `TagKeys` / `TagKeyType`: tag keys registered on AE2's `AEKeyType`;
- `TagPatternComponents`: `TAG_PATTERN` (pattern attachment) and `SLOT_TAG` (config-slot marker);
- `TagPatternData` / `SlotTag`: tag inputs, tag outputs, and slot-to-tag bindings on a pattern;
- `TagAwarePatternDetails`: common tag-pattern capability interface (`ae2tagcraft$hasTagOutputs` / `ae2tagcraft$resolveOutput`); core checks no longer require wrappers to extend `TaggedPatternDetails`;
- `TaggedPatternDetails`: splits inputs into concrete and tag pools, resolves tag outputs, and provides the tag-replaced tooltip input list (`ae2tagcraft$getTooltipInputs`);
- `TaggedMolecularPatternDetails`: implements `IMolecularAssemblerSupportedPattern` for crafting, stonecutting, and smithing patterns;
- `TagPatterns`: wraps/decodes pattern details;
- `TagConfigKeys`: parsing/removing the tag marker on ME Interface / Import Bus / Export Bus (and Interface-logic-compatible) config slots;
- `TagRequestSupport`: candidate-tag calculation and network helper for automatic hosts;
- `TagAwarePartitionList`: Import Bus filter wrapper that accepts tag members;
- `CraftingTreeProcessTagExt`, `CraftingProviderIndexSupport`: planning and pattern-index helpers;
- `TagSlotLookup`, `TagSubstitutionToggle`: small interfaces used by the encoding terminal and screens.

### client/

Loaded on the client only:

- `TagKeyClientSetup` / `TagKeyRenderHandler`: tag-key rendering;
- `TagSelectionScreen`: tag selection for processing pattern slots, with member preview and restore entry;
- `TagRequestPickerScreen`: shared picker for terminal tag requests and config-slot tag selection;
- `TagSelectionStyle`, `TagSlotMemory`: screen style and the remembered slot semantic when opening an amount screen.

### net/

Client/server data:

- `TagListPayload`: terminal tag-request candidates;
- `ConfigTagListPayload`: candidates for automatic-host config slots (slot, current tag, tags);
- `ClientTagListHandler`: opens the matching picker on the client.

### compat/

Optional-mod compatibility packages. Each package's `...CompatPlugin` skips its Mixin config when the target mod is absent:

- `compat/advancedae/mixin`: `AdvCraftingCPULogicInvoker`, `AdvCraftingCPULogicMixin`, `AdvElapsedTimeTrackerInvoker`, `AdvExecutingCraftingJobAccessor`, `AdvTaskProgressAccessor`, `TagPatternsAdvancedAEMixin`, `AdvPatternEncoderMenuMixin`, `AdvProcessingPatternTooltipMixin`, `QuantumCrafterEntityMixin`, plus client `AdvPatternEncoderScreenMixin`;
- `compat/advancedae_support`: `TaggedAdvProcessingPattern` (extends `AdvProcessingPattern`, keeps direction mapping), `TaggedAECraftingPattern` (extends `AECraftingPattern`), `QuantumCrafterCompat` (Quantum Crafter decode entry);
- `compat/extendedaeplus/mixin/StrictMolecularAssemblerPatternMixin`: keeps the full tag-member pool for strict molecular assembler pattern inputs;
- `compat/de/mixin` and `compat/de/client`: Data Energistics encoding, pattern metadata, Data Sanctum Interface, redstone-tuned automatic requests, and UI compatibility;
- `compat/de_support/DataEnergisticsCompat`: reflection helper called by core mixins (requester-insertion suppression and quantity-mode transfer).

### mixin/

Grouped by responsibility into Accessor/Invoker, capability/UI glue, and core logic rewrites. See section 5.

---

## 4. Data Flow / Call Chains

### 4.1 Encoding

```text
PatternEncodingTermMenuMixin
  ├─ collect tags from recipe Ingredients (RecipeTags / ItemTagMembers)
  ├─ record processing-pattern slot tags (SlotTag)
  └─ write TagPatternData (ae2_tagcraft:tag_pattern component)
        ↓
PatternDetailsHelperMixin / EncodedPatternItemMixin
  └─ recognize patterns with the tag component and wrap them during decoding
        ↓
TagPatterns.wrap / wrapDecoded
  ├─ ordinary processing patterns → TaggedPatternDetails
  ├─ crafting/stonecutting/smithing patterns → TaggedMolecularPatternDetails
  └─ AdvancedAE advanced processing pattern → TaggedAdvProcessingPattern (TagPatternsAdvancedAEMixin)

Advanced pattern encoder (AdvPatternEncoderMenuMixin / AdvPatternEncoderScreenMixin)
  ├─ reads a tagged standard AE2 processing pattern and converts it to an advanced processing pattern, copying TagPatternData
  ├─ captures/restores TagPatternData across update when a direction changes
  ├─ draws the # marker on input rows from TagPatternData
  └─ tooltip: tag input replaces the covered concrete input and keeps the direction suffix; tag outputs display as tags

Quantum Crafter (QuantumCrafterEntityMixin → QuantumCrafterCompat)
  └─ tagged crafting pattern → TaggedAECraftingPattern (extends AECraftingPattern)
```

### 4.2 Planning and execution

```text
craft request (CraftAmountMenu / CraftConfirmMenu)
  ↓
CraftingTreeNodeMixin
  └─ demand set S: iterate all acceptable members, find patterns, consume outputs, detect recursion
  ↓
CraftingTreeProcessMixin
  └─ tag-input quantity/container checks; tag-output T⊆S check and representative resolution
  ↓
NetworkCraftingProvidersProviderStateMixin
  └─ additionally index tag-output patterns under every tag member key
     (lookup only; pattern usability is still decided by T⊆S)
  ↓
CraftingPlanSummaryMixin
  └─ pool available stock across tag members in the plan screen
  ↓
ExecutingCraftingJob (waitingFor / finalOutput / remainingAmount)
  ↓
CraftingCpuLogicMixin.insert
  ├─ match concrete/tag waiting keys
  ├─ update ElapsedTimeTracker
  ├─ final output: subtract the actually returned amount from remainingAmount
  └─ stall handling: return inventory → replan remaining output (up to 6 retries)
```

### 4.3 Automatic request hosts

```text
ME Interface:
  SetStockAmountScreen (gear menu)
    → SetStockAmountMenuMixin select/restore tag
    → TagRequestPickerScreen (ConfigTagListPayload)
    → config item carries SLOT_TAG component
    → InterfaceLogicMixin
        ├─ aggregate tag-member stock
        ├─ pull tag members from the network
        └─ missing stock → MultiCraftingTracker → tag request

ExtendedAE ME Ex Interface / ME Oversize Interface:
SetStockAmountScreen (gear menu)
→ SetStockAmountMenuMixin select/restore tag
→ TagRequestPickerScreen (ConfigTagListPayload)
→ config item carries SLOT_TAG component
→ InterfaceLogicMixin (reusing AE2 InterfaceLogic)
    ├─ aggregate tag-member stock
    ├─ pull tag members from the network
    └─ missing stock → MultiCraftingTracker → tag request

Export Bus (vanilla AE2):
AEBaseScreenMixin (middle-click config slot)
→ IOBusMenuMixin select/restore tag
→ TagRequestPickerScreen
→ ExportBusPartMixin.doBusWork
        ├─ normal export: pick any available tag member
        └─ missing/CRAFT_ONLY: requestCrafting(AETagKey)

Import Bus (vanilla AE2):
AEBaseScreenMixin (middle-click config slot)
→ IOBusMenuMixin select/restore tag
→ TagRequestPickerScreen
→ IOBusPartMixin.getFilter → TagAwarePartitionList (accept any tag member)

AdvancedAE ME Import/Export Bus / ME Advanced IO Bus / Stock Export Bus:
Not supported (core mixins exclude net.pedroksl.advanced_ae.* subclasses).

AdvancedAE quantum computer:
AdvCraftingCPULogicMixin (plus task-class Accessor/Invoker)
    ├─ match waiting tag outputs
    ├─ match a tag final output
    ├─ requester delivery and stall replanning
    └─ same tag-waiting/replan semantics as core CraftingCpuLogicMixin

Data Energistics:
Data Sanctum Interface / Large Interface / Redstone Tuning automatic requests
    → reuse TagConfigKeys / TagRequestPickerScreen / tag-pattern interface
    → DataSanctumInterfaceStockMixin / DataSanctumLargeInterfaceMenuMixin / RedstoneTuningAutoRequestMixin
```

### 4.4 Terminal tag requests

```text
CraftAmountScreenMixin ("Request Tag" button)
  ↓
CraftAmountMenuMixin (server actions: list producible tags / convert to tag request)
  ↓ TagListPayload
ClientTagListHandler → TagRequestPickerScreen
  ↓
reopen CraftAmountMenu with an AETagKey target
```

---

## 5. Mixin Inventory and Risks

### 5.1 Accessor / Invoker (check these first on AE2 upgrades)

These classes only expose private AE2 fields/methods. A signature or field-name change breaks the mixin.

| Mixin | Target | Purpose |
|---|---|---|
| `AEBaseMenuInvoker` | `AEBaseMenu` | register/send client actions, get action host |
| `AEBaseScreenAccessor` | `AEBaseScreen` | access widget container |
| `AbstractContainerScreenAccessor` | `AbstractContainerScreen` | remember the slot semantic when opening an amount screen |
| `AESubScreenInvoker` | `AESubScreen` | call `returnToParent` |
| `CraftAmountMenuInvoker` | `CraftAmountMenu` | set the crafting target |
| `CraftAmountScreenAccessor` | `CraftAmountScreen` | read the amount input widget |
| `CraftingCalculationAccessor` / `CraftingCalculationInvoker` | `CraftingCalculation` | read/set calculation internals |
| `CraftingCpuLogicInvoker` | `CraftingCpuLogic` | call `postChange` / `finishJob` |
| `CraftingTreeNodeInvoker` | `CraftingTreeNode` | invoke node internals |
| `CraftingTreeProcessAccessor` | `CraftingTreeProcess` | read process details |
| `ElapsedTimeTrackerInvoker` | `ElapsedTimeTracker` | decrement item progress |
| `ExecutingCraftingJobAccessor` | `ExecutingCraftingJob` | access `waitingFor`, `finalOutput`, `remainingAmount`, `link`, `timeTracker` |
| `NetworkCraftingProvidersAccessor` | `NetworkCraftingProviders` | access craftable item maps/lists |
| `TaskProgressAccessor` | `ExecutingCraftingJob$TaskProgress` | read task progress fields |
| `AECraftingPatternAccessor` | `AECraftingPattern` | sparse inputs, positioned pattern, sparse-to-compressed map |
| `SmithingTransformRecipeAccessor` | `SmithingTransformRecipe` | three smithing ingredients |
| `SmithingTrimRecipeAccessor` | `SmithingTrimRecipe` | three trim ingredients |
| `MultiCraftingTrackerInvoker` | `MultiCraftingTracker` | query whether a slot request is busy |
| `IOBusPartInvoker` | `IOBusPart` | call the protected `availableSlots` method |

### 5.2 Capability / UI glue

| Mixin | Purpose / risk |
|---|---|
| `PatternDetailsHelperMixin`, `EncodedPatternItemMixin` | Wrap tagged patterns at AE2's two decoding entry points. AE2 changing decode paths can cause missing or duplicate wrapping. |
| `PatternEncodingTermMenuMixin` | Collect recipe/slot tags and write the component; implements `TagSlotLookup` and `TagSubstitutionToggle`. The constructor injection uses a full signature and breaks if AE2 changes it. |
| `PatternEncodingTermScreenMixin`, `ScreenStyleMixin` | Tag-substitution toggle in the encoding terminal; `ScreenStyleMixin.getWidget` supplies custom widget layouts, so do not rename widget ids casually. |
| `SetProcessingPatternAmountScreenMixin` | "Replace With Tag" button in the processing-pattern amount screen. |
| `AbstractContainerScreenMixin` | Client-side tag-member display/tooltips by slot semantic. |
| `CraftAmountScreenMixin` | "Request Tag" button in the amount screen. |
| `CraftAmountMenuMixin` | Tag list/conversion actions and the HEAD takeover for "craft only what is missing"; Data Energistics' quantity mode is copied through the compatibility helper, and tag requests use AE2's native confirm path so the tag-pool stock lookup remains effective. |
| `CraftingPlanSummaryMixin` | Replaces tag-entry available amounts with the sum of member stock. |
| `NetworkCraftingProvidersProviderStateMixin` | Registers tag-output patterns under every tag member key. This is only a lookup index and does not replace the `T⊆S` check. |
| `SetStockAmountMenuMixin`, `SetStockAmountScreenMixin` | Interface gear/amount screen tag conversion and restore; keep the vanilla "config key == whatToStock" save check working. |
| `IOBusMenuMixin`, `AEBaseScreenMixin` | Vanilla AE2 Import/Export Bus config-slot middle-click, tag list, and set/restore actions. |
| `IOBusPartMixin` | Adds the tag-aware Import Bus filter on top of the vanilla partition list (excludes AdvancedAE buses). |

### 5.3 Core logic rewrites

These change AE2's planning/execution semantics. When porting, compare each one against decompiled AE2 source.

| Mixin | Rewritten semantics |
|---|---|
| `CraftingTreeNodeMixin` | Treat a node demand as set `S`: iterate all members for upstream patterns, consume outputs from `S`, detect recursion over `S`. |
| `CraftingTreeProcessMixin` | Tag-input quantity/container checks; tag-output `T⊆S` check and representative-member resolution. |
| `CraftingCpuLogicMixin` | Tag waiting matching, final-output counting/delivery, stall replanning, `tagOutputUsed`/`replanAttempts` persistence. |
| `CraftAmountMenuMixin` | Terminal tag-request list and the "craft only what is missing" confirmation path. |
| `InterfaceLogicMixin` | Interface tag-stock filtering, aggregation, network refill, and tag requests. |
| `ExportBusPartMixin` | Vanilla AE2 Export Bus tag-member export, tag requests, and target-capacity simulation (excludes AdvancedAE buses). |

### 5.4 Known fragile points

1. **Reflective `ExecutingCraftingJob` rebuild**  
   `CraftingCpuLogicMixin.ae2tagcraft$createJob` reflectively checks that `CraftingDifferenceListener` is an interface and calls the constructor `(ICraftingPlan, CraftingDifferenceListener, CraftingLink, Integer)`. If AE2 changes the constructor or listener type, replanning returns `null` with a warning and the job may be unable to continue.  
   Do not swallow reflection failures silently; prefer a compile-time constructor if AE2 exposes one.

2. **Representative member / indexing for tag-output patterns**  
   `TaggedPatternDetails.getPrimaryOutput()` uses the first tag member as a representative key; `NetworkCraftingProvidersProviderStateMixin` registers the pattern under all member keys. The lookup index and the `T⊆S` usability check are separate; changing the index must not relax the check.  
   Member ordering, cache refresh, and client reverse lookup normalization all affect the representative key.

3. **Full inventory / partial delivery and counting**  
   In 1.1.0, `remainingAmount` is reduced by the `available` amount actually returned in the insert, not by the `link.insert` return value; items a requester did not accept are returned to the network by the caller. This matches vanilla `CraftingCpuLogic.insert`. Do not reintroduce "requester accepted" pre-deduction; that was the 1.0.0 bug.

4. **CPU NBT persistence**  
   `CraftingCpuLogicMixin` persists `tag_output_used`, `replan_attempts`, and `stall_ticks`. Check old/new job switching on load, job replacement after replanning, and synchronization of `trackedJob`. If AE2 changes `writeToNBT`/`readFromNBT`, update NBT compatibility too.

5. **Only take over tagged jobs**  
   `ae2tagcraft$shouldHandleInsert(job)` intercepts `insert` only for jobs with tag waiting entries or a tag final output. Normal jobs must stay on AE2's native path, or other mods (such as the Data Energistics `@WrapOperation` mentioned in README) may break.

6. **Tag-member cache and runtime reloads**  
   `ItemTagMembers` clears its cache on `TagsUpdatedEvent`; encoded patterns only store tag ids, so members are resolved at execution time. A data-pack reload can make a job see different members before and after the reload; avoid changing tags during active jobs, and reinsert patterns after tag changes.

7. **Config-slot tag marker**  
   Interface / Export Bus automatic-host tag configs are "vanilla item + `SLOT_TAG` component", not an `AETagKey` stored directly. This preserves vanilla item slots, `FakeSlot`, and the `SetStockAmountMenu` save check. Do not break the `config` / `whatToStock` equality check when changing the config UI.

8. **Shadowing inherited members**  
   Mixin `@Shadow` does not resolve a method or field that is only declared in a superclass of the target class. The 1.1.0 Import/Export Bus compatibility layer hit this with `ExportBusPart.availableSlots()`, which is declared in `IOBusPart`: the client failed at startup with `@Shadow method availableSlots ... was not located in the target class`. Use an `@Invoker`/accessor on the declaring class (`IOBusPartInvoker`) instead. Check every new shadow against the actual target class, not just its supertypes.

9. **Ambiguous overloads in injection targets**  
   `@Inject(method = "updatePlan")` on `InterfaceLogic` resolved to the no-arg overload `updatePlan()` instead of `updatePlan(int)`, so Mixin rejected the handler signature. Always specify the full descriptor for overloaded targets (for example `updatePlan(I)V`) and keep the handler arguments consistent with that overload.

10. **Interface tag-pool overflow slots**  
    A tag config slot can only hold one item type per storage slot. `InterfaceLogicMixin` lets other unconfigured storage slots hold tag members and prevents `updatePlan` from dumping those members back to the network. If all storage slots are configured for other rows, mixed tag pools remain limited by the single-type-per-slot rule.

11. **Mixin package isolation**  
    Every package named by `ae2_tagcraft*.mixins.json` (and its subpackages) is treated as a Mixin package. An ordinary helper class placed there and referenced directly by another Mixin triggers `IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly`. AdvancedAE's `TaggedAdvProcessingPattern` and Data Energistics' `DataEnergisticsCompat` were moved to `compat.advancedae_support` / `compat.de_support` for this reason. Keep only mixins and the config plugin inside a Mixin package; put helpers in sibling packages.

12. **IDEA build leftovers and rebuilding while running**  
    The IDEA test project's `build/classes` can keep stale classes after sources are deleted or moved. After moving packages, delete the old source files and old `.class` outputs too, or the old package may still be loaded and trigger the Mixin-package error. Never rebuild the IDEA project while `runClient` is running: as Gradle cleans/rewrites `build/classes`, the live client lazily loading a class can fail with `NoClassDefFoundError`. Close the client before building.

### 5.5 Optional compatibility Mixins

**AdvancedAE** (`ae2_tagcraft_advanced_ae.mixins.json`, `compat.advancedae.mixin`):

| Mixin | Purpose / risk |
|---|---|
| `AdvCraftingCPULogicInvoker`, `AdvCraftingCPULogicMixin`, `AdvElapsedTimeTrackerInvoker`, `AdvExecutingCraftingJobAccessor`, `AdvTaskProgressAccessor` | Quantum computer execution layer: waiting-tag output matching, tag final-output matching, Requester delivery, and stall replanning; keeps the same semantics as the core CPU. |
| `TagPatternsAdvancedAEMixin` | `TagPatterns.create` returns `TaggedAdvProcessingPattern` for an `AdvProcessingPattern`, preserving the direction map and delegating tag input/output behavior. |
| `QuantumCrafterEntityMixin` | Redirects pattern decoding in `makeCraftingRecipeList` to convert tagged crafting patterns into `TaggedAECraftingPattern` (the Quantum Crafter accepts crafting patterns only). |
| `AdvPatternEncoderMenuMixin` | Lets the advanced pattern encoder read a tagged standard AE2 processing pattern and convert it to an advanced processing pattern, copying `TagPatternData`; captures/restores tag data around `update` direction edits. |
| `AdvPatternEncoderScreenMixin` (client) | Draws the `#` marker on advanced encoder input rows from `TagPatternData`. |
| `AdvProcessingPatternTooltipMixin` | Advanced processing pattern tooltip: replaces covered concrete inputs with the tag-aware tooltip inputs from `TaggedPatternDetails`; resolves the direction for `AETagKey` so suffixes stay on the tag line; shows tag outputs as tags. |

**ExtendedAE-Plus** (`ae2_tagcraft_extendedae_plus.mixins.json`, `compat.extendedaeplus.mixin`):

| Mixin | Purpose / risk |
|---|---|
| `StrictMolecularAssemblerPatternMixin` | Keeps the full tag-member pool for strict molecular assembler pattern inputs so they are not narrowed to one representative member. |

**Data Energistics** (`ae2_tagcraft_de.mixins.json`, `compat.de.mixin` / `compat.de.client`):

| Mixin | Purpose / risk |
|---|---|
| `DataEnergisticsProcessingPatternEncodingMixin`, `DataEnergisticsPackagedPatternEncodingMixin`, `DataEnergisticsPatternMetadataTagMixin` | Writes `TagPatternData` at DE pattern-encoding finalization points. |
| `DataSanctumInterfaceStockMixin`, `DataSanctumLargeInterfaceMenuMixin`, `RedstoneTuningAutoRequestMixin` | DE interface tag stock/automatic requests and redstone-tuned requests. |
| `CraftAmountScreenCompatMixin`, `InterfaceSlotSettingsScreenCompatMixin` (client) | Tag conversion/picker entries in DE screens. |

> 1.3.0 removed the AdvancedAE Stock Export Bus mixins (`StockExportBus*`); AdvancedAE's own ME Import/Export Bus (`ImportExportBus`), ME Advanced IO Bus (`AdvancedIOBus`), and Stock Export Bus (`StockExportBus`) are not tag-compatible. Vanilla AE2 Import Bus / Export Bus compatibility remains in the core mixins (`AEBaseScreenMixin`, `IOBusMenuMixin`, `IOBusPartMixin`, `ExportBusPartMixin`, `IOBusPartInvoker`, `TagAwarePartitionList`), with package-prefix guards excluding `net.pedroksl.advanced_ae.*` subclasses.

---

## 6. Porting Checklist (AE2 / Minecraft major updates)

Inspect these in order. Do not stop at fixing compile errors.

### AE2 API and registration

- [ ] `AEKeyType` registration API and the `AEKeyType` registry key used by `TagKeyType`;
- [ ] `AEKey` `getType` / `getAmountPerUnit` / comparison and serialization conventions;
- [ ] `TagKeys` registration and network synchronization;
- [ ] whether custom `DataComponentType` still needs `persistent` / `networkSynchronized` / `cacheEncoding`.

### Pattern decoding and encoding

- [ ] `PatternDetailsHelper` decode entry;
- [ ] direct decode paths such as `EncodedPatternItem.decode` (both entries must be wrapped);
- [ ] `PatternEncodingTermMenu` constructor, mode, recipe slots, and `ConfigInventory` fields;
- [ ] internals of `EncodedPatternItem`, `AECraftingPattern`, `AEStonecuttingPattern`, and `AESmithingTablePattern`;
- [ ] `IMolecularAssemblerSupportedPattern` methods: `isItemValid`, `fillCraftingGrid`, `assemble`, `getRemainingItems`;
- [ ] `PatternDetailsTooltip` and pattern tooltip paths (including AdvancedAE's advanced processing `getTooltip` and direction suffix);
- [ ] all core tag checks go through `TagAwarePatternDetails`; do not reintroduce hard-coded `instanceof TaggedPatternDetails` at new core call sites.

### Optional-mod compatibility APIs

- [ ] `compat.advancedae`: `AdvProcessingPattern` / `IAdvPatternDetails` direction map, `AdvPatternDetailsEncoder.encodeProcessingPattern`, `AdvPatternEncoderMenu.decodeInputPattern` / `update`, `AECraftingPattern` subclassability, `QuantumCrafterEntity.makeCraftingRecipeList`, and `EncodedPatternItem.getTooltipEntryLine`;
- [ ] `compat.advancedae_support`: confirm wrappers stay outside the Mixin package and still delegate `getDefinition` / `getInputs` / `getOutputs` / direction lookup correctly;
- [ ] `compat.extendedaeplus`: the strict member check in `StrictMolecularAssemblerPattern`;
- [ ] `compat.de`: Data Energistics encoding finalization points, Data Sanctum Interface, and redstone-tuned pattern-provider signatures; keep `DataEnergisticsCompat` in `compat.de_support`;
- [ ] `mods.toml` optional dependencies and each `...CompatPlugin` guard; when optional mods are absent, their Mixin configs must not load.

### Crafting tree

- [ ] `CraftingTreeNode` and `CraftingTreeProcess` constructors and fields;
- [ ] `CraftingCalculation` / `CraftingSimulationState` recursion, output consumption, and plan generation;
- [ ] `NetworkCraftingProviders` / `ProviderState` inner class and `mount`;
- [ ] `CraftingPlanSummary.fromJob` entry structure.

### CPU execution

- [ ] `CraftingCpuLogic.insert` signature and order;
- [ ] `ExecutingCraftingJob` constructor, `CraftingDifferenceListener`, `waitingFor`, `finalOutput`, `remainingAmount`;
- [ ] `ElapsedTimeTracker.decrementItems`;
- [ ] `CraftingLink.insert` and `isStandalone` behavior;
- [ ] `writeToNBT` / `readFromNBT` and job replacement after replanning;
- [ ] the reflective constructor in `CraftingCpuLogicMixin` (see 5.4);
- [ ] AdvancedAE `AdvCraftingCPULogic` and its `ExecutingCraftingJob` port of tag waiting/final output/stall replanning.

### UI and networking

- [ ] `CraftAmountMenu` / `CraftAmountScreen`;
- [ ] `SetProcessingPatternAmountScreen`;
- [ ] `SetStockAmountMenu` / `SetStockAmountScreen`;
- [ ] actual class names and inheritance of `IOBusMenu` / `IOBusScreen` / `ExportBusScreen`; confirm the `net.pedroksl.advanced_ae.*` guards in `ExportBusPartMixin` / `IOBusPartMixin` still exclude AdvancedAE buses;
- [ ] `ScreenStyle` widget layouts and the `getWidget` injection;
- [ ] NeoForge `RegisterPayloadHandlersEvent`, payload registration, and client-handler isolation;
- [ ] `ClientTagListHandler` screen checks, so a config-slot tag list is not mistaken for a terminal request list.
- [ ] AdvancedAE advanced encoder screen/menu widgets and input-row rendering;
- [ ] AdvancedAE's own ME Import/Export Bus / ME Advanced IO Bus / Stock Export Bus do not get tag compatibility; vanilla AE2 Import/Export Bus keep their tag compatibility.

### Data and caches

- [ ] whether `TagsUpdatedEvent` is still available for clearing the member cache;
- [ ] whether client recipes still expand `Ingredient.TagValue` into item lists (does the member-set fallback in `RecipeTags` still work?);
- [ ] normalization of identical-member-set tags and client/server consistency.

### Do not forget to verify

- [ ] A successful build does not mean mixins injected successfully. Start the client and open the encoding terminal, crafting amount screen, ME Interface config, Import Bus config, Export Bus config, and ExtendedAE ME Ex Interface / ME Oversize Interface config;
- [ ] with AdvancedAE and ExtendedAE-Plus installed, verify the advanced pattern encoder, Quantum Crafter, quantum computer, and super assembler matrices; also verify startup with those optional mods absent (their plugins must skip the Mixin configs);
- [ ] ordinary (non-tag) AE2 crafting still works;
- [ ] tag jobs and normal jobs can run concurrently;
- [ ] old saves and old patterns load without crashes;
- [ ] no stale old-package classes remain in the project jar or IDEA build.

---

## 7. Testing and Reproduction

### Test environment

The development/test project uses `runClient` (single-player) and `runServer`. `devmods/` holds runtime dependencies; when testing optional compatibility, also include Data Energistics, AdvancedAE, ExtendedAE, ExtendedAE-Plus, and their dependencies such as geckolib, ae2wtlib, and Glodium. Test recipes and test tags live in `test-datapack/`.

Copy `test-datapack/` into the save's `datapacks/` directory, then enter the save. Current contents:

- recipes: `test_custom_tag`, `test_diamond_emerald_netherite`, `test_mixed_tag_member`, `test_multi_node_same_tag`, `test_smithing_tag`, `test_stonecutting_tag`;
- tag: `ae2_tagcraft:test_planks`.

### Build

Requires JDK 21. Compilation dependencies are read from `devmods/` by default (ignored by Git), or from `-Pae2tagcraft.modsDir=/path/to/mods`.

```bash
# Requires JDK 21; configure JAVA_HOME for your machine
./gradlew --no-daemon build
# Offline environment: add --offline
# On Windows use gradlew.bat
```

The artifact is `build/libs/ae2_tagcraft-1.3.0.jar`.
Restart the client after changing code; running `compileJava` is not a build.

### Key regression cases

1. **Concrete request × tag output**
   - Request oak planks while a pattern randomly outputs `#planks`;
   - Expected: `T ⊄ {oak_planks}`; that pattern is not a valid path and other plank members must not complete the request.

2. **Tag request × any member**
   - Request `#planks`;
   - Expected: any plank member completes the job; `remainingAmount` is reduced by the amount actually returned.
   - Request 1, pattern returns a 4-stack at once: 1 → 0, three extra items remain in the network;
   - Request 4, returned one at a time: 4 → 3 → 2 → 1 → 0.

3. **Mixed recipes**
   - Tag slots accept tag members; concrete slots require the specific item;
   - Expected: concrete slots are not treated as tag slots and nothing is double-counted.

4. **Multi-output + full inventory/storage**
   - Requester inventory or target storage is full;
   - Expected: no item loss; unaccepted items go back to the network; CPU counting follows the actually returned amount (see 2.4), not total pattern output.

5. **Automatic request hosts**
- ME Interface (block + part): gear amount screen → "Request Tag" → select tag → save; Interface stock pools tag members and requests missing stock as a tag;
- Import Bus (vanilla AE2): middle-click config slot → select tag; import accepts any tag member; all item tags are listed;
- Export Bus (vanilla AE2): middle-click config slot → select tag → normal export / Crafting Card request; without a Crafting Card all item tags are listed, with one only craftable tags are listed;
- Reopening the picker can restore a normal item; empty Import/Export Bus config slots do not open the picker;
- ExtendedAE ME Ex Interface / ME Oversize Interface: reuse the Interface config flow; paging, per-page config slots, tag-member stock aggregation, any-member output, and missing-stock requests all work;
- **No longer tested / not supported**: AdvancedAE's own ME Import/Export Bus (`ImportExportBus`), ME Advanced IO Bus (`AdvancedIOBus`), and Stock Export Bus (`StockExportBus`); ExtendedAE Extended Import/Export ports (the mod already provides tag input/output ports);
- Storage Level Emitter is not included (it is not a request initiator).

6. **CPU save/reload**
   - Save, quit, and rejoin in the middle of a tag job;
   - Expected: `waitingFor`, remaining amount, and tag-job state restore correctly and delivery continues; no crash from removed `finalExpected` NBT keys or replan state.

7. **Replan fallback**
   - Use an old plan or force an output that does not satisfy the demand;
   - Expected: return inventory → replan remaining → at most 6 retries; cancel rather than hang if it cannot complete.

8. **UI**
   - Picker title and hint do not overlap;
   - Different GUI scales, English/Chinese, and long tag names;
   - Empty candidate list, mouse-wheel scrolling, restore button;
   - Amount is preserved when converting to a tag (test terminal request and Interface amount screen separately).

9. **Concurrent job isolation**
   - Run a tag job and a normal non-tag job at the same time;
   - Expected: normal jobs still use native AE2 `insert`; counting and delivery are unaffected.

10. **AdvancedAE advanced processing patterns**
   - The advanced pattern encoder reads a tagged standard AE2 processing pattern, converts it to an advanced processing pattern, and preserves `TagPatternData`;
   - Changing an input direction in the encoder keeps the tag data; input rows show the `#` marker;
   - In the tooltip, the tag input replaces the covered concrete input and keeps the direction suffix (for example `Uses: 4 x #c:gems (U)`, with the replaced data crystal no longer shown); tag outputs display as tags;
   - Advanced pattern provider / quantum computer jobs match directions and outputs against the tag pool.

11. **AdvancedAE Quantum Crafter**
   - A tagged crafting pattern is recognized and consumes/produces through the tag member pool;
   - Processing patterns are not accepted by the Quantum Crafter (crafting patterns only).

12. **AdvancedAE quantum computer**
   - Tagged final outputs and tag requests wait, match, deliver, and complete on the quantum computer; stalls replan with the same rules as the core CPU.

13. **ExtendedAE-Plus super / ultimate super molecular assemblers**
   - Tag inputs keep the full member pool; any member can be consumed instead of only the first representative member.

14. **Optional mods absent**
   - With AdvancedAE / ExtendedAE-Plus / Data Energistics removed, the mod still starts; the matching Mixin configs are skipped by their plugins without class-loading or injection errors.

---

## 8. Known Limitations (kept in sync with README)

- Tag outputs currently support processing patterns only; crafting, stonecutting, and smithing output slots cannot be tagged yet.
- Tag-output matching is conservative (`T ⊆ S`); partially overlapping tag outputs are not valid paths.
- Automatic request hosts have partial tag support: AE2's ME Interface, Import Bus, Export Bus, ExtendedAE's ME Ex Interface / ME Oversize Interface, and Data Energistics' Data Sanctum Interface and redstone-tuned pattern provider are covered. Storage Level Emitter and AdvancedAE's bus items are not adapted.
- **AdvancedAE's own ME Import/Export Bus (`ImportExportBus`), ME Advanced IO Bus (`AdvancedIOBus`), and Stock Export Bus (`StockExportBus`) are not tag-compatible**; **ExtendedAE's Extended Import/Export ports are not additionally supported** (the mod already has tag input/output ports); vanilla AE2 Import Bus / Export Bus remain tag-compatible.
- AdvancedAE's quantum computer, advanced processing patterns, and Quantum Crafter are adapted (the Quantum Crafter supports crafting patterns only and not processing patterns); AdvancedAE's bus items are not adapted; NeoECOAE compatibility is not implemented.
- Data Energistics compatibility excludes the trinity crafting system. Data Sanctum Interface's unlimited mapping slots do not aggregate tags; redstone automatic requests use the tag only when it is the primary/first output; Data Energistics long-amount confirmation for tag requests is limited to AE2's integer amount path.
- AE2 storage slots still hold one item type each; Interface uses unconfigured slots as tag overflow, but if all slots are configured, mixed-member tag pools remain limited.
- Export Bus requests one tag unit at a time when it must craft.
- The terminal tag-request picker only offers tags with patterns that directly produce the tag; automatic-host config pickers list all tags without a Crafting Card and only craftable tags with one (Interface / Export Bus).
- AdvancedAE advanced processing pattern tooltips display tag inputs as input rows replacing the covered concrete input (with direction suffixes such as `(U)` attached to the tag row); ordinary AE2 pattern tooltips still use `Tag Requirement` / `Tag Output` property rows.
- For identical member sets, the lexicographically smallest tag id wins; changing this rule affects already encoded patterns.
- Tag members are resolved at runtime from data packs/registries; modifying tags during active jobs may make planning and execution disagree.
