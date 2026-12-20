# 数蚀浮岛

自然结构/模板ID均为`mathmaster:ruins/digitally_corrupted_sky_island`。MC1.21.1 / NeoForge21.1.248 / Java21。

## 模板

模板 `src/main/resources/data/mathmaster/structure/ruins/digitally_corrupted_sky_island.nbt` 保留原始 NBT 数据。尺寸40×35×40，DataVersion3955，无实体；56,000条方块记录，包括51,785空气、3,969块污染末地石。实际非空气包围范围为本地X=4～33、Y=1～22、Z=5～30，主体岛面约Y=11，顶部装饰至22。随机四向水平旋转，不镜像、不归一化坐标。

使用原版SinglePoolElement/PoolElementStructurePiece，rigid投影、terrain_adaptation=none、IGNORE_WATERLOGGING。增加原版AIR忽略处理器，模板空气不清除世界中的其他方块；实体/几何及非普通箱子的NBT不经奖励处理器修改。陷阱箱及两个潜影盒均保留原有物品、组件、位置及朝向。

## 一岛五奖

五个普通单箱本地坐标依次为(15,6,23)、(13,7,13)、(25,7,24)、(21,8,9)、(27,8,12)，都原本为空。

每座岛从五种奖励的120种排列中随机选择一种，分别放入五箱中心槽13，各数量1：`mathmaster:dream_top`、`minecraft:diamond_block`、`minecraft:iron_block`、`minecraft:gold_block`、`mathmaster:lingxu_block`。每种恰好一次，陀螺落入各箱的边际概率20%；没有额外随机战利品。奖励按箱内物品取得，不改变箱子以外的建筑方块。

`SkyIslandRewards`在结构起点生成时取得一个随机long种子及五箱的原始本地坐标；Fisher–Yates打乱五项奖励。种子/坐标随原版部件的内联processors保存，处理时只读原始坐标，不依赖区块、放置顺序、放置用随机数或打开箱子时机。仅处理`minecraft:chest`，复制原NBT并替换Items，去除LootTable/LootTableSeed，其他字段保持；陷阱箱不会匹配。生成后库存按原版方块实体保存，取走后不补、不重抽。没有区块加载重填监听，也不修改共享模板实例。

## 自然生成与高度

仅末地高地`minecraft:end_highlands`、末地中地`minecraft:end_midlands`允许自然生成；显式要求实际非空气占地完全位于中心半径1024格圆外。沿用末地城的旋转后原生5×5采样地面门槛（结果≥60），排除纯虚空/低小岛候选。

结构集`mathmaster:digitally_corrupted_sky_islands`：random_spread、spacing20、separation11、triangular、frequency0.33333334、独立salt184735417，默认原生频率削减算法。候选密度约末地城的1/3，独立分布；实际成岛比例还受群系/原生地形门槛/中心圆及高度筛选影响，不承诺每三座城对应一岛或固定相邻距离。

按旋转后真实非空气包围范围确定水平中心，逐列查询占地下方的生成器WORLD_SURFACE_WG最高地面方块Y。取全占地最高值`h`，模板原点Y=`h+10−最低本地实体Y`（本模板最低Y=1）；因此最低实际方块Y=h+10，主岛面约h+20。整份模板高度必须在构建范围内；未找到正常地面则跳过。只查询生成器预测高度，不请求/强制加载邻区，不改地形，不填支撑。查询发生在地物和其他结构放置前，不承诺避开后续生成物或玩家建筑。

生成只影响新区域，不回填既有区块，不清理/移动旧存档。默认资源下专用群系只属于末地；数据包对群系/结构集的修改仍按原生规则生效。

## 定位和验收

重启世界后，在末地执行：

```mcfunction
/locate structure mathmaster:ruins/digitally_corrupted_sky_island
/place structure mathmaster:ruins/digitally_corrupted_sky_island
```

`/place structure`仍经过中心范围/地形门槛，建议在外岛陆地测试。原始模板可用`/place template mathmaster:ruins/digitally_corrupted_sky_island`或结构方块查看，但这种直接模板放置绕过自然结构的奖励处理器，五个普通箱子仍为空；正式验证五奖用自然生成或`/place structure`。

Java入口：`worldgen/CorruptedSkyIslandStructure`、`SkyIslandTerrain`、`SkyIslandRewards`、`init/ModStructures`及`MathMaster`注册。数据入口为同ID的worldgen/structure、独立structure_set、tags/worldgen/biome/has_structure；没有新增实体/方块/物品/网络注册。

## 保存兼容

追加结构类型`mathmaster:digitally_corrupted_sky_island`及处理器类型`mathmaster:sky_island_rewards`；原版部件内联保存处理器字段long `seed`、五个不同BlockPos的`chests`列表（各由原版BlockPos.CODEC编码）。坐标为模板本地未旋转值，读取缺失/无效列表拒绝解码，不重掷。原版结构部件保存模板ID、位置、旋转、包围盒及processors，普通箱库存仍是原生Items；没有全局SavedData、附件或同步包，不改既有NBT、注册ID和网络编码。

## 测试要点

- 核对五奖的 120 种排列、注册与概率、四向旋转、模板数据不变、空气忽略、其他容器库存与组件，以及自然定位、地形和高度边界。
- 逆序放置各区块，在每个区块重新解码结构部件并改变放置随机源。五箱应保留相同奖励分配，重启后已取物品不补发。
- 在游戏中分别检查四向外观、岛面探索路线及多人同时接近时的性能。
