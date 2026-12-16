# 蓝心护盾（BlueShield）

[![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-green.svg)](https://www.minecraft.net/)
[![Forge](https://img.shields.io/badge/Forge-47.4.29%2B-orange.svg)](https://files.minecraftforge.net/)
[![Version](https://img.shields.io/badge/version-1.3.3-blue.svg)]()
[![Java](https://img.shields.io/badge/Java-17-red.svg)]()

> 为玩家与生物添加独立护盾系统、自定义条形 HUD、专属附魔与护盾食物。

---

## 目录

- [项目简介](#项目简介)
- [核心护盾机制](#核心护盾机制)
- [自定义 HUD](#自定义-hud)
- [自定义附魔](#自定义附魔)
- [食物与获取方式](#食物与获取方式)
- [模组兼容](#模组兼容)
- [命令](#命令)
- [配置](#配置)
- [安装](#安装)
- [构建](#构建)
- [护甲与韧性减免](#护甲与韧性减免)
- [已知限制](#已知限制)

---

## 项目简介

**蓝心护盾（BlueShield）** 是一个面向 **Minecraft 1.20.1 / Forge** 的护盾模组：
在生命值之前多出一层可独立恢复的护盾，用底部条状 HUD 替换原版状态栏，
并提供专属附魔、三种护盾食物与 Jade 兼容。

| 项目 | 内容 |
| --- | --- |
| 模组名称 | 蓝心护盾（BlueShield） |
| 适配版本 | Minecraft **1.20.1** / Forge **47.4.29+** |
| Java | 17 |
| 当前版本 | **1.3.3** |
| 模组 ID | `blueshield` |
| 构建产物 | `blueshield-1.3.3.jar` |

![物品与效果图标](docs/features-preview.png)

---

## 核心护盾机制

### 护盾上限公式

```text
护盾上限 = 护甲值 + 2 × 盔甲韧性 + 护盾附魔等级 + 4 × 护盾提升等级 − 破碎层数
```

- 各项实时计算，装备/效果变化后立即生效。
- 上限最低为 0，不会变成负数。
- 管理员可用 `/blueshield max set` 覆盖「护甲 + 韧性 + 附魔 + 护盾提升」这一整块**基础值**；
  **破碎仍然会扣减**（见[命令](#命令)）。

### 伤害结算

- 伤害**优先由护盾承担**，护盾只受**抗性提升**影响（每级 −20%，封顶 −100%）；
  不参与护甲、保护附魔、伤害吸收等其他原版减伤。
- 护盾本来就为 0 时，伤害正常走原版流程（护甲 → 附魔 → 伤害吸收 → 生命值）。
- 虚空伤害与 `/kill`（`bypasses_invulnerability`）直接绕过护盾。

### 破盾抵消

- 当单次伤害**高于或等于**剩余护盾时，**该次伤害与护盾同时归零**：破盾后伤害归 0，
  **溢出伤害也不会扣除生命值**。
- **仅在护盾 > 0 时触发**：护盾已经是 0 时按原版正常结算。
- 换句话说，只要还有护盾，任何一次命中都不会打掉血；护盾只会「被削薄」或「被打碎」。

### 脱战恢复

- **10 秒**（200 tick）内未受伤，护盾自动回满。
- **快速修复**附魔每件装备减少 1 秒，最低 **3 秒**（60 tick）。

### 全实体生效

- 所有**穿装备的 `LivingEntity`**（包括僵尸、骷髅等怪物）都拥有护盾。
- 玩家始终有护盾；怪物在装备提供护甲/韧性（`armor + 2 × toughness > 0`）时，
  首次受到伤害即按同一公式获得护盾。
- 可配置 `mobs.enableMobShields = false` 关闭怪物护盾（玩家不受影响）。

### 音效反馈

| 时机 | 音效 |
| --- | --- |
| 护盾被击碎（破盾） | 玻璃破碎（`minecraft:block.glass.break`） |
| 护盾回满 | 信标激活（`minecraft:block.beacon.activate`） |

---

## 自定义 HUD

取消原版红心、鸡腿、护甲图标与坐骑血条，改为**快捷栏上方、底部居中**的条形 UI。

### 条形排列（自下而上）

| 顺序 | 条形 | 高度 | 内容 |
| --- | --- | --- | --- |
| 1 | 饥饿条（黄） | 6 px | `当前 / 20` |
| 2 | 生命条（红） | 8 px | `当前 / 最大` 血量，低于 25% 时脉冲 |
| 3 | 护盾条（蓝） | 6 px | `当前 / 最大` 护盾，0 时只画底框 |
| 4 | 伤害吸收条（金） | 6 px | `当前 / 16`，超过 16 按满条绘制 |

### 快捷栏两侧

- **左侧**：铁胸甲图标 + 护甲值。
- **右侧**：钻石胸甲图标 + 盔甲韧性值。

### 显示规则

- 创造模式隐藏饥饿条。
- 旁观者隐藏全部自定义 HUD。
- 骑马 / 坐骑时隐藏饥饿条，并在生命条位置显示坐骑血量。
- 图标与条贴图支持任意比例缩放。

![条状 HUD 贴图预览](docs/hud-bars-preview.png)

---

## 自定义附魔

| 附魔 | 等级 | 效果 | 适用物品 |
| --- | --- | --- | --- |
| 破盾（Shield Breaker） | 1–10 | 命中时降低目标**当前护盾**值 `等级` 点 | 剑、斧、弓、弩、三叉戟、TACZ 枪械 |
| 破碎（Fracture） | 1–5 | 施加可叠加的破碎效果，每层 −1 最大护盾；**无上限**，60 秒后消失 | 同上 |
| 护盾（Shield） | 1–20 | 每级 +1 最大护盾；四件护甲与主/副手盾牌均计入 | 护甲、盾牌 |
| 快速修复（Fast Regen） | 1 | 每件装备 −1 秒护盾恢复时间，下限 3 秒 | 护甲、盾牌 |

说明：

- 破盾、破碎的触发者**不限玩家**：僵尸拿附魔剑、骷髅射附魔弓同样生效。
- 破碎在界面上的显示等级受原版效果包限制最多到 127，但**实际层数继续增长**，扣减按真实层数计算。
- 破碎的层数**没有上限**：每层使最大护盾 −1（最低降到 0），60 秒后整体消失并清空。
- 附魔台自然出现的高等级受 `getMinCost/getMaxCost` 限制；`/enchant` 可以直接刷到上限等级。
- 弓、弩、三叉戟与 TACZ 枪械不在附魔台分类里，需用 `/enchant` 或铁砧附魔。

---

## 食物与获取方式

| 食物 | 获取方式 | 护盾提升 | 护盾恢复 | 附加效果 |
| --- | --- | --- | --- | --- |
| **铁苹果** | 工作台：8 铁锭 + 1 苹果；箱子 10% 替换铁锭 | V，30 秒 | I，10 秒 | — |
| **钻石苹果** | 工作台：8 钻石 + 1 苹果；箱子 10% 替换钻石 | XX，8 分钟 | V，60 秒 | — |
| **下界合金苹果** | 锻造台：下界合金升级锻造模板 + 钻石苹果 + 下界合金锭 | XXX，10 分钟 | VIII，2 分钟 | 抗性提升 II，10 分钟 |

### 铁苹果过敏

每次吃铁苹果都会获得 1 分钟的 **铁苹果过敏**（可叠加，重置持续时间）。
它会削弱**本次**获得的护盾提升等级：

```text
实际护盾提升等级 = max(1, 5 − 当前过敏等级)
```

- 过敏等级按显示等级计算（无该效果时为 0 级），因此第一颗苹果仍给满 5 级。
- 护盾恢复（I，10 秒）**不受过敏影响**。
- 钻石苹果与下界合金苹果**不会**触发过敏，也不受其影响。

### 独立计时

护盾提升来源各自独立计时：多次食用苹果时来源并行存在，先后到期，
只扣掉到期来源自身的等级，不会互相覆盖。

### 下界合金苹果

- 只能通过**锻造台**获得（不是工作台）。
- 进食需要 3.2 秒（原版食物为 1.6 秒）。
- 30 级护盾提升同样走独立计时来源，与钻石苹果的来源并行。

### 战利品替换

- 任何战利品池中，每个 `minecraft:iron_ingot` 独立 10% 概率替换为 `blueshield:iron_apple`。
- 每个 `minecraft:diamond` 独立 10% 概率替换为 `blueshield:diamond_apple`。

替换按「每个物品」独立判定，不是整个堆叠判定一次。

---

## 模组兼容

| 模组 | 兼容内容 |
| --- | --- |
| **Jade（玉）** | 实体信息面板显示 `护盾: 当前 / 最大`（亮蓝色 `0x00BFFF`） |
| **TACZ** | 枪械命中触发破盾 / 破碎附魔（反射实现，无硬依赖） |

- 两个模组都是**可选依赖**，未安装时模组仍可正常运行。
- Jade 显示只对真正拥有护盾数据的实体出现（玩家，以及穿装备的怪物等）。
- Jade 走自己的服务端数据同步通道，不依赖本模组的网络包。

---

## 命令

```text
/blueshield max set <value> [<targets>]
/blueshield max clear [<targets>]
/blueshield max get [<target>]
```

- 需要权限等级 2（OP）。
- `targets` 支持实体选择器，对怪物同样有效，例如：
  `/blueshield max set 60 @e[type=zombie,limit=1]`
- 省略目标时作用于执行者自己。
- 设置的值**替换基础上限**（护甲、韧性、附魔、护盾提升），但破碎仍会扣减；
  `max clear` 恢复按护甲计算，`max set 0` 等于关闭该实体的护盾。
- `max get` 显示当前护盾、实际上限与是否处于覆盖状态。

---

## 配置

配置文件：`config/blueshield-common.toml`

```toml
[damage_reduction]
enabled = true
armorConstant = 40.0
toughnessConstant = 20.0
minDamageMultiplier = 0.0
applyToAllDamageSources = true

[mobs]
enableMobShields = true
```

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `damage_reduction.enabled` | `true` | 是否启用自定义护甲/韧性减伤公式 |
| `damage_reduction.armorConstant` | `40.0` | 护甲乘区常数 K，范围 1.0–200.0 |
| `damage_reduction.toughnessConstant` | `20.0` | 韧性乘区常数 T，范围 1.0–200.0 |
| `damage_reduction.minDamageMultiplier` | `0.0` | 最低伤害倍率，范围 0.0–1.0 |
| `damage_reduction.applyToAllDamageSources` | `true` | `false` 时只对已知实体攻击者生效 |
| `mobs.enableMobShields` | `true` | 是否允许怪物通过装备获得护盾 |

---

## 安装

1. 安装 **Forge 1.20.1**（47.x）。
2. 把 `blueshield-1.3.3.jar` 放入游戏目录的 `mods/` 文件夹。
3. 可选：同时安装 Jade、TACZ 以获得兼容功能。
4. 启动游戏即可。

---

## 构建

### GitHub Actions 自动构建

仓库已配置工作流：推送或手动运行 **Actions → Build Forge Mod**，
完成后在该次运行的 **Artifacts** 中下载 `blueshield-jar`，解压得到 `blueshield-1.3.3.jar`。

### 本地构建

需要 **JDK 17**：

```bash
./gradlew build
# 产物：build/libs/blueshield-1.3.3.jar
```

开发环境：

```bash
./gradlew runClient
./gradlew runServer
```

---

## 护甲与韧性减免

本模组把原版「护甲 + 韧性合并结算」替换为两个**独立乘区**：

```text
armorMultiplier     = K / (K + armor)
toughnessMultiplier = T / (T + toughness)
multiplier          = max(armorMultiplier × toughnessMultiplier, minDamageMultiplier)
finalDamage         = damage × multiplier
```

- 默认 `K = 40.0`、`T = 20.0`、`minDamageMultiplier = 0.0`。
- 护甲与韧性不共用同一分母；任意一项再高也只会让对应乘区趋近 0。
- 保护附魔在原版流程中位于其之后，本模组不会重复计算保护。
- 可在配置中关闭（`damage_reduction.enabled = false`），或改写常数。

---

## 已知限制

- 护盾完全吸收时伤害被置 0，因此不会播放受伤动画，也不消耗护甲耐久。
- 生物护盾是懒创建的：怪物首次受伤时才建立条目，因此在此之前 Jade 不会显示护盾行；
  该次伤害会被完整的初始护盾抵消。
- 骷髅、流浪者没有近战 AI，给它们剑不会挥砍；要让它们的护盾附魔生效请使用附魔弓。
- 护盾提升的来源列表与会话状态只在内存中，服务器重启后清空；护盾值本身会写入实体 NBT。
- TACZ 兼容通过反射实现，若 TACZ 修改类名/方法名会静默失效。
- 若其他模组在本模组之后修改 `LivingHurtEvent` 的伤害数值，护盾记账可能与最终伤害不一致。
- 破碎层数无上限，但效果图标上的等级最多显示到 127（原版网络包用 byte 传 amplifier），实际扣减不受影响。

---

## 许可与素材

- 许可证：**All Rights Reserved**（见 `mods.toml`）。
- 物品与效果图标基于 Minecraft 原版贴图换色/改编，仅适合个人与学习用途；
  公开发布前请确认所用素材的授权。
