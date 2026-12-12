# 蓝心护盾（Blue Shield）

Minecraft **1.20.1** / Forge **47.4.29+** / Java **17** 的护盾模组：在生命值之前额外吸收伤害，用底部条状 HUD 显示生命、护盾、饥饿与伤害吸收。

```
shieldMax = 护甲值 + 2 × 盔甲韧性 + 护盾附魔等级 + 4 × 护盾提升等级 - 破碎点数
```

![条状 HUD 贴图预览](docs/hud-bars-preview.png)

![新增物品与效果图标](docs/features-preview.png)


- 所有伤害优先由护盾承担；护盾只受**抗性提升**影响，不吃护甲/保护附魔等减免。
- 护盾耗尽后，超出部分继续走原版结算（护甲、附魔、伤害吸收、生命值）。
- 10 秒（200 tick）未受伤后护盾自动回满。
- 两个自定义效果：**护盾恢复**（按生命恢复的节奏回盾）、**护盾提升**（每级 +4 上限）。
- 新增 4 个附魔、2 种苹果、破碎 Debuff 和 10% 战利品替换；详见下方“扩展内容”。
- 服务端权威，`SimpleChannel` 同步到客户端；HUD 只显示本地玩家。

## 目录结构

```
BlueShield/
├── build.gradle                  ForgeGradle 6 构建脚本
├── gradle.properties             版本 / mod 元数据（会被展开进 mods.toml）
├── settings.gradle
├── gradlew / gradlew.bat / gradle/wrapper/
├── src/main/java/com/example/blueshield/
│   ├── BlueShieldMod.java        主类：注册效果、网络
│   ├── shield/
│   │   ├── ShieldData.java       护盾值 + 实时上限公式
│   │   ├── ShieldManager.java    服务端 UUID → 护盾状态、持久化、同步
│   │   └── ShieldEventHandler.java  LivingHurtEvent / PlayerTickEvent / 登录 / 登出 / 重生
│   ├── effect/
│   │   ├── ModEffects.java       DeferredRegister
│   │   ├── ShieldRegenerationEffect.java
│   │   ├── ShieldBoostEffect.java
│   │   └── FractureEffect.java   破碎 Debuff
│   ├── enchantment/
│   │   ├── ModEnchantments.java
│   │   ├── ShieldBreakerEnchantment.java
│   │   ├── FractureEnchantment.java
│   │   ├── ShieldCapacityEnchantment.java
│   │   ├── FastRegenEnchantment.java
│   │   └── WeaponEnchantHandler.java  近战/箭矢/枪械统一触发
│   ├── item/
│   │   ├── ModItems.java
│   │   └── ShieldAppleItem.java
│   ├── loot/
│   │   ├── ModLootModifiers.java
│   │   └── ReplaceItemLootModifier.java
│   ├── compat/
│   │   └── TaczCompat.java      反射监听 TACZ 枪械事件
│   ├── config/
│   │   └── BlueShieldConfig.java ForgeConfigSpec（护甲/韧性公式）
│   ├── mixin/
│   │   ├── CombatRulesMixin.java       独立护甲/韧性乘区
│   │   └── LivingEntityMixin.java      捕获 DamageSource 供过滤用
│   ├── damage/
│   │   └── DamageSourceContext.java    两个 Mixin 共享的 ThreadLocal（必须在 mixin 包外）
│   ├── client/
│   │   ├── CustomHudOverlay.java 条状 HUD + 原版 HUD 取消（单类）
│   │   ├── ClientShieldData.java 客户端缓存
│   │   └── ClientEvents.java     退出世界时清缓存
│   └── network/
│       ├── ModNetwork.java       SimpleChannel + 发送
│       └── ShieldSyncPacket.java float shield + float max
├── src/main/resources/
│   ├── META-INF/mods.toml
│   ├── blueshield.mixins.json
│   ├── pack.mcmeta
│   ├── assets/blueshield/lang/{en_us,zh_cn}.json
│   ├── assets/blueshield/textures/gui/bar_{bg,red,blue,yellow,gold}.png
│   ├── assets/blueshield/textures/item/{iron_apple,diamond_apple}.png
│   ├── assets/blueshield/textures/mob_effect/{fracture,shield_boost,shield_regeneration}.png
│   ├── assets/blueshield/models/item/{iron_apple,diamond_apple}.json
│   └── data/{forge,blueshield}/loot_modifiers/*.json
├── docs/hud-bars-preview.png    条状 HUD 贴图预览
├── docs/features-preview.png    新增物品/破碎/护盾图标预览
└── tools/
    ├── generate_texture_specs.py  从原版 1.20.1 客户端 jar 重新生成物品/效果纹理规格
    ├── generate_bar_textures.py   生成 5 张 256×16 条状 HUD 贴图
    ├── mixin_lint.py              对打好的 jar 做 Mixin 包/handler 静态检查（见下）
    └── textures/*.json            可编辑的像素规格（16×16 / 18×18）
```

## 构建与运行

前提：**JDK 17**。Gradle 8.1.1 不支持用 Java 21/24 启动，因此请把 `JAVA_HOME` 指向 JDK 17（Forge 1.20.1 开发本身也要求 17）。

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew build          # 产物：build/libs/blueshield-1.2.1.jar
python3 tools/mixin_lint.py build/libs/blueshield-1.2.1.jar   # 发布前自检
./gradlew runClient      # 开发客户端
./gradlew runServer      # 开发服务端
```

`mixin_lint.py` 只用 Python 标准库，检查的是**运行期才会炸**、编译期看不出来的问题（见下节“Mixin 编写约束”）。CI 在 `./gradlew build` 之后会自动跑这一步，出错直接让构建失败。

第一次构建会下载 Forge userdev、Minecraft 资源和映射并反编译，需要数 GB 磁盘与较长时间。构建机磁盘不足时，可把 `GRADLE_USER_HOME` 指到大容量磁盘。

### 没有本地 JDK 17 / 磁盘不足：用 GitHub Actions 在线构建

仓库自带 `.github/workflows/build.yml`，在 GitHub 的 Ubuntu runner 上用 Temurin 17 执行 `gradle build`（由 setup-gradle 安装 8.1.1），不占用本机资源：

1. 在 GitHub 新建一个仓库，把 `BlueShield/` 里的内容上传（`gradlew`、`gradle/`、`src/`、`build.gradle`、`settings.gradle`、`gradle.properties`、`.github/`）。`.github` 是隐藏目录，网页拖拽不方便时，用 “Add file → Create new file” 新建 `.github/workflows/build.yml` 并粘贴文件内容即可。
2. 打开仓库的 **Actions** → **Build Forge Mod** → **Run workflow**。
3. 运行完成后，在该次运行的 **Artifacts** 里下载 `blueshield-jar`（GitHub 会打包成 zip），解压得到 `blueshield-1.2.1.jar`，放进 `mods/` 即可。

## 扩展内容（本次新增）

### 四个附魔

| 附魔 | 最高等级 | 效果 | 适用物品 |
| --- | --- | --- | --- |
| 破盾 Shield Breaker | 10 | 命中时扣除目标护盾 `等级` 点 | 剑/斧/弓/弩/三叉戟/TACZ 枪械 |
| 破碎 Fracture | 5 | 命中附加 60 秒破碎，点数 +等级，**无上限**；每点 -1 最大护盾 | 同上 |
| 护盾 Shield | 20 | 每级 +1 最大护盾；四件护甲 + 主副手都计入 | 护甲、盾牌 |
| 快速修复 Fast Regen | 1 | 每件装备 -1 秒回盾等待，最低 3 秒 | 护甲、盾牌 |

- `/enchant` 可以直接刷满级（`getMaxLevel()` 返回上限）；`getMinCost/getMaxCost` 让高等级无法在附魔台自然出现。
- 战利品/附魔台分类已分开：破盾、破碎使用 `WEAPON`（剑/斧），护盾、快速修复使用 `WEARABLE`（护甲/盾牌）。这样末地城的武器不会再刷出护盾/快速修复，护甲也不会刷出破盾/破碎。弓/弩/三叉戟/TACZ 枪械可用 `/enchant` 或铁砧附魔。
- 破碎点数**不设上限**，每次命中按附魔等级累加，60 秒后整体消失并清空；最低把上限降到 0。视觉效果里的 amplifier 因原版网络包使用 byte，显示最多到 127，但实际点数继续增长。
- 触发点：近战走 `LivingHurtEvent` 的攻击者主手；原版箭矢通过 `AbstractArrow#getOwner()` 找射手，读取其主/副手的弓弩；TACZ 通过反射监听 `EntityHurtByGunEvent.Pre`。同一 tick 有去重保护，避免枪械事件和 `LivingHurtEvent` 双算。

### 食物与多来源护盾提升

| 食物 | 护盾提升 | 护盾恢复 |
| --- | --- | --- |
| 铁苹果 | V（30 秒） | I（10 秒） |
| 钻石苹果 | XX（8 分钟） | V（60 秒） |

- **护盾提升**记录在 `ShieldData` 的 `boostSources` 中，每个来源有独立的 `level` 和 `expiresAt`；`computeMax` 对活跃来源求和。先吃铁苹果再吃钻石苹果，8 分钟内总提升是 25 级；钻石苹果结束后只扣掉它自己的 20 级。
- 保留 `shield_boost` 效果作为图标/计时显示：显示当前最高来源，来源等级变化时自动刷新；`/effect give` 的等级也会参与 `max(来源总和, 效果等级)`，不会和食物来源重复计算。
- **护盾恢复**使用原版 `MobEffectInstance` 规则：只保留最高等级，同级刷新持续时间，低级不覆盖；不会叠加。

### 战利品替换

`data/forge/loot_modifiers/global_loot_modifiers.json` 启用两个全局修改器：

- 任何战利品池中的 **每一个** `minecraft:iron_ingot` 独立 10% 概率替换为 `blueshield:iron_apple`；
- **每一个** `minecraft:diamond` 独立 10% 概率替换为 `blueshield:diamond_apple`。

不是“整个堆叠/整个箱子判定一次”：一个 5 铁锭的堆叠会逐个判定，可能得到 0–5 个铁苹果，剩余铁锭保留；钻石同理。

### 工作台合成

两个物品同时提供有序合成配方（`data/blueshield/recipes/`）：

```text
铁苹果                      钻石苹果
I I I                       D D D
I A I     I = iron_ingot    D A D     D = diamond
I I I     A = apple         D D D     A = apple
```

- `iron_apple.json`：8 × `minecraft:iron_ingot` + 1 × `minecraft:apple` → 1 × `blueshield:iron_apple`
- `diamond_apple.json`：8 × `minecraft:diamond` + 1 × `minecraft:apple` → 1 × `blueshield:diamond_apple`

配方文件放在 `src/main/resources/data/blueshield/recipes/`，会被 `processResources` 自动打进 jar，**不需要在代码里注册**。
注意 1.20.1 的目录名是复数 `recipes/`（单数 `recipe/` 是 1.21 才改的）。

### TACZ 兼容

- 不硬依赖 TACZ：只有检测到 `tacz` 才注册 `TaczCompat`，该类没有任何 TACZ import，靠反射读取事件；
- 子弹命中读取开火者主手物品的附魔；如果 TACZ 版本改了事件类名/方法，监听会静默跳过，不影响护盾本体。

## 实现说明

### 伤害结算（`ShieldEventHandler`）

1.20.1 Forge 的 `LivingHurtEvent` 在 `LivingEntity#actuallyHurt` 中、**护甲与抗性结算之前**触发，所以 `event.getAmount()` 是原始伤害。流程：

```
raw
 └─ 只应用抗性：effective = raw × (1 - min(1, 0.2 × (amplifier + 1)))
     ├─ 护盾吸收 absorbed = min(shield, effective)
     └─ 溢出 overflow = effective - absorbed
          └─ setAmount(overflow / (1 - 抗性))，交回原版继续结算
```

- 护盾吸收后调用 `setAmount(0)` 时，Forge 会直接跳过 `actuallyHurt` 的剩余部分：不掉血、不消耗护甲耐久、也不播放受伤动画。事件本身没有被取消。
- 溢出伤害会除以 `(1 - 抗性)`，抵消原版在事件之后**再次**应用抗性带来的双重减免；随后原版护甲仍会减免这部分生命值伤害——护甲保护的是生命值，不是护盾，这是有意为之。相关注释在代码里也标了。
- `DamageTypeTags.BYPASSES_INVULNERABILITY`（虚空、`/kill`）直接跳过护盾；抗性标签 `BYPASSES_RESISTANCE` / `BYPASSES_EFFECTS` 与 `getDamageAfterMagicAbsorb` 保持一致。

### 上限与恢复

- `ShieldData.computeMax` 每次需要时实时读取 `Attributes.ARMOR` / `Attributes.ARMOR_TOUGHNESS`、护盾附魔、活跃提升来源、破碎点数和效果；装备/效果变化后，tick 中会把超过新上限的护盾截断。
- 回盾等待 = `max(60, 200 - 20 × 快速修复等级总和)` tick，即每件装备 -1 秒、最低 3 秒。
- 计时用 `ServerLevel#getGameTime()`（世界时间，long）而不是 `player.tickCount`，这样跨维度/重登不会因为实体 tick 计数归零而卡住恢复。
- `ShieldRegenerationEffect` 每 `50 >> amplifier` tick 回 1 点（与生命恢复同节奏，等级过高时每 tick 回 1 点）。

### 存储与同步

- 服务端 `ShieldManager` 用 `UUID → ShieldData` 保存会话内状态；登出时写入 `player.getPersistentData()` 的 `blueshield:shield`，登录时读回（首次进入为满盾），死亡重生时重置为满盾。
- `ShieldSyncPacket(shield, max)` 只在数值变化时发送；登录、重生后强制发一次。
- 客户端只缓存数值，HUD 不参与任何逻辑判定。

### 条状 HUD

`CustomHudOverlay` 在 `RenderGuiOverlayEvent.Pre` 取消原版 HUD，在 `RenderGuiOverlayEvent.Post`（HOTBAR 之后）绘制全部自定义 UI。

- 同一个类取消 `PLAYER_HEALTH`、`ARMOR_LEVEL`、`FOOD_LEVEL`、`MOUNT_HEALTH`，不再渲染红心、金心、鸡腿、护甲图标和原版坐骑血条。
- 条状 UI 位于快捷栏/经验条/氧气条上方，182px 宽居中。
- 从下到上：饥饿条（6px）→ 生命条（8px，红条 + 居中 `当前 / 最大` 白字阴影）→ 护盾条（6px）→ 伤害吸收金条（6px，仅吸收量 > 0 时出现，固定按 16 点满条）。
- 生命低于 25% 时，红色填充层用 `Math.sin` 做 0.55–1.0 的亮度脉冲。
- 护盾为 0 时只画暗色底框，不画蓝色填充。
- 四条横条都带居中数值：生命 `当前/最大`、护盾 `当前/最大`、饥饿 `当前/20`、吸收 `当前/16`；伤害吸收用纯金色 `0xFFFFD700` 实心矩形画在护盾条上方，超过 16 按满条绘制。
- 创造模式隐藏饥饿条；旁观者隐藏全部；骑马/坐骑时隐藏饥饿条，并把坐骑血量画在生命条位置（文字也显示坐骑血量）。
- 快捷栏左右显示“图标 + 纯数字”：左侧铁胸甲图标 + 护甲值（整体以 `center - 110` 为中心），右侧钻石胸甲图标 + 韧性值（整体以 `center + 110` 为中心）；图标 16×16，文字底边与饥饿条底边对齐，避开快捷栏和副手槽；旁观者隐藏。
- 原版红心、金心、蓝心全部不再绘制：`CustomHudOverlay` 取消 `PLAYER_HEALTH`/`ARMOR_LEVEL`/`FOOD_LEVEL`/`MOUNT_HEALTH`，旧版蓝心 HUD（`ShieldHudOverlay`）已从工程中删除。
- 条贴图统一 256×16；底框缩放到 182×高度，填充层按比例裁剪源宽度再拉伸，支持任意比例。

## 护甲/韧性减伤公式

`CombatRulesMixin` 把原版合并的护甲/韧性公式替换为两个**独立乘区**：

```text
armorMultiplier     = K / (K + armor)
toughnessMultiplier = T / (T + toughness)
multiplier          = max(armorMultiplier * toughnessMultiplier, minDamageMultiplier)
finalDamage         = damage * multiplier
```

- 默认 `K = 40.0`、`T = 20.0`、`minDamageMultiplier = 0.0`。
- 护甲与韧性不是同分母相加；任意一项再高也只会让对应乘区趋近 0，默认没有天然 100% 免疫。
- 保护附魔在原版流程中位于 `getDamageAfterAbsorb` 之后，本 Mixin 不会重复计算保护。
- 1.20.1 实际方法是 `getDamageAfterAbsorb(FFF)F`（没有 DamageSource）；代码只注入这个真实存在的方法。四参重载在 1.20.1 不存在，不创建永远匹配不到的空注入点。
- `applyToAllDamageSources = false` 时，通过 `LivingEntityMixin` 捕获的 `DamageSource` 只放行有直接 `LivingEntity` 攻击者的伤害；环境伤害保持原版。
- 两个 Mixin 都使用 `require = 0`，配置 `"required": false`；目标缺失或与其他 Mixin 冲突时不会崩溃，Mixin/模组日志会留下记录。无法取得 `DamageSource` 时会输出一次警告。

### Mixin 编写约束（踩过的坑）

`"required": false` + `injectors.defaultRequire = 0` 的代价是：写错时游戏能启动，但错误只出现在日志里，等到某个操作触发才崩。以下两条是硬性规则，`tools/mixin_lint.py` 会检查：

1. **`blueshield.mixins.json` 的 `package` 声明的包（含所有子包）只能放列在 `mixins` 里的 mixin 类。**
   辅助类必须放在包外（现在在 `damage/DamageSourceContext.java`）。放进去也能编译、也能打进 jar，但只要被引用就会抛
   `IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly`——这个异常在第一次伤害结算时才出现，直接把世界崩掉。
2. **注入到“有返回值”的方法时，处理器最后参数必须是 `CallbackInfoReturnable`（`HEAD` 注入也一样），只有 `void` 方法才用 `CallbackInfo`。**
   用错会让整个 mixin 类被拒绝（日志里的 `CallbackInfoReturnable is required!`），而 `require = 0` 让这个失败静默通过，结果是 `DamageSource` 从未被捕获。

另外，`@Inject` 处理器的参数个数必须等于目标方法参数个数 + 1（回调参数）。

以上规则都在 1.2.0 的崩溃 jar 上验证过：旧 jar 跑 lint 报 **4 个 error**（辅助类在 mixin 包里、两处直接引用、`CallbackInfo` 用错），修复后的 jar 报 **0 个**。只有 `ERROR` 会让脚本以非 0 退出并卡住 CI，`WARN` 只提示（例如目标方法只写了方法名、没有描述符，无法推断返回值；或者引用了 accessor mixin 这类允许的特例）。

配置文件：`config/blueshield-common.toml`

```toml
[damage_reduction]
enabled = true
armorConstant = 40.0
toughnessConstant = 20.0
minDamageMultiplier = 0.0
applyToAllDamageSources = true
```

兼容性：

- **TaCZ**：护甲穿透伤害绕过 `CombatRules`，本功能只影响非穿透部分，符合预期；没有修改 TaCZ 源码。
- **AttributeFix**：不修改 `RangedAttribute` 上限，也不重复改属性；公式使用调用方传入的当前护甲/韧性。
- **其他 CombatRules Mixin**：`require = 0` + 非必需配置优先保证不崩溃；多个 HEAD 注入按加载顺序执行，先取消的会生效。

## 纹理

| 文件 | 尺寸 | 用途 |
| --- | --- | --- |
| `textures/gui/bar_bg.png` | 256×16 | 通用底框（深色半透明圆角） |
| `textures/gui/bar_red.png` | 256×16 | 生命条红色填充 |
| `textures/gui/bar_blue.png` | 256×16 | 护盾条蓝色填充 |
| `textures/gui/bar_yellow.png` | 256×16 | 饥饿条黄色填充 |
| `textures/gui/bar_gold.png` | 256×16 | 伤害吸收金色填充（当前代码用纯金色矩形，作为备用） |
| `textures/gui/icon_armor.png` | 16×16 | 快捷栏左侧铁胸甲图标 |
| `textures/gui/icon_toughness.png` | 16×16 | 快捷栏右侧钻石胸甲图标 |
| `textures/mob_effect/shield_regeneration.png` | 18×18 | 护盾恢复图标 |
| `textures/mob_effect/shield_boost.png` | 18×18 | 护盾提升图标 |
| `textures/mob_effect/fracture.png` | 18×18 | 破碎 Debuff 图标（裂纹蓝心） |
| `textures/item/iron_apple.png` | 16×16 | 铁苹果物品图标 |
| `textures/item/diamond_apple.png` | 16×16 | 钻石苹果物品图标 |

- **不需要 `.png.mcmeta`。** `.mcmeta` 只用于动画纹理或纹理图集配置；这些是静态 GUI/效果图标。效果图标会由 `minecraft:mob_effects` 图集的 directory source 自动拼接，文件名与注册名一致即可（`shield_regeneration`、`shield_boost`）。
- 5 张条贴图统一 256×16，由 `tools/generate_bar_textures.py` 生成：底框为深色半透明圆角，填充层为纵向渐变 + 顶部高光。旧版蓝心 HUD、`blue_heart*.png` 与对应像素规格均已移除；`VanillaHudHider` 已合并回 `CustomHudOverlay`。
- 铁苹果/钻石苹果由原版金苹果 16×16 轮廓换色而来；破碎图标在护盾恢复蓝心上叠加深蓝色裂纹。效果图标保持原版 18×18（16×16 会被图集放大发糊），物品图标为 16×16。
- 想换风格直接改 `tools/textures/*.json`（像素网格 + 调色板），或替换同名 PNG（保持尺寸）。

重新从原版 jar 生成规格（需要 Pillow）：

```bash
python3 tools/generate_texture_specs.py --client-jar /path/to/1.20.1/client.jar
```

条状 HUD 的 5 张贴图由本地画板脚本直接生成（256×16，输出到 `textures/gui/`）：

```bash
python3 tools/generate_bar_textures.py
```

物品/效果图标仍保留可编辑的 `tools/textures/*.json`，可用 `deterministic-pixel-art` 的 `render` 命令按需重绘。

> 注意：这些 PNG 是从 Mojang 原版贴图换色得到的，仅适合个人/学习用途；若要公开发布，建议自行重绘或确认所用材质包的授权。

## 测试清单

### 新功能测试

```mcfunction
/give @s blueshield:iron_apple
/give @s blueshield:diamond_apple
/enchant @s blueshield:shield 20        # 主手拿护甲/盾牌
/enchant @s blueshield:shield_breaker 10 # 主手拿武器
/enchant @s blueshield:fracture 5
/enchant @s blueshield:fast_regen 1
```

- 先吃铁苹果再吃钻石苹果：HUD 上限增加 `(5+20)×4 = 100`；8 分钟后只扣掉 20 级。
- 用破盾 X 打有盾玩家：目标当前护盾立刻 -10；用破碎 V 连续命中：每次 -5 上限，**没有 20 点封顶**，直到上限降到 0；60 秒后恢复。
- 附魔台：检查高等级（护盾 IV+、破盾 V+、破碎 IV+）不会自然出现。
- 战利品：`/loot give @s loot minecraft:chests/simple_dungeon` 多次，观察每个铁锭/钻石独立 10% 被替换；5 个铁锭应可能出现 0–5 个苹果并保留剩余铁锭。
- TACZ：给枪附魔破盾/破碎，射击有盾玩家；无 TACZ 时模组仍正常启动。

### 基础测试

1. 穿整套铁甲：上限应为 `15 + 2×0 = 15`，HUD 出现 8 颗心（7 满 + 1 半）。
2. 受 10 点伤害：护盾 15 → 5，生命值不变；再受 10 点：护盾归零，生命值只掉溢出部分（并再经护甲减免）。
3. 抗性 II 下受 10 点：护盾实际只掉 6 点。
4. 虚空/`/kill`：护盾不掉，直接扣血/死亡。
5. 停手 10 秒：护盾瞬间回满。
6. `/effect give @s blueshield:shield_regeneration 30 1`：护盾按节奏恢复，图标为蓝心。
7. `/effect give @s blueshield:shield_boost 60 1`：上限 +4，HUD 多 2 颗心；效果结束后上限回落、当前值被截断。
8. 脱掉护甲：上限下降，护盾被截断。
9. 死亡重生：满盾；退出重进：保留退出时的护盾值（首次进入为满盾）。
10. 多人：A 的 HUD 只反映 A 的护盾；B 受伤不影响 A。
11. 专用服务端能启动（客户端类不会在服务端加载）。

## 已知限制

- 护盾完全吸收时不播放受伤音效/动画；如需护盾格挡音效，可在 `onLivingHurt` 中加 `SoundEvents.SHIELD_BLOCK`。
- 没有破盾特效、没有护盾值数字显示、没有配置项；数值都集中在 `ShieldData` 的常量里，便于改。
- 两个效果暂时没有药水/配方，可用 `/effect` 或数据包获得。
- 护盾提升的“来源列表”是会话内数据；重登后来源列表清空，但 `shield_boost` 效果本身会随玩家 NBT 保留，因此在效果剩余时间内上限仍然正确，只是多个来源的求和会退化为效果等级。
- 破碎点数不封顶；效果图标等级因原版效果包使用 byte，显示最多到 127，但实际伤害减免按真实点数计算。
- TACZ 兼容是反射实现，若 TACZ 改包名/方法名会静默失效；需要时改 `TaczCompat.GUN_HURT_EVENT` 即可。
- 如果其他模组在本模组之后再次修改 `LivingHurtEvent` 的数值，护盾记账可能与最终伤害不一致（事件处理顺序问题，任何伤害拦截模组都存在）。
- `ShieldManager` 的会话数据在服务器崩溃时可能丢失最后一段变化（登出/重生时会写入玩家持久数据）。
- 溢出部分按补偿后的数值进入原版结算，护甲耐久会按这个数值计算，可能比“真实溢出”略高一点点。
