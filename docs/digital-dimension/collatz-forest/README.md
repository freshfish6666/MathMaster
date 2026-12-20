# 考拉兹之森

- 群系 `mathmaster:collatz_forest`。候选中心按 48 区块间隔布置，避开抵达区和分形叠城，森林边缘保留绯霞花谷。天空和远雾偏灰紫，草色偏深苔绿。从数字维度可用 `/locate biome mathmaster:collatz_forest` 找群系，或用 `/locate structure mathmaster:collatz_treehouse` 找中央树屋。
- `worldgen/CollatzGrove` 保留半径 72 格的林心。三条随种子转向的弯曲林带各自在远端分成两支，半径 204 格外权重为零。每支有主色和林窗，交界处红、紫、蓝三色混生。林缘的树木趋于疏矮，地被从苔藓、蕨过渡到草。预生树和天然幼苗检查枝叶范围，避开花谷和叠城。成组天然幼苗保留靠近 10 格后唤醒的行为。详见[考拉兹之树](../../overworld/collatz-tree.md#自动生长)。
- 中央巨木的南侧小径通往根间灯下，随后可沿护栏楼梯上到工坊和观测档案室，并从上层短桥抵达树冠观景台。一层工坊西门正对分布刻印台。上层档案室的东门正对一座 [Q祭坛](q-altar.md)，通往树冠的步道从室内向北延伸。林下入口、树根阴影中的路段和楼梯设有灯。地面生成对根座和南侧入口整地，外沿渐接林地坡度。巨木和南侧通路周边为预生树及天然幼苗预留生长间距。
- 新结构起点使用 `data/mathmaster/structure/collatz_treehouse/v3/` 的 49 片模板。护林工坊有两个宝箱，观测档案室和树冠观景台各一个。四箱均可直接开启，详见[森林战利品](forest-loot.md#中央树屋)。已有结构起点继续读取其保存的分片，`v1/` 和 `v2/` 随游戏保留。地形与植被改动写入新区块。树屋主体为 85 × 87 × 85 格。按主体模板坐标，地表锚点为 `(42,4,42)`，南侧入口脚点为 `(42,5,84)`，工坊的分布刻印台位于 `(71,22,36)`。
- 入口为 `worldgen/CollatzForestLayout`、`worldgen/CollatzForestFeature`、`worldgen/CollatzTreehouseStructure`，地形密度资源为 `worldgen/density_function/digital/forest_ground.json`。

[Q 祭坛](q-altar.md) · [Steve 的两阶段战斗](steve.md) · [森林战利品](forest-loot.md)

[返回数字维度](../README.md)
