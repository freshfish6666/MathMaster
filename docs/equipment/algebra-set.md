# 代数集合

代数受刑者正常死亡固定掉落1个代数集合，不直接散落材料或代数之环，抢夺不增加数量。沿用原版doMobLoot、死亡/掉落事件及自定义战利品表覆盖。

沿用物品 `mathmaster:set` 和原模型，仅增加CUSTOM_DATA `mathmaster_set_type:"algebra"`，显示“代数集合”；同组件可叠64，不增加独立物品/创造变体。几何/未分类/未知类型集合保持原规则。

与所有集合及空集一样，掉落物防火、防熔岩烧毁，并沿用下界合金的原版熔岩漂浮行为；共用属性与旧存档规则见 `docs/equipment/geometry-set.md`。

主副手右键服务端消费1件，以下整数数量分别等概率抽取：

| 奖励 | 数量/概率 |
|---|---|
| 素锭 | 6～8 |
| 灵虚块 | 1～2 |
| 钻石 | 8～16 |
| 下界合金锭 | 0～2，0即不获得 |
| 代数之环 | 固定1件 |
| 素块 | 独立5%获得1件 |

不含素数核心、附魔金苹果或额外抽奖。代数之环每次固定获得，不读写几何集合的两次配对保底记录。

开启复用现有完整发放事务：背包装不下时原位生成溢出物；任意溢出生成被否决，回滚全部背包/袋子组件并撤销已生成物，不消耗集合。创造开启同样消费，不吞溢出；成功后播放原开袋声并显示实际非空奖励。

入口 `item/SetItem#createAlgebra/isAlgebra/use/deliver`；Boss表 `data/mathmaster/loot_table/entities/algebra_condemned.json`，奖励表 `data/mathmaster/loot_table/rewards/algebra_set.json`，数据包可覆盖。戒指规则见 `docs/equipment/algebra-ring.md`；不改原几何表或保底附件。

```mcfunction
/give @s mathmaster:set[minecraft:custom_data={mathmaster_set_type:"algebra"}]
```
