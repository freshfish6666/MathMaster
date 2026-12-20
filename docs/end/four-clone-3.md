# 4的3号分身

- 实体 `mathmaster:four_clone_3`，MathMaster 创造页刷怪蛋 `mathmaster:four_clone_3_spawn_egg`。可用刷怪蛋设置原版刷怪笼，也支持 `/summon`。
- 基础生命 20、护甲 2，普通难度电磁炮基础伤害 5。实体箱 0.72×1.95 格，索敌 18 格，约 11 格内有视线且站地时可起手。
- 基础击杀经验 5 点。死亡掉落 1～2 个红石粉，另有 25% 概率掉落 1 个素粒。抢夺只增加红石粉数量。战利品表为 `mathmaster:entities/four_clone_3`。
- 炮管抬起后先跟踪目标 12 tick，再锁定整条轨迹并预警 12 tick。侧墙能反射命中目标时优先选最短的有效反射线路，否则直射。射线沿方块原生碰撞面计算，最长 12 格、最多反射一次，光束半径 0.24 格。
- 开火只结算一次，每名合规玩家最多命中一次。锁定期间目标可以横移躲开。开火前复核锁定光路和炮口位置，光路改变或本体被推离起手位置超过 0.125 格则取消该发。开火后收势 12 tick，光束在前 6 tick 内淡出。从开火时起至少等 68 tick 才能再次起手。
- 原生人形方块模型沿用 1 号分身的脸部纹理和浅粉长发，穿紫灰机械护甲和铜色接缝。右臂为中空炮管，抬炮、蓄能和后坐由同步状态驱动。入口为 `entity/FourGunnerEntity`、`entity/FourGunnerAim`、`client/entity/FourGunnerModel`、`client/entity/FourGunnerRenderer`。

```mcfunction
/summon mathmaster:four_clone_3 ~ ~ ~
/give @s mathmaster:four_clone_3_spawn_egg
```
