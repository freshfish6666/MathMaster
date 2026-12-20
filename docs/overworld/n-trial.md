# N类试炼

结构ID、模板ID与模板池ID均为 `mathmaster:trials/n_trial`，结构集为 `mathmaster:n_trials`。原始模板 `n_trial.nbt` 为 34×18×33 格，保留灵虚底座、盔甲架、画与其他实体数据，不做高度归一化。接入方式沿用未完成主世界传送门：原版jigsaw、rigid单模板、地表WORLD_SURFACE_WG投影、start_height=-1、beard_thin。随机四向旋转，无额外平坦度检查，接受局部悬空/埋入。

## 分布与群系

48×48区块（768×768格）每区一个随机候选点，spacing=48、separation=18、frequency=0.5，独立salt=184735071。与未完成主世界传送门独立生成，不绑定、不增加强制避让；群系或地形不满足时不生成。separation不是建筑之间保证的格数距离。原版数据生成仅作用于新生成区块，已探索区域不补生成、不定时重建。

17种适用群系：

`minecraft:plains`, `minecraft:sunflower_plains`, `minecraft:desert`, `minecraft:snowy_plains`, `minecraft:savanna`, `minecraft:savanna_plateau`, `minecraft:forest`, `minecraft:flower_forest`, `minecraft:birch_forest`, `minecraft:old_growth_birch_forest`, `minecraft:dark_forest`, `minecraft:cherry_grove`, `minecraft:taiga`, `minecraft:snowy_taiga`, `minecraft:old_growth_pine_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:meadow`。

## 战斗与奖励

四个试炼刷怪笼分别为僵尸、骷髅、数字9、数字8，各5只、同时1只，多人不增怪，无完成奖励。保持模板原有激活状态和NBT；生成参数缺省值沿用原版（40 tick生成间隔、14格检测、30分钟冷却）。祭坛血祭门槛为20，允许公理额外怪物贡献，血祭BGM不变。

模板有6个独立N类遗迹补给箱（mathmaster:chests/n_altar_ruins，每箱4～6次、24项奖励、总权重239，完整数量与附魔规则见[n祭坛说明](n-altar.md#n类遗迹补给)），另有3个原样保留的空箱。祭坛底座已恢复为灵虚块，放置/自然生成后自动进入新的血祭轮次，初始贡献0；其余箱子保留。旧存档的 `required_offerings=15` 保留原值。若采用 20 次的默认门槛，需调整该世界实际加载的配置。

## 定位与放置

在主世界可使用以下指令。

```mcfunction
/place structure mathmaster:trials/n_trial
/locate structure mathmaster:trials/n_trial
```

`/place structure` 执行完整结构放置逻辑。`/place template` 使用不同的邻接更新参数，可能移除双格祭坛。普通与巨型传送门的定位 ID 不变。检查时须核对结构外观、地形落点、模板内实体、四个试炼刷怪笼的视线与生成空间，以及血祭范围。

模板 SHA-256 为 `CA38AFBA8880979D6C12CBFA8D4E45C9470DEB5316940E7C5DCBAC5AAD4FCF47`。
