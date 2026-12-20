# 4的4号分身

- 实体 `mathmaster:four_clone_4`，创造页刷怪蛋 `mathmaster:four_clone_4_spawn_egg`，支持原版刷怪笼和 `/summon`。生命 24、护甲 2，默认右手持一把原版三叉戟。
- 站在地面、能看见目标且距离约 4～12 格时可举戟。前 8 tick 跟踪目标，最后 6 tick 锁定方向，第 14 tick 投出。原生三叉戟碰撞与重力用于去程，普通难度命中造成 6 点基础伤害。贴身 2.25 格内持戟可短刺，普通难度 4 点基础伤害。
- 投掷成功后右手腾空。戟命中玩家、撞到方块或实际飞过累计 12 格时立即进入回程，从每 tick 0.12 格逐渐加速到 0.48 格。回程只收回武器，沿途穿过玩家和方块。到手后恢复原物品栈，保留命名等组件，至少再等 26 tick 才能起手投掷。
- 投掷物由分身持有，玩家无法拾取。存档保留投出时的物品栈，读取后复原至空的主手。投掷物卸载或被移除时，仍在运行的分身可收回武器。
- 击杀经验基数为 6 点。死亡掉落 1～2 个海晶碎片，玩家击杀时另有 2.5% 概率掉落 1 把剩余耐久约 20%～40% 的原版三叉戟。抢夺只增加海晶碎片数量。持戟、投掷和回收状态共用战利品表 `mathmaster:entities/four_clone_4`，默认装备掉落率为 0。
- 原生苗条人形沿用 1 号分身的脸和衣装，左肩加护甲。手持和投出均使用原版三叉戟渲染。实体入口 `entity/FourDuelistEntity`、`entity/FourDuelistTrident`，模型入口 `client/entity/FourDuelistModel`、`client/entity/FourDuelistRenderer`。

```mcfunction
/summon mathmaster:four_clone_4 ~ ~ ~
/give @s mathmaster:four_clone_4_spawn_egg
```
