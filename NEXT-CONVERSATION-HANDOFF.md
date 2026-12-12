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
> **卡点不在构建，而在同步**：本机没有 git 仓库、没有任何 GitHub 凭据，无法推送；GitHub HEAD 仍是 `72331ea96` 的旧状态。

Blue Shield 已到 **1.2.1**，包含独立护甲/韧性乘区、无上限破碎、完整条状 HUD、吸收固定 /16、护甲/韧性图标。
**当前唯一未完成事项：把本地 9 个文件推上去、删掉 GitHub 上 9 个过期文件，然后用 CI 的 lint 步骤复验。**

---

## 1. 项目事实

| 项 | 值 |
| --- | --- |
| 本地路径 | `/Users/caozhan/BlueShield` |
| 包名 | `com.example.blueshield` |
| Minecraft | **1.20.1** |
| Forge | **47.4.29**（本轮刚从小 47.2.0 改过来） |
| Java | 17 |
| Gradle Wrapper | 8.1.1 |
| 模组版本 | **1.2.1** |
| 构建产物 | `build/libs/blueshield-1.2.1.jar` |
| GitHub 仓库 | `adebllst/BlueShield-Mod-1.20.1-forge` |
| GitHub HEAD 提交 | `72331ea96`（2026-12-12T14:52:16Z，"Add files via upload"） |
| 最近一次 run | `48987976491`，提交 `72331ea96`，**success**，2m33s |
| run 链接 | https://github.com/adebllst/BlueShield-Mod-1.20.1-forge/actions/runs/48987976491 |
| 最近产物 | artifact `blueshield-jar`，50418 bytes |
| ✅ 构建状态 | **通过**。`Build with ForgeGradle` 无报错；不存在待定位的编译错误 |
| ⚠️ 该 jar 的实际问题 | GitHub HEAD 的源码仍有 2 处运行期缺陷 → 第一次伤害结算即崩。已本地修复，**未推送** |

> 用户明确说过：Minecraft 版本是 **1.20.1**，Forge 是 **47.4.29**。不要再说“Forge 47.2.0”。

---

## 2. 当前本地与 GitHub 的差异（已逐文件核对，2026-12-12 23:25）

核对方法：下载 `main` 的 tarball 到 `/tmp/gh-bs`，与 `/Users/caozhan/BlueShield` 做 `diff -rq`。

**先说结论：`build.gradle`、`settings.gradle`、`blueshield.mixins.json` 在两边已经**完全一致**，Forge 两边都是 47.4.29
（之前担心的「GitHub 还是 47.2.0」已不成立）。

`gradle.properties` 现在**有意不同**：本地 `mod_version=1.2.1`，GitHub 仍是 `1.2.0`。这就是下面的 9 号文件。

### 2.1 需要上传/覆盖的 9 个文件

| # | 路径 | 变化 |
| --- | --- | --- |
| 1 | `src/main/java/com/example/blueshield/damage/DamageSourceContext.java` | **新文件**（新包 `damage`），替代 mixin 包内的旧版 |
| 2 | `src/main/java/com/example/blueshield/mixin/CombatRulesMixin.java` | 改为 `import com.example.blueshield.damage.DamageSourceContext` |
| 3 | `src/main/java/com/example/blueshield/mixin/LivingEntityMixin.java` | 同上 import；HEAD 回调 `CallbackInfo` → `CallbackInfoReturnable<Float>` |
| 4 | `tools/mixin_lint.py` | **新文件**，Mixin 打包静态检查 |
| 5 | `.github/workflows/build.yml` | 加 `Lint mixin packaging` 步骤；补回 `permissions` / `timeout-minutes`；失败时上传 `build.log`；jar 路径改通配符 |
| 6 | `README.md` | 目录树加 `damage/`、`tools/mixin_lint.py`；新增「Mixin 编写约束」「工作台合成」小节 |
| 7 | `src/main/resources/data/blueshield/recipes/iron_apple.json` | **新文件**，铁苹果有序合成 |
| 8 | `src/main/resources/data/blueshield/recipes/diamond_apple.json` | **新文件**，钻石苹果有序合成 |
| 9 | `gradle.properties` | `mod_version=1.2.0` → `1.2.1`（唯一的功能性版本改动） |

### 2.2 需要从 GitHub 删除的 9 个文件

| # | 路径 | 原因 |
| --- | --- | --- |
| 1 | `src/main/java/com/example/blueshield/mixin/DamageSourceContext.java` | **必须删**。留在 mixin 包内会被新 lint 判为 error，CI 直接红 |
| 2 | `src/main/resources/assets/blueshield/textures/gui/blue_heart.png` | 旧蓝心 HUD 残留，代码已不再引用 |
| 3 | `.../textures/gui/blue_heart_background.png` | 同上 |
| 4 | `.../textures/gui/blue_heart_half.png` | 同上 |
| 5 | `tools/textures/blue_heart.json` | 同上（像素规格） |
| 6 | `tools/textures/blue_heart_background.json` | 同上 |
| 7 | `tools/textures/blue_heart_half.json` | 同上 |
| 8 | `tools/__pycache__/generate_texture_specs.cpython-313.pyc` | 误提交的字节码 |
| 9 | `docs/preview.png` | 过期截图，README 未引用 |

> 1 号是硬性阻塞项，2–9 号只是洁癖与体积。**注意删 8 号时要先进 `tools/__pycache__/` 目录**。

### 2.3 上传顺序无关，但必须一次性做完

如果只上传不删除，CI 会因为旧的 `mixin/DamageSourceContext.java` 报：
`ERROR class com/example/blueshield/mixin/DamageSourceContext sits inside declared mixin package ... but is not listed as a mixin`
—— 这是新 lint 步骤**故意**让构建失败，防止又把崩溃 jar 发出去。

---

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

## 4. 构建配置

`build.gradle`：

- ForgeGradle `[6.0,6.2)`
- `org.spongepowered.mixin` **0.7.38**
- `annotationProcessor 'org.spongepowered:mixin:0.8.5:processor'`
- `mixin { add sourceSets.main, "blueshield.refmap.json"; config "blueshield.mixins.json" }`
- jar manifest 有 `MixinConfigs: blueshield.mixins.json`

`settings.gradle`：

- `pluginManagement` 增加 Sponge 仓库：
  `https://repo.spongepowered.org/repository/maven-public/`

`gradle.properties`：

```properties
minecraft_version=1.20.1
forge_version=47.4.29
mod_version=1.2.1
```

`src/main/resources/META-INF/mods.toml`：

- `version="${mod_version}"`，构建时展开为 1.2.1。
- Forge 依赖范围 `[47,)`。

`.github/workflows/build.yml`：

- JDK 17
- `./gradlew build --no-daemon --stacktrace 2>&1 | tee build.log`（失败时把 `build.log` 作为 artifact 上传）
- `python3 tools/mixin_lint.py` 检查产出的 `build/libs/blueshield-*.jar`（**硬性失败**，不是 warning）
- 上传 `build/libs/blueshield-*.jar`（通配符，版本号变化不用改 workflow）
- `permissions: contents: read` + `timeout-minutes: 60`

---

## 5. 当前未解决问题

### 5.1 已经不再是问题的事

- ❌「Actions 构建失败」→ **假的**。`72331ea96` 的 run `48987976491` 是 success。
- ❌「拿不到具体报错」→ 不再需要。构建本身没报错。
- ❌「Forge 版本还是 47.2.0」→ 本地与 GitHub 都已是 47.4.29。

### 5.2 真正剩下的唯一问题：本地修复没同步上去

GitHub HEAD `72331ea96` 的源码仍有 2 处运行期缺陷（已用 `tools/mixin_lint.py` 在真实 class 上验证，精确复现 **4 个 ERROR**）：

1. `com/example/blueshield/mixin/DamageSourceContext` 落在 `blueshield.mixins.json` 声明的 mixin 包内 → 被引用时抛
   `IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly`。
2. `LivingEntityMixin#blueshield$captureSource` 注入的是 `...F`（非 void）方法，却用 `CallbackInfo` → Mixin 拒绝整个类，
   `require = 0` 让失败静默通过，`DamageSource` 从未被捕获。

本地修复版同样经 lint 验证：**0 error / 0 warning**。

### 5.3 验证是怎么做的（不需要 JDK 17 / 不需要 ForgeGradle）

本机磁盘只剩 ~1.7 GiB，跑不了 ForgeGradle，所以改用「真实源文件 + 最小 stub」的办法：

1. 从 Sponge maven 下 `org.spongepowered:mixin:0.8.5`；
2. 手写 8 个 stub（`DamageSource` / `CombatRules` / `LivingEntity extends Entity` / `LogUtils` / `slf4j.Logger` /
   `ForgeConfigSpec` + `BlueShieldConfig`）；
3. `javac --release 17` 编译**真实的** `CombatRulesMixin`、`LivingEntityMixin`、`DamageSourceContext`（新旧两版各一次）；
4. 打成 jar，跑 `tools/mixin_lint.py`。

结果：旧版 `4 error(s)`、新版 `0 error(s)`。仓库在 `/tmp/bsv/`（临时，可丢）。

### 5.4 下一步必须做

1. 按 **§2.1** 上传 9 个文件网页（`Add file → Upload files`，或对已有文件用编辑按钮整段替换）。
   新增文件建议用 `Add file → Create new file` 直接敲完整路径，避免网页拖拽丢失目录层级。
2. 按 **§2.2** 删掉 9 个过期文件（1 号是硬性阻塞项）。
3. 触发 `Build Forge Mod`（推 main 会自动触发，也可 `workflow_dispatch`）。
4. 预期：`Lint mixin packaging` 打印 `<jar>: 0 error(s), 0 warning(s)`，artifact `blueshield-jar` 可下载。
5. 如果 lint 反而报错，日志现在已经会自动以 `build-log` artifact 上传，**不再需要手改 workflow**——§5.5 那段已经合并进仓库里的 `build.yml`。

### 5.5 已经内置到 build.yml 的诊断能力

```yaml
      - name: Build with ForgeGradle
        shell: bash
        run: |
          set +e
          ./gradlew build --no-daemon --stacktrace 2>&1 | tee build.log
          exit ${PIPESTATUS[0]}

      - name: Upload build log on failure
        if: failure()
        uses: actions/upload-artifact@v4
        with:
          name: build-log
          path: build.log
          if-no-files-found: ignore
```

> 已知限制：**这个本机装不了 JDK 17，也没有 git 仓库/凭据**，所以无法本地构建、无法直接推送。
> 想在本地一次搞定，需要先腾出 ≥6 GiB 磁盘并装 JDK 17，再 `git init` + 配 PAT。

---

## 6. 已知注意事项

- 本地没有 JDK 17，磁盘只剩约 1.7 GiB，**跑不了 ForgeGradle**。可用的验证手段是 §5.3 的「真实源文件 + stub + `javac --release 17` + `mixin_lint.py`」。
- 本地目录**不是 git 仓库**（无 `.git`），也没有任何 GitHub 凭据/SSH key，所以 agent 无法 push；只能产出清单让用户网页上传。
- 用户不希望只给源码 ZIP；目标是可安装的 `blueshield-1.2.1.jar`。
- 1.2.0 是**已知会崩**的版本（第一次受伤即崩）；1.2.1 才是修复版，不要再用 1.2.0 这个号。
- GitHub 网页上传不会删除远端旧文件，必须手动删除旧类/旧资源（见 §2.2）。
- 条状 HUD 使用 `RenderGuiOverlayEvent.Post`（HOTBAR），不是 `RegisterGuiOverlaysEvent`。
- `CombatRulesMixin` 的 4 参 target 在 1.20.1 不存在；这是刻意移除的。
- `DamageSourceContext` 在 `com.example.blueshield.damage`，**绝对不要移回 mixin 包**。
- `required: false` + 所有注入 `require = 0` 是为了冲突时不崩溃；代价是目标缺失时功能可能静默失效，日志会提示。**这正是要靠 `mixin_lint.py` 兜住的原因。**

---

## 7. 新对话开场提示（可直接复制）

```text
继续 BlueShield 项目，先读 /Users/caozhan/BlueShield/NEXT-CONVERSATION-HANDOFF.md 的 §0 和 §2。

背景更正（重要）：这个项目并没有"构建失败"。GitHub run 48987976491（提交 72331ea96）是 success。
真正的问题是 GitHub HEAD 源码有 2 处只在运行期炸的 Mixin 缺陷，本地已经修好、并用
tools/mixin_lint.py 在真实编译产物上验证过（旧版 4 error，新版 0 error）。

当前状态：
- Minecraft 1.20.1 / Forge 47.4.29 / mod_version 1.2.1
- 本地路径 /Users/caozhan/BlueShield（注意：不是 git 仓库，没有 .git，也没有 GitHub 凭据，无法 push）
- GitHub adebllst/BlueShield-Mod-1.20.1-forge，HEAD 仍是 72331ea96
- 本机只有 JDK 21/24，没有 JDK 17，磁盘只剩约 1.7 GiB，跑不了 ForgeGradle

待办：按 §2.1 上传 9 个文件、按 §2.2 删除 9 个过期文件，然后触发 Build Forge Mod 复验。
不要改回 4 参注入，不要把 DamageSourceContext 放回 mixin 包。
```

---

## 8. 关键文件索引

```text
src/main/java/com/example/blueshield/
├── BlueShieldMod.java
├── client/CustomHudOverlay.java
├── config/BlueShieldConfig.java
├── damage/DamageSourceContext.java
├── mixin/CombatRulesMixin.java
├── mixin/LivingEntityMixin.java
├── shield/ShieldData.java
├── shield/ShieldManager.java
├── shield/ShieldEventHandler.java
├── enchantment/WeaponEnchantHandler.java
├── item/ShieldAppleItem.java
├── loot/ReplaceItemLootModifier.java
└── compat/TaczCompat.java

src/main/resources/
├── META-INF/mods.toml
├── blueshield.mixins.json
├── assets/blueshield/lang/{en_us,zh_cn}.json
├── assets/blueshield/textures/gui/bar_{bg,red,blue,yellow,gold}.png
├── assets/blueshield/textures/gui/icon_{armor,toughness}.png
├── assets/blueshield/textures/item/{iron_apple,diamond_apple}.png
├── assets/blueshield/textures/mob_effect/{fracture,shield_boost,shield_regeneration}.png
└── data/{forge,blueshield}/loot_modifiers/*.json

.github/workflows/build.yml
build.gradle
settings.gradle
gradle.properties
README.md
```
