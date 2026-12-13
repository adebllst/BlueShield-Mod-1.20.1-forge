# Blue Shield — 新对话交接文档

> 生成时间：2026-12-12 23:2x（Asia/Shanghai）  
> 用途：把当前项目状态、已做决策、未解决问题完整交接给下一个对话。

---

## 0. 一句话状态

> **2026-12-12 23:30 复核修正（重要）**
>
> 本文档原先把问题误判成「GitHub Actions 构建失败，拿不到报错」。复核结论是：**构建早就通过了**。
> run `48987976491`（提交 `72331ea96`，2026-12-12T14:52Z 推送）**success**，8 个 step 全绿，耗时 2 分 33 秒，
> 产出 artifact `blueshield-jar`（50418 bytes）。`48986326915` 那次 failure 属于**更早**的提交，已被覆盖。
>
> 真正的问题是**编译期看不出来、只在运行期炸**的两处 Mixin 错误（helper 类落在 mixin 包内、非 void 目标用了 `CallbackInfo`）。
> 这两处**已在本机修好**，并已用 `tools/mixin_lint.py` 在真实编译产物上验证（旧版精确复现 4 个 error，修复版 0 error 0 warning）。
>
> **2026-12-13 15:xx 更新**：用户已经手动上传了上一轮修复（GitHub HEAD → `1516801a4`，run `48992850728` success）。
> 但那次 run 没有 `Lint mixin packaging` 步骤，说明 `.github/workflows/build.yml` 还没传。
>
> 1.2.1 那一轮新增了三件事：**Jade 护盾显示**、**铁苹果过敏削弱**、**裂纹铁苹果图标**。
>
> **卡点仍是同步**：本机没有 git 仓库、没有任何 GitHub 凭据，无法推送。

Blue Shield 已到 **1.3.1**，包含独立护甲/韧性乘区、无上限破碎、完整条状 HUD、吸收固定 /16、护甲/韧性图标、
Jade 护盾显示、铁苹果过敏，以及**生物护盾 + 护盾上限命令**。

> **2026-12-13 15:4x 追加**：护盾已从「仅玩家」泛化为**任意 `LivingEntity`**。
> 生物穿盔甲即可自动获得护盾（`mobs.enableMobShields` 可关），并新增
> `/blueshield max set|clear|get` 用来把任意实体的护盾上限钉死。
> 代码用 63 个 stub + 真实 Brigadier 编译通过，容量公式 9 项断言全过。

> **2026-12-13 15:5x 追加（1.3.1）**：新增**下界合金苹果**（锻造台产物，抗性 II + 30 级护盾提升 + 8 级护盾恢复，
> 3.2 秒进食）和它的 16×16 材质；`mod_version` 升到 **1.3.1**。
> `NetheriteAppleItem` 与 `ModItems` 已用 stub 编译通过；配方/材质/语言键/版本号一致性校验全过。

> **2026-12-13 17:1x 追加**：`mod_version` 由 1.3.0 提到 **1.3.1**。
> **1.3.0 从未发布**（GitHub 上仍是 1.2.0，本轮所有改动都还没上传），
> 所以本文档里出现的版本号统一按 1.3.1 理解，产物是 `build/libs/blueshield-1.3.1.jar`。
> 同时修好了「怪物持械不触发破盾/破碎」（见 §3.11）。

**当前未完成事项：上传 §2.1 的 34 个文件、删除 §2.2 的 9 个过期文件。**

---

## 1. 项目事实

| 项 | 值 |
| --- | --- |
| 本地路径 | `/Users/caozhan/BlueShield` |
| 包名 | `com.example.blueshield` |
| Minecraft | **1.20.1** |
| Forge | **47.4.29** |
| Jade（可选） | **11.13.3+forge**，`compileOnly`，不装也能跑 |
| Java | 17 |
| Gradle Wrapper | 8.1.1 |
| 模组版本 | **1.3.1** |
| 构建产物 | `build/libs/blueshield-1.3.1.jar` |
| GitHub 仓库 | `adebllst/BlueShield-Mod-1.20.1-forge` |
| GitHub HEAD 提交 | `1516801a4`（2026-12-12T15:40:11Z，"Add files via upload"） |
| 最近一次 run | `48992850728`，提交 `1516801a4`，**success** |
| run 链接 | https://github.com/adebllst/BlueShield-Mod-1.20.1-forge/actions/runs/48992850728 |
| 最近产物 | artifact `blueshield-jar`，51390 bytes（已含工作台合成配方） |
| ✅ 构建状态 | **通过**。不存在待定位的编译错误 |
| ⚠️ CI 缺口 | 该 run 没有 `Lint mixin packaging` 步骤 → `build.yml` 未上传，lint 兜底还没生效 |
| ⚠️ 未推送内容 | 1.3.1 版本号、Jade 兼容、铁苹果过敏、生物护盾、下界合金苹果、新图标、纹理渲染器（见 §2.1） |

> 用户明确说过：Minecraft 版本是 **1.20.1**，Forge 是 **47.4.29**。不要再说“Forge 47.2.0”。

---

## 2. 当前本地与 GitHub 的差异（2026-12-13 重新实测）

核对方法：重新下载 `main` 的 tarball 到 `/tmp/gh-bs`，与 `/Users/caozhan/BlueShield` 做 `diff -rq`。

### 2.0 先看这里：哪些已经传过了，不要重复传

GitHub HEAD 已经是 **`1516801a4`**（2026-12-12T15:40Z，run `48992850728` **success**，artifact 51390 bytes）。
也就是说下面这些**上一轮已经同步完成**，不用再传：

- `src/main/java/com/example/blueshield/damage/DamageSourceContext.java`
- `src/main/java/com/example/blueshield/mixin/CombatRulesMixin.java`
- `src/main/java/com/example/blueshield/mixin/LivingEntityMixin.java`
- `src/main/resources/data/blueshield/recipes/{iron_apple,diamond_apple}.json`
- `tools/mixin_lint.py`

**但** `build.gradle`、`settings.gradle`、`blueshield.mixins.json` 两边仍然一致，也不用动。

> ⚠️ run `48992850728` 的 step 列表里**没有** `Lint mixin packaging`，说明 `.github/workflows/build.yml` 还没传上去，
> CI 目前仍未启用 lint 兜底。

### 2.1 还需要上传/覆盖的 34 个文件

> 清单是 `diff -rq` 对 GitHub HEAD 的实测结果。
> `settings.gradle`、`blueshield.mixins.json`、`mixin/*.java`、`damage/DamageSourceContext.java`、
> `data/blueshield/recipes/{iron_apple,diamond_apple}.json`、`data/*/loot_modifiers/*`、
> `textures/gui/*`、`generate_*.py` 两边已一致，**不用再传**。

**A. 覆盖已有文件（22 个）**

```text
.github/workflows/build.yml
build.gradle
gradle.properties
README.md
NEXT-CONVERSATION-HANDOFF.md
tools/README.md
tools/mixin_lint.py
src/main/resources/META-INF/mods.toml
src/main/resources/assets/blueshield/lang/en_us.json
src/main/resources/assets/blueshield/lang/zh_cn.json
src/main/java/com/example/blueshield/config/BlueShieldConfig.java
src/main/java/com/example/blueshield/compat/TaczCompat.java
src/main/java/com/example/blueshield/effect/FractureEffect.java
src/main/java/com/example/blueshield/effect/ModEffects.java
src/main/java/com/example/blueshield/effect/ShieldBoostEffect.java
src/main/java/com/example/blueshield/effect/ShieldRegenerationEffect.java
src/main/java/com/example/blueshield/enchantment/WeaponEnchantHandler.java
src/main/java/com/example/blueshield/item/ModItems.java
src/main/java/com/example/blueshield/item/ShieldAppleItem.java
src/main/java/com/example/blueshield/shield/ShieldData.java
src/main/java/com/example/blueshield/shield/ShieldEventHandler.java
src/main/java/com/example/blueshield/shield/ShieldManager.java
```

**B. 新增文件（12 个）**

```text
src/main/java/com/example/blueshield/command/BlueShieldCommands.java
src/main/java/com/example/blueshield/compat/jade/BlueShieldJadePlugin.java
src/main/java/com/example/blueshield/compat/jade/ShieldEntityProvider.java
src/main/java/com/example/blueshield/effect/IronAppleAllergyEffect.java
src/main/java/com/example/blueshield/item/NetheriteAppleItem.java
src/main/resources/assets/blueshield/models/item/netherite_apple.json
src/main/resources/assets/blueshield/textures/item/netherite_apple.png
src/main/resources/assets/blueshield/textures/mob_effect/iron_apple_allergy.png
src/main/resources/data/blueshield/recipes/netherite_apple_smithing.json
tools/render_texture_spec.py
tools/textures/iron_apple_allergy.json
tools/textures/netherite_apple.json
```

**C. 可选（本地有、GitHub 没有）**

```text
.gitignore
.gitattributes
```

> 34 个文件用网页逐个传很容易漏（上一轮就漏了 `.github/workflows/build.yml`，导致 CI 至今没有 lint 步骤）。
> 如果需要，可以写一个 `tools/push_to_github.py`：用 GitHub Git Data API 把「新增 + 修改 + 删除」
> 合并成**一次原子提交**，只需 `GITHUB_TOKEN` 环境变量，无需 git 仓库。

### 2.2 需要从 GitHub 删除的 9 个文件

| # | 路径 | 原因 |
| --- | --- | --- |
| 1 | `src/main/java/com/example/blueshield/mixin/DamageSourceContext.java` | **必须删**。留在 mixin 包内会被 lint 判 error，CI 直接红 |
| 2 | `src/main/resources/assets/blueshield/textures/gui/blue_heart.png` | 旧蓝心 HUD 残留 |
| 3 | `.../textures/gui/blue_heart_background.png` | 同上 |
| 4 | `.../textures/gui/blue_heart_half.png` | 同上 |
| 5 | `tools/textures/blue_heart.json` | 同上 |
| 6 | `tools/textures/blue_heart_background.json` | 同上 |
| 7 | `tools/textures/blue_heart_half.json` | 同上 |
| 8 | `tools/__pycache__/generate_texture_specs.cpython-313.pyc` | 误提交的字节码 |
| 9 | `docs/preview.png` | 过期截图，README 未引用 |

> 1 号是硬性阻塞项，2–9 号只是洁癖与体积。删 8 号要先 `tools/__pycache__/` 目录。

### 2.3 千万不要上传这些

`diff` 里出现的 9 个 `.DS_Store`（`./`、`./src`、`./tools`、`./src/main/java/...` 各级目录）都是 macOS 垃圾文件，
`.gitignore` 已忽略它们。网页上传时别把它们拖进去。

## 3. 已实现的特性

### 3.1 护盾

- 伤害先由护盾吸收，再进入原版结算。
- 护盾上限 = 护甲 + 2×韧性 + 护盾附魔 + 4×Shield Boost 等级 - 破碎点数。
- 停止受伤 10 秒后恢复（快速修复每级 -1 秒，最低 3 秒）。
- 护盾值服务端保存，客户端 HUD 同步。

### 3.2 附魔

- 护盾容量
- 快速恢复
- 破盾
- 破碎（无 20 点上限，按等级累加；效果 amplifier 因原版网络包 byte 最多显示 127，但实际点数继续增长）
- 武器/箭矢/TaCZ 枪械触发。

### 3.3 破碎无上限

- 点数存在 `ShieldData.fracturePoints`，不封顶。
- 每点 -1 最大护盾。
- 60 秒后效果消失并清空点数。
- 点数写入玩家持久数据。
- **注意**：1.20.1 的 `MobEffectInstance` 网络包 amplifier 是 byte，显示上限 127 不是逻辑上限。

### 3.4 HUD（当前本地最终版）

文件：`src/main/java/com/example/blueshield/client/CustomHudOverlay.java`

- `RenderGuiOverlayEvent.Pre` 取消：
  - `PLAYER_HEALTH`（红心 + 金心吸收）
  - `ARMOR_LEVEL`
  - `FOOD_LEVEL`
  - `MOUNT_HEALTH`
- `RenderGuiOverlayEvent.Post`（HOTBAR 之后）绘制全部自定义 UI。
- 182px 宽，自下而上：
  - 饥饿 6px，黄色，`当前 / 20`
  - 生命 8px，红色，`当前 / 最大`，低于 25% 正弦脉冲
  - 护盾 6px，蓝色，`当前 / 最大`，0 时只画底框
  - 伤害吸收 6px，纯金色 `0xFFFFD700`，`当前 / 16`，超过 16 按满条，无吸收不画
- 快捷栏左右：
  - 左：`icon_armor.png`（原版铁胸甲 16×16）+ 纯数字护甲值
  - 右：`icon_toughness.png`（原版钻石胸甲 16×16）+ 纯数字韧性值
  - 整体分别在 `center - 110` / `center + 110`，文字底边与饥饿条底边对齐，避开快捷栏/副手槽。
- 创造模式隐藏饥饿；旁观者隐藏全部；骑马隐藏饥饿并显示坐骑血量。
- 旧 `ShieldHudOverlay`、`VanillaHudHider`、`blue_heart*` 都已删除；如果 GitHub 上还有，必须删除。

图标文件：

- `src/main/resources/assets/blueshield/textures/gui/icon_armor.png`
- `src/main/resources/assets/blueshield/textures/gui/icon_toughness.png`

### 3.5 护甲/韧性独立乘区

公式：

```text
armorMultiplier     = K / (K + armor)
toughnessMultiplier = T / (T + toughness)
multiplier          = max(armorMultiplier * toughnessMultiplier, minDamageMultiplier)
finalDamage         = damage * multiplier
```

配置类：`src/main/java/com/example/blueshield/config/BlueShieldConfig.java`

配置路径：`config/blueshield-common.toml`

```toml
[damage_reduction]
enabled = true
armorConstant = 40.0
toughnessConstant = 20.0
minDamageMultiplier = 0.0
applyToAllDamageSources = true
```

- K/T 范围 1.0–200.0。
- min 范围 0.0–1.0。
- 默认没有天然 100% 免疫。
- 保护附魔在原版后续处理，不重复计算。
- TaCZ 穿透伤害绕过 CombatRules，只影响非穿透部分，符合预期。
- 不修改 AttributeFix / RangedAttribute 上限。

### 3.6 Mixin 结构

- `src/main/java/com/example/blueshield/mixin/CombatRulesMixin.java`
  - `@Mixin(CombatRules.class)`
  - 只注入 `getDamageAfterAbsorb(FFF)F`
  - `@Inject(at = HEAD, cancellable = true, require = 0)`
  - 使用调用方传入的 armor/toughness，不重新读属性。
- `src/main/java/com/example/blueshield/mixin/LivingEntityMixin.java`
  - 在 `LivingEntity.getDamageAfterArmorAbsorb(DamageSource,float)` 的 HEAD/RETURN 捕获/清理 DamageSource。
  - 两个回调都必须是 `CallbackInfoReturnable<Float>`（非 void 方法）。
- `src/main/java/com/example/blueshield/damage/DamageSourceContext.java`
  - 普通类，**必须放在 mixin 包外**。
- `src/main/resources/blueshield.mixins.json`
  - `required: false`
  - `package: com.example.blueshield.mixin`
  - `refmap: blueshield.refmap.json`
  - `mixins: [CombatRulesMixin, LivingEntityMixin]`
  - `defaultRequire: 0`

**重要**：1.20.1 的 `CombatRules` 没有 4 参 `DamageSource` 重载。不要再加 4 参注入，否则 Mixin AP 会报 `Cannot find target method`。

---

### 3.7 铁苹果过敏（Iron Apple Allergy）

效果 id `blueshield:iron_apple_allergy`（`IronAppleAllergyEffect`，`HARMFUL`，颜色 `0xB8BEC7`）。

- 每次吃铁苹果：**必定** +1 级并重置为 60 秒（1200 ticks）；amplifier 上限 127（原版封包用 byte）。
- 削弱公式：`实际提升 = max(1, 5 - 当前过敏等级)`，其中
  `当前过敏等级 = 无该效果 ? 0 : amplifier + 1`（按**显示等级**算）。
- **顺序很关键**：先读等级算收益，再叠加新一层。所以第 1 颗苹果（无过敏 = 0 级）仍给满 5 级。

| 吃第几颗 | 吃前等级 | 本次提升 | 吃后等级 |
| --- | --- | --- | --- |
| 1 | 0 | 5 | I |
| 2 | 1 | 4 | II |
| 3 | 2 | 3 | III |
| 4 | 3 | 2 | IV |
| 5 | 4 | 1 | V |
| 6+ | ≥5 | 1 | 继续 +1 |

- 护盾恢复（I，10 秒）**不受影响**；护盾提升仍走 `boostSources` 独立计时。
- 钻石苹果 `allergyPenalty=false`，永不触发过敏，固定 20 级。
- 图标：`assets/blueshield/textures/mob_effect/iron_apple_allergy.png`（18×18 银灰铁苹果 + 黑色裂纹）。

### 3.8 Jade（玉）护盾显示

- `compat/jade/BlueShieldJadePlugin`：`@WailaPlugin`，Forge 下**不需要** ServiceLoader/入口文件。
- `compat/jade/ShieldEntityProvider`：同时实现 `IServerDataProvider<EntityAccessor>` 与
  `IEntityComponentProvider`，输出亮蓝 `0x00BFFF` 的 `护盾: x / y`。
- 同步走 Jade 自己的 NBT 通道（`appendServerData` → 客户端 `accessor.getServerData()`，约 250ms 一次），
  **没有**复用 `ClientShieldData`——后者只镜像本地玩家自己的数值，描述不了被注视的实体。
- 注册在 `LivingEntity` 上，但 `ShieldManager` 只有玩家数据，实际上显示的是**其他玩家**；
  Jade 不显示玩家自己，看自己用 HUD。

### 3.9 生物护盾与护盾上限命令

**泛化**：`ShieldManager` 的键从「玩家 UUID」变成「任意 `LivingEntity` 的 UUID」。
`ShieldData` 的容量公式改用 `Attributes.ARMOR` / `ARMOR_TOUGHNESS`，所以生物穿盔甲天然吃同一套公式。

- 参与判定：`ShieldManager.canAcquireShield` = 玩家恒真 / 已有数据恒真 /
  （`mobs.enableMobShields` && `effectiveMax > 0`）。
- 没穿盔甲又没被设上限的生物**不会**被创建条目，避免给每只牛都记账。
- tick：玩家仍走 `PlayerTickEvent`；非玩家走 `LivingEvent.LivingTickEvent`（并跳过玩家，防止双 tick）。
- 清理：`EntityLeaveLevelEvent`（非玩家）→ `persist` + 移除内存条目。
- NBT 键：`blueshield:shield` / `blueshield:fracture` / `blueshield:max_override`；
  **数值一变就写入**，所以区块卸载/崩溃影响很小。
- 同步：`ShieldSyncPacket` 只发给玩家自己；生物由 Jade 的 server-data 通道按需读取。

**上限两层**：

```text
baseCapacity  = armor + 2*toughness + shieldEnchant + 4*activeBoost
effectiveMax  = max(0, (maxOverride ?? baseCapacity) - fracture)
```

命令（权限 2）：

```text
/blueshield max set <value> [<targets>]
/blueshield max clear [<targets>]
/blueshield max get [<target>]
```

覆盖值替换基础值，但**破碎照扣**（`override 100 - fracture 10 = 90`）。
`/blueshield max set 0` = 关掉该实体的护盾。

### 3.10 下界合金苹果（1.3.1）

`blueshield:netherite_apple`，`NetheriteAppleItem extends ShieldAppleItem`。

| 效果 | 等级 | 时长 | 实现 |
| --- | --- | --- | --- |
| 抗性提升 | II | 10 分钟 | `MobEffects.DAMAGE_RESISTANCE`，amplifier 1 |
| 护盾提升 | XXX（30） | 10 分钟 | `ShieldManager.addBoostSource`，**独立计时** |
| 护盾恢复 | VIII（8） | 2 分钟 | `MobEffectInstance` amplifier 7 |

- 进食 3.2 秒：`getUseDuration` 返回 **64** tick（原版食物 32）。
- 不触发 `iron_apple_allergy`（`allergyPenalty = false`）。
- 30 级提升与钻石苹果的来源**并行计时**：先吃钻石苹果再吃它，10 分钟内总上限 +200；
  下界合金苹果到期只扣掉自己的 120。
- 护盾恢复 VIII 走 `50 >> amplifier`，amplifier 7 时等于每 tick 回 1 点，与原版高等级生命恢复一致。
- 材质 `textures/item/netherite_apple.png`（16×16）：沿用 `iron_apple.json` 的像素网格，
  只换调色板（黑褐 `#2B2422` 系）+ 2 个暗紫 `#9A55D8` 反光像素。
- 配方 `data/blueshield/recipes/netherite_apple_smithing.json`，类型 `smithing_transform`：
  template `netherite_upgrade_smithing_template` / base `blueshield:diamond_apple` /
  addition `netherite_ingot` / result `blueshield:netherite_apple`。

### 3.11 破盾/破碎对生物生效（1.3.1 修复）

之前 `applyWeaponEnchantments` 只认 `ServerPlayer` 攻击者，导致僵尸/骷髅手里的附魔剑**只是外观**。
现在三条入口全部放宽到 `LivingEntity`：

| 入口 | 之前 | 现在 |
| --- | --- | --- |
| 近战 `LivingHurtEvent` | `source.getEntity() instanceof ServerPlayer` | `instanceof LivingEntity` |
| 箭矢 `AbstractArrow#getOwner()` | `instanceof ServerPlayer` | `instanceof LivingEntity` |
| TACZ 枪械（反射） | `instanceof ServerPlayer` | `instanceof LivingEntity` |

`WeaponEnchantHandler.apply` 首参从 `ServerPlayer` 改成 `LivingEntity`；`projectileWeapons` 同理。

**两个配套改动**：

1. **去重键改成 `(攻击者, 目标)`**（`HitKey` record）。原来只按目标 UUID 去重，是为了吃掉 TACZ
   与 `LivingHurtEvent` 的重复事件；但那样一来「两个僵尸同一 tick 各打一下」会被误判成重复，只算一次。
   现在同攻击者同 tick 仍去重，不同攻击者各算各的。
2. **`canAcquireShield(target)` 守卫**，且放在附魔扫描**之后**。放前面会让每一次普通近战都去算属性；
   放后面则只有真的带破盾/破碎时才判。没有护盾的实体（裸牛、`mobs.enableMobShields=false`）不会被
   「先凭空造一个盾再打破」。

验证：`javac --release 17` 全量编译 0 error；逻辑用 8 个场景对照过（同 tick 去重 / 不同攻击者不去重 /
裸手跳过 / 无盾目标跳过 / 自伤跳过）。

## 4. 构建配置

`build.gradle`：

- ForgeGradle `[6.0,6.2)`
- `org.spongepowered.mixin` **0.7.38**
- `annotationProcessor 'org.spongepowered:mixin:0.8.5:processor'`
- `mixin { add sourceSets.main, "blueshield.refmap.json"; config "blueshield.mixins.json" }`
- jar manifest 有 `MixinConfigs: blueshield.mixins.json`
- `repositories` 增加 Modrinth：`https://api.modrinth.com/maven`（`includeGroup 'maven.modrinth'`）
- `compileOnly fg.deobf("maven.modrinth:jade:${jade_version}")` ← **只编译用**，不打进 jar，不是硬依赖
- `gradle.properties` 新增 `jade_version=11.13.3+forge`

`settings.gradle`：

- `pluginManagement` 增加 Sponge 仓库：
  `https://repo.spongepowered.org/repository/maven-public/`

`gradle.properties`：

```properties
minecraft_version=1.20.1
forge_version=47.4.29
mod_version=1.3.1
```

`src/main/resources/META-INF/mods.toml`：

- `version="${mod_version}"`，构建时展开为 1.3.1。
- Forge 依赖范围 `[47,)`。

`.github/workflows/build.yml`：

- JDK 17
- `./gradlew build --no-daemon --stacktrace 2>&1 | tee build.log`（失败时把 `build.log` 作为 artifact 上传）
- `python3 tools/mixin_lint.py` 检查产出的 `build/libs/blueshield-*.jar`（**硬性失败**，不是 warning）
- 上传 `build/libs/blueshield-*.jar`（通配符，版本号变化不用改 workflow）
- `permissions: contents: read` + `timeout-minutes: 60`

---

## 5. 当前未解决问题

### 5.1 已经确认不是问题的事

- ❌「Actions 构建失败」→ **假的**。最近两次 run（`48987976491`、`48992850728`）都是 success。
- ❌「拿不到具体报错」→ 不需要了，构建本身没报错。
- ❌「Forge 版本还是 47.2.0」→ 两边都已是 47.4.29。
- ❌「Mixin 运行期崩溃」→ 用户已上传修复，GitHub 上的 `damage/DamageSourceContext` 与两个 mixin 已是新版。

### 5.2 真正剩下的问题：1.3.1 的改动还没同步

GitHub HEAD `1516801a4` 里有 `mixin/DamageSourceContext.java`（旧的死代码）和 3 张 `blue_heart*.png`，
且 **CI 还没有 lint 步骤**（`build.yml` 没上传）。所以：
- 现在的 jar 能构建、能跑，但缺 Jade 显示和过敏机制；
- 孤儿文件虽然暂时无害，一旦 lint 上线就会让构建变红。

### 5.3 本轮的验证是怎么做的（同样不需要 JDK 17 / ForgeGradle）

本机磁盘只剩 ~1.7 GiB、没有 JDK 17，跑不了 ForgeGradle。本轮用了两套手段：

**（A）Jade API 逐条核对源码**——不靠记忆，直接读 `Snownee/Jade` 的 `1.20-forge` 分支：
`registerEntityDataProvider(IServerDataProvider<EntityAccessor>, Class<? extends Entity>)`、
`registerEntityComponent(IEntityComponentProvider, Class<? extends Entity>)`、
`IServerDataProvider#appendServerData(CompoundTag, T)`、`@WailaPlugin`、`Accessor#getServerData()`。
注意 1.20.1 的包是 `snownee.jade.api`，不是老文档里 1.17 的 `mcp.mobius.waila.api`。

**（B）真实源文件 + stub 编译**（`/tmp/bsv3/`，35 个 stub）：

```bash
javac --release 17 -proc:none -cp . -d out \
  $(find stubs -name "*.java") \
  $PROJ/effect/ModEffects.java $PROJ/effect/IronAppleAllergyEffect.java \
  $PROJ/item/ShieldAppleItem.java $PROJ/item/ModItems.java \
  $PROJ/compat/jade/ShieldEntityProvider.java $PROJ/compat/jade/BlueShieldJadePlugin.java
# => exit 0
```

**（B2）生物护盾重构的全量编译**（`/tmp/bsv4/`，63 个 stub + **真实 Brigadier 1.1.8 jar**）：

编译了 16 个真实源文件（`ShieldData`、`ShieldManager`、`ShieldEventHandler`、`BlueShieldConfig`、
`BlueShieldCommands`、`ShieldAppleItem`、`ModItems`、`effect/*`、`WeaponEnchantHandler`、
`compat/jade/*`、`TaczCompat`），`javac --release 17` **exit 0**。

过程中这套环境真的抓到 3 个 bug：

1. `BlueShieldCommands` 里 `double` 传给 `format(float)` —— 有损转换，`format` 改成收 `double`；
2. `ShieldManager.getOrCreate` 读 override 时新对象还没进 map，`effectiveMax(entity)` 会走
   `baseCapacity` 忽略覆盖值 —— 新增 `effectiveMax(entity, data)` 重载并在创建路径上使用；
3. 其余是 stub 缺失（`Level.isClientSide()` 方法与字段并存、`Component implements Message` 等），
   顺带确认了 `Level` 同时有 `isClientSide` 字段和 `isClientSide()` 方法（项目里两种写法都在用）。

**（C）数值表逐项对照**验收公式，`0→5 / 2→3 / 4→1 / 5+→1` 全部 PASS，钻石苹果恒 20，amplifier 封顶 127。
**容量/覆盖公式**另跑 9 条断言全 PASS：钻石玩家 36、护盾提升 V 后 56、附魔 III 后 39、
override 100 覆盖装甲、override 100 遇破碎 10 变 90、低位夹到 0、override 0 关闭、裸生物 0 不建盾、带甲生物 > 0 建盾。

**（D）静态校验**：全部 `*.json` 可解析、`mods.toml` 展开后可被 TOML 解析、语言键齐全、
贴图文件名与注册名 `iron_apple_allergy` 一致、`jade_version` 与 `build.gradle` 引用对上。

### 5.4 下一步必须做

1. 按 **§2.1** 上传 28 个文件（`Add file → Upload files`；新增文件建议 `Create new file` 直接敲完整路径）。
   **别把 9 个 `.DS_Store` 拖进去**（见 §2.3）。
2. 按 **§2.2** 删掉 9 个过期文件（1 号是硬性阻塞项）。
3. 触发 `Build Forge Mod`（推 main 自动触发，也可 `workflow_dispatch`）。
4. 预期：`Lint mixin packaging` 打印 `<jar>: 0 error(s), 0 warning(s)`，artifact 变成 `blueshield-1.3.1.jar`。
5. 若 lint 报错，日志会自动以 `build-log` artifact 上传，不用再手改 workflow。

### 5.5 已知限制

- **本机装不了 JDK 17**（只有 21/24，Gradle 8.1.1 起不来），磁盘只剩 ~1.7 GiB，**无法本地构建**。
- **本机不是 git 仓库、没有任何 GitHub 凭据**，agent 无法 push，只能产出清单让用户网页上传。
- Jade 兼容只能「编译期正确」，**尚未在游戏里实跑验证**；`mods.toml` 的 `jade` 段和 `@WailaPlugin` 发现机制都属于首次接入。

---

## 6. 已知注意事项

- 本地没有 JDK 17，磁盘只剩约 1.7 GiB，**跑不了 ForgeGradle**。可用的验证手段是 §5.3 的「真实源文件 + stub + `javac --release 17` + `mixin_lint.py`」。
- 本地目录**不是 git 仓库**（无 `.git`），也没有任何 GitHub 凭据/SSH key，所以 agent 无法 push；只能产出清单让用户网页上传。
- 用户不希望只给源码 ZIP；目标是可安装的 `blueshield-1.3.1.jar`。
- 版本沿革：1.2.0 **已知会崩**（第一次受伤即崩）→ 1.2.1 修复运行期 Mixin 缺陷 →
  1.3.1 加入 Jade / 铁苹果过敏 / 生物护盾 / 护盾上限命令 / 下界合金苹果 / 怪物持械破盾。
  **1.3.0 这个号从未发布过**，不要引用。**不要再用 1.2.0 这个号。**
- GitHub 网页上传不会删除远端旧文件，必须手动删除旧类/旧资源（见 §2.2）。
- 条状 HUD 使用 `RenderGuiOverlayEvent.Post`（HOTBAR），不是 `RegisterGuiOverlaysEvent`。
- `CombatRulesMixin` 的 4 参 target 在 1.20.1 不存在；这是刻意移除的。
- `DamageSourceContext` 在 `com.example.blueshield.damage`，**绝对不要移回 mixin 包**。
- `required: false` + 所有注入 `require = 0` 是为了冲突时不崩溃；代价是目标缺失时功能可能静默失效，日志会提示。**这正是要靠 `mixin_lint.py` 兜住的原因。**
- **Jade 1.20.1 用 `snownee.jade.api`**，`@WailaPlugin` 注解即可，Forge 不需要 ServiceLoader/入口文件；老教程里的 `mcp.mobius.waila.api` 是 1.17-1.18 的。
- Jade 依赖是 `compileOnly`，**不要**改成 `implementation`，否则会把 Jade 变成事实上的硬依赖。
- **贴图管线不再依赖外部画板脚本**：用 `tools/render_texture_spec.py` + `tools/textures/*.json`。图标导出后务必确认 18×18、二值 alpha。
- 过敏等级按**显示等级**（amplifier + 1）算，0 = 无该效果；顺序必须是「先算收益，再叠层」，否则第一颗苹果会被自己罚。
- 生物护盾的判定是**惰性**的：只在 `LivingHurtEvent` 里调 `canAcquireShield`，绝不能在 `LivingTickEvent` 里 `getOrCreate`，
  否则会给世界上每只生物都记账。
- 玩家 tick 和非玩家 tick 走两条不同路径（`PlayerTickEvent` / `LivingTickEvent`），
  `LivingTickEvent` 必须跳过玩家，否则玩家的护盾会被 tick 两次。
- 容量公式用的是 `Attributes.ARMOR`，**不是**遍历背包找盔甲 —— 这正是生物能共用同一套公式的原因。
- `WeaponEnchantHandler` 的去重键是 `(attacker, target)`；改成只按 target 会让「多怪同 tick 围殴」只结算一次，改成只按 attacker 会让 TACZ 双算。两者都要。
- 骷髅拿**剑**不会近战：`AbstractSkeleton` 只有 `RangedBowAttackGoal`，没有近战 goal。要让骷髅真正打出破盾/破碎，得给它**附魔弓**（箭矢路径已支持）。

---

## 7. 新对话开场提示（可直接复制）

```text
继续 BlueShield 项目，先读 /Users/caozhan/BlueShield/NEXT-CONVERSATION-HANDOFF.md 的 §0 和 §2。

背景更正（重要）：这个项目并没有"构建失败"。GitHub run 48992850728（提交 1516801a4）是 success。
上一轮的 Mixin 运行期缺陷已由用户手动上传修复。本轮新增 Jade 兼容、铁苹果过敏、裂纹图标，
全部只在本机，尚未同步。

当前状态：
- Minecraft 1.20.1 / Forge 47.4.29 / mod_version 1.3.1
- 本地路径 /Users/caozhan/BlueShield（注意：不是 git 仓库，没有 .git，也没有 GitHub 凭据，无法 push）
- GitHub adebllst/BlueShield-Mod-1.20.1-forge，HEAD = 1516801a4（尚无 lint 步骤）
- 本机只有 JDK 21/24，没有 JDK 17，磁盘只剩约 1.7 GiB，跑不了 ForgeGradle

已完成：护盾泛化到任意 LivingEntity（生物穿盔甲即有盾，mobs.enableMobShields 可关）、
/blueshield max set|clear|get 命令、Jade 对生物也生效、下界合金苹果（锻造台）+ 材质 + 版本 1.3.1。
待办：按 §2.1 上传 34 个文件、按 §2.2 删除 9 个过期文件，然后触发 Build Forge Mod 复验。
不要改回 4 参注入，不要把 DamageSourceContext 放回 mixin 包。
上传时不要带 .DS_Store。
```

---

## 8. 关键文件索引

```text
src/main/java/com/example/blueshield/
├── BlueShieldMod.java
├── client/CustomHudOverlay.java          条状 HUD + 取消原版 HUD
├── client/ClientShieldData.java          只镜像「本地玩家自己」的护盾
├── config/BlueShieldConfig.java
├── damage/DamageSourceContext.java       必须在 mixin 包外
├── mixin/CombatRulesMixin.java
├── mixin/LivingEntityMixin.java
├── command/BlueShieldCommands.java       /blueshield max set|clear|get
├── shield/ShieldData.java                baseCapacity/effectiveMax + override + boostSources
├── shield/ShieldManager.java             按 LivingEntity UUID 的护盾状态（含生物）
├── shield/ShieldEventHandler.java
├── enchantment/WeaponEnchantHandler.java
├── effect/ModEffects.java                含 IRON_APPLE_ALLERGY
├── effect/IronAppleAllergyEffect.java    ← 本轮新增
├── item/ModItems.java
├── item/ShieldAppleItem.java             过敏叠加 + 动态削弱
├── item/NetheriteAppleItem.java          下界合金苹果（抗性 II + 3.2 秒进食）
├── loot/ReplaceItemLootModifier.java
├── compat/TaczCompat.java                反射监听 TACZ
├── compat/jade/BlueShieldJadePlugin.java ← 本轮新增
└── compat/jade/ShieldEntityProvider.java ← 本轮新增

src/main/resources/
├── META-INF/mods.toml                    含可选 jade 依赖
├── blueshield.mixins.json
├── assets/blueshield/lang/{en_us,zh_cn}.json
├── assets/blueshield/textures/gui/bar_{bg,red,blue,yellow,gold}.png
├── assets/blueshield/textures/gui/icon_{armor,toughness}.png
├── assets/blueshield/textures/item/{iron_apple,diamond_apple,netherite_apple}.png
├── assets/blueshield/textures/mob_effect/{fracture,shield_boost,shield_regeneration,iron_apple_allergy}.png
├── assets/blueshield/models/item/{iron_apple,diamond_apple,netherite_apple}.json
├── data/blueshield/recipes/{iron_apple,diamond_apple}.json
├── data/blueshield/recipes/netherite_apple_smithing.json    锻造台
└── data/{forge,blueshield}/loot_modifiers/*.json

tools/
├── mixin_lint.py                         运行期 Mixin 缺陷静态检查
├── render_texture_spec.py                ← 本轮新增，替代外部画板脚本
├── generate_bar_textures.py
├── generate_texture_specs.py
└── textures/{iron_apple,diamond_apple,netherite_apple,fracture,shield_boost,shield_regeneration,iron_apple_allergy}.json

.github/workflows/build.yml
build.gradle
settings.gradle
gradle.properties
README.md
```
