# 分形叠城街边小店

四个主街区每城固定生成 **30 个战利品箱**。新计算的城市起点另带 **3～5 座小店**，每店有 0、1 或 2 个独立货品箱。小店抽到零箱时，相同位置放置装饰木桶。见[十种店铺的货品与概率](fractal-city-chests.md#十种街边小店)。

## 参考与设计

- 四区小店的支路都接入 Y=101 环线。中心店在西北公共街与东南楼梯庭的空地中二选一，外围地块沿可接入现有道路的一边布置。玩家可从环线沿等高支路走到店前铺地，再由正门进入。住宅部分见[叠城住宅内饰](fractal-city-interiors.md)。
- 美国国家公园管理局的加油站调查把泵岛、展示或修理区与服务间分开，并记录了独立薄棚与折翼天棚。叠城将两座泵岛分到中线两侧，收银在后侧小房，两种雨棚分别用水平檐和两端抬起的薄屋面。 [Historic Gas Stations](https://www.govinfo.gov/content/pkg/GOVPUB-I29-PURL-gpo20922/pdf/GOVPUB-I29-PURL-gpo20922.pdf) · [Texas Historical Commission 调查，第 7-12 页](https://www.thc.texas.gov/public/upload/preserve/survey/highway/TxDOT%20Field%20Guide%20to%20Gas%20Stations%20in%20TX%202016.pdf)
- Clement and Rossiter Store 档案第 6 页的街角加建平面有斜向前沿、开放售卖面和独立的储藏室。转角超市以侧窗和正面窗连续转角，平面上从店门进入货架之间，再过三格宽门到后仓。生鲜市场改成临街篷和靠门展示，补货仍走后仓。 [HABS 调查及平面图](https://tile.loc.gov/storage-services/master/pnp/habshaer/nh/nh0200/nh0258/data/nh0258data.pdf)
- K67 展示的模块允许同一尺度服务不同用途。报刊亭用低窗台和书报架，咖啡亭把工作台和座位分到两边，花亭以采光顶和花台把入口夹出来。三个中心候选建筑的高度都低于上方环线。 [MoMA 藏品](https://www.moma.org/collection/works/273535) · [ETH Zürich K67 展览](https://ausstellungen.gta.arch.ethz.ch/en/exhibitions/kiosk-k67)
- 叠城的支路、铺地和店铺分别布置，店铺按用途分为中心小亭和街边店两组候选。设计参考了 [GDPC 房屋教程](https://gdpc.readthedocs.io/en/latest/getting-started/tutorial-house.html) 和 [GDMC-2026 建筑配置](https://github.com/Slothlab-UCSC/GDMC-2026#adding-buildings)。所有方块设计均为原创。

## 小店和铺地

| 店型 | 看点与通路 |
| --- | --- |
| 报刊亭、咖啡亭、花亭 | 报刊亭是两片书报窗台，咖啡亭有暖木横梁和前檐座位，花亭以浅色玻璃顶照亮花台。 |
| 折翼加油站、平顶加油站 | 从两座泵岛之间直进后方收银间。折翼棚有分段收边，平顶棚以水平线条呼应工坊。 |
| 转角超市、生鲜市场 | 入口接收银、售卖货架及独立后仓。生鲜市场的门侧另有室外展示。 |
| 面包店、自助洗衣店、单车修理铺 | 面包店用双坡薄檐和烟囱标出烤炉区。洗衣店的机器沿两侧排开。单车铺有侧面抬起的卷门和一列检修台。 |

同座城从两个中心地块择一，再从七个街边地块抽 2～4 处。同座城的店型不重复。Y=101 支路连到主环线，路面遵循街区原本高度。店铺盒与支路均在原四区的 224 × 224 格内。场地占位为 17 × 17 格，铺地范围按建筑用地缩进。结构在生成起点存储实际选中的模板和朝向。

每店以 40% / 40% / 20% 的概率生成 0 / 1 / 2 个货品箱。中心与外围使用同一箱数规则，小店的额外箱子每城范围为 0～10。旧存档已生成区块或已保存的城市起点照原记录保留。

## 编辑和验证

- 每种店型都有 0、1、2 个货品箱的三种 NBT 变体，另有九份独立铺地模板。随模组分发的模板位于 `data/mathmaster/structure/fractal_city/shops/v1/`，地块旋转和箱位见[店铺清单](../../../src/main/resources/data/mathmaster/fractal_shops/layout.json)。
- `worldgen/FractalCityShops` 依据世界种子和城市位置选择店铺。每个 `FractalCityStructure` 起点只加入它负责的区块里的店铺和支路。
- 验证时逐一核对十种店型的门口朝向、铺地与支路的高差、箱位和桶位，以及支路跨区块处的连续性。中心店不应阻塞上层环线，外围店铺的补货通道应保持畅通。
