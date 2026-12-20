# 代数受刑者场地：代数刑场

英文名 **Substitution Scaffold**。结构与模板ID均为 `mathmaster:trials/substitution_scaffold`。原始模板为 29×10×29 格；资源 `data/mathmaster/structure/trials/substitution_scaffold.nbt` 逐字节保留原文件，包括空气、岩浆、装饰、实体和Z祭坛。不移动祭坛、不扩建基础、不直接生成Boss。

## 自然生成

- 覆盖五种原版下界群系：下界荒地、灵魂沙峡谷、绯红森林、诡异森林、玄武岩三角洲；标签 `mathmaster:has_structure/substitution_scaffold`。允许陆地与岩浆海表面。
- 独立结构集 `mathmaster:substitution_scaffolds`：`random_spread`，spacing 40、separation 12、frequency 0.8、salt 184735139。每40×40区块区域一个随机候选，80%候选通过概率筛选，还要通过避让、群系与地形条件。实际生成密度约为堡垒遗迹的四分之一；不是每个区块25%概率，也不保证每个世界数量比例相同。
- 原版堡垒遗迹与下界要塞共用 `minecraft:nether_complexes`，27/4网格中权重分别为3和2；不能直接把本结构的frequency与堡垒遗迹数量相比。
- 使用原版 `exclusion_zone`：起点XZ各±6区块内有 `minecraft:nether_complexes` 候选起点则跳过。按种子预测，不依赖生成先后或加载邻区块；候选最终因群系等原因失败也会保守排除。降低与堡垒/要塞重叠的机会，不扫描其他结构或其他模组建筑。
- 四向等概率旋转，旋转后包围盒居中于候选区块中心附近。原模板底层Y在31～100寻找；从随机高度向下搜索，再覆盖剩余高度。
- 九个预测噪声地形柱（中心、四角、四边中点）至少五个底层为岩浆或非基岩实块，上方九层至少75%为空气/可替换且无液体；中心上方必须全空。再检查整幅29×29柱的底层以上空间，不允许已有液体或基岩穿入。模板自带岩浆正常保留。Y上界受建筑高度限制，不会在下界基岩顶生成。
- 不做高度归一化或额外填土。允许边缘局部嵌入/悬空；噪声筛选不覆盖后续装饰或其他结构对外观的影响。

## 原有实体与召唤

- Z祭坛保留本地[5,3,14]、[5,3,15]、[5,4,14]、[5,4,15]及原朝向，整座旋转时一起旋转。沿用下界右键、3秒射线增强、消耗整座祭坛召唤Boss的规则，见[Z祭坛](z-altar.md)。
- 少女原本地位置[14.5,2,4.5]，骷髅恶魔[13.417199735457984,2.881705828857484,15.27455686644737]。两只均保存为20生命、持久化；少女的牢笼与右键求助保留。
- 骷髅恶魔每座一只，保留飞行/战斗AI及无重力，不新增巡逻边界或击杀补刷。和平难度沿用敌对生物移除规则。两只均不增加环境随机刷怪条目。
- 使用原版rigid `SinglePoolElement` 和 `PoolElementStructurePiece`，按放置区块裁剪方块及保存实体，原版处理实体UUID和旋转。无自定义组件/NBT格式，保持旧世界其他结构、实体、网络数据兼容。

## 入口与检查要点

Java：`worldgen/SubstitutionScaffoldStructure`、`worldgen/SubstitutionScaffoldTerrain`、`init/ModStructures`。自定义结构类型 `mathmaster:substitution_scaffold`；动态结构JSON及结构集在 `worldgen/structure/trials/`、`worldgen/structure_set/`。

```mcfunction
/locate structure mathmaster:trials/substitution_scaffold
/place structure mathmaster:trials/substitution_scaffold
```

在下界执行。自然生成只影响新区域；已有区块不补生成，世界生成注册更新后须重新进入世界/重启服务器。`/place structure`仍需通过地形与群系筛选，但不执行结构集频率/避让；`/place template`只直接放原模板。

服务端检查范围包括注册/codec、地形边界、四向逐区块放置、跨区块祭坛、实体各一次/坐标/持久化、组件保存、自然locate、真实地形及原版加权结构数量抽样。种子60261025的640×640区块范围中，场地70座、堡垒遗迹286座（约24.5%），其中42座场地中心底层为岩浆；该样本中场地包围盒未与原版堡垒/要塞包围盒重叠。抽样构造原生结构起点，不完整加载整片区域。

现场检查地形融合、岩浆流动、牢笼显示、召唤位置与战斗空间。
