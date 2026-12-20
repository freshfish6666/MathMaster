# MathMaster 玩法与技术手册

这里收录玩家能遇到的机制和服务端实际执行的规则，包含隐藏奖励、战利品概率和 Boss 阶段。初次游玩可以先看[安装与入门](../README.md)。下文对应当前源码，已发布版本的变更见[更新日志](../CHANGELOG.md)。

## 学习与成长

| 主题 | 详细规则 |
| --- | --- |
| 答题 | [题库格式与休息提醒](systems/quiz-banks.md) · [智识、数学书与装备](systems/intellect-equipment.md) · [答题与结算边界](development/code-health.md) |
| 公理 | [规则与数值](systems/axioms.md) · [公理匣](systems/axiom-case.md) · [素数连击](systems/prime-combo.md) · [回归与锚点](systems/return.md) |
| 冒险记录 | [成就树](systems/advancements.md) · [数字污染](systems/digital-pollution.md) · [污染致死与击杀归属](development/death-settlement.md) · [对话](systems/dialogue.md) |
| 武器与饰品 | [素数手枪](equipment/prime-pistol.md) · [谐谱](equipment/harmonic-sword.md) · [反证之盾](equipment/refutation-shield.md) · [几何棱镜](equipment/geometric-prism.md) · [代数之环](equipment/algebra-ring.md) |
| 集合 | [几何集合](equipment/geometry-set.md) · [代数集合](equipment/algebra-set.md) |

## 从主世界到末地

### 主世界

- [未竟之门](overworld/structures.md) · [N 类试炼](overworld/n-trial.md) · [N 祭坛](overworld/n-altar.md) · [试炼刷怪笼配置](n-altar-trial-spawners.md)
- [几何圣所](overworld/geometry-sanctuary.md) · [几何祭坛](overworld/geometry-altar.md) · [几何构造体](overworld/geometry-construct.md) · [几何持有者](overworld/geometry-holder.md)
- [考拉兹之树](overworld/collatz-tree.md)

### 下界

- [未完成下界传送门](nether/nether-gateway.md) · [代数刑场](nether/substitution-scaffold.md) · [Z 祭坛](nether/z-altar.md)
- [代数受刑者](nether/algebra-condemned.md) · [骷髅恶魔](nether/skeleton-demon.md) · [被关住的少女](nether/captive-girl.md)

### 末地

- [受污染的末地石](end/polluted-end-stone.md) · [数蚀浮岛](end/corrupted-sky-island.md) · [数字 5](end/five.md)
- [数学殿堂](mathematics-hall.md) · [数字 4](end/four.md) · [2 号分身](end/four-clone-2.md) · [3 号分身](end/four-clone-3.md) · [4 号分身](end/four-clone-4.md)

### 芝诺之梦

- [梦境规则](zenos-dream/README.md) · [五波遭遇战](zenos-dream/zenos-dream-encounter.md) · [黑雾追逐](zenos-dream/zenos-dream-black-fog.md) · [跑酷与悖论集合](zenos-dream/zenos-dream-parkour.md)
- [建造与挖掘惩罚](zenos-dream/zenos-dream-building.md) · [梦境陀螺](zenos-dream/dream-top.md) · [管理员重置](zenos-dream/zenos-dream-reset.md)

## 数字维度

[如何进入与返回](digital-dimension/README.md#进出) · [地形、矿物与地海](digital-dimension/terrain.md) · [音乐、雾和视距](digital-dimension/environment.md)

| 地区 | 建筑、事件与生物 | 道具与奖励 |
| --- | --- | --- |
| [数字荒原](digital-dimension/wasteland/README.md) | [回阶之庭](digital-dimension/wasteland/returning-court.md) · [天象异变](digital-dimension/wasteland/celestial-events.md) · [零点之井](digital-dimension/zero-well.md) | [荒原战利品](digital-dimension/wasteland/wasteland-loot.md) |
| [绯霞花谷](digital-dimension/fairy-valley/README.md) | [翻面与恢复](digital-dimension/fairy-valley/README.md#花谷的翻面与恢复) · [小花](digital-dimension/fairy-valley/README.md#小花) · [鸭翼战机](digital-dimension/fairy-valley/README.md#鸭翼战机) | [花谷战利品](digital-dimension/fairy-valley/valley-loot.md) |
| [分形叠城](digital-dimension/fractal-city/README.md) | [城骸](digital-dimension/fractal-city/city-husk.md) · [黑翳](digital-dimension/fractal-city/black-wraith.md) · [试衣人偶](digital-dimension/fractal-city/fitting-mannequin.md) | [宝箱与概率](digital-dimension/fractal-city/fractal-city-chests.md) · [掉落与合影](digital-dimension/fractal-city/fractal-city-items.md) |
| [考拉兹之森](digital-dimension/collatz-forest/README.md) | [Q 祭坛](digital-dimension/collatz-forest/q-altar.md) · [Steve 两阶段战斗](digital-dimension/collatz-forest/steve.md) | [森林战利品](digital-dimension/collatz-forest/forest-loot.md) |

- 叠城街区还有[街边小店](digital-dimension/fractal-city/fractal-city-shops.md)和[庭院住宅](digital-dimension/fractal-city/fractal-city-interiors.md)。
- 装备规则见[素纹护甲](digital-dimension/prime-armor.md)与[分布刻印台](digital-dimension/distribution-imprinter.md)。

## 服主与开发者

- [构建与检查](development/build.md) · [存档和网络兼容](development/save-compatibility.md)
- [公共 API 与联动](integrations.md) · [机器可读契约](integration-contract.json)
