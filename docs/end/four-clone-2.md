# 4的2号分身

- 实体 `mathmaster:four_clone_2`，刷怪蛋 `mathmaster:four_clone_2_spawn_egg` 在 MathMaster 创造页。支持原版 `/summon`，也可用刷怪蛋将原版刷怪笼设成该实体。
- 生命 16 点，攻击属性 5，实体碰撞箱 0.95×0.85 格，索敌范围 14 格。分身也可独立放置。
- 基础击杀经验 4 点。死亡掉落 1～2 个腐肉，另有 25% 概率掉落 1 张皮革。抢夺只增加腐肉数量。战利品表为 `mathmaster:entities/four_clone_2`。
- 看见生存或冒险玩家时沿地面接近，进入 5 格且脚点高度差至多 1 格时可开始伏身。前 6 tick 朝向玩家，随后锁定方向，蓄势满 10 tick 向前跃出。贴身直扑时会缩短起跳速度。
- 扑击按实际移动路径判定，只尝试命中一名有效玩家。玩家可横移躲避、借墙阻挡或用盾防御。命中走原版生物攻击结算，普通难度基础伤害 5 点。落地、撞墙或入水提前收招，滞留空中最多 14 tick。结束后原地收势 20 tick，下一次蓄势最早在本次扑击结束 60 tick 后开始。
- 模型为原生 Java 方块骨架，四肢有独立肘膝，伏身、前扑、收势与步态由服务端状态驱动。贴图复制 1 号使用的少女头部 UV，并为长发、外套、手脚单独布置纹理。入口 `entity/FourCrawlerEntity`、`client/entity/FourCrawlerModel`、`client/entity/FourCrawlerRenderer`。

```mcfunction
/summon mathmaster:four_clone_2 ~ ~ ~
/give @s mathmaster:four_clone_2_spawn_egg
```
