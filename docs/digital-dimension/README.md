# 数字维度

维度ID为 `mathmaster:digital_dimension`，使用 Minecraft 1.21.1、NeoForge 21.1.248 和 Java 21。地表分为数字荒原、[绯霞花谷](fairy-valley/README.md#绯霞花谷)、[分形叠城](fractal-city/README.md)与[考拉兹之森](collatz-forest/README.md#考拉兹之森)，地下为同一维度里的地下海。数字荒原有[回阶之庭](wasteland/returning-court.md#回阶之庭)、[零点之井](zero-well.md)和零散的[废弃建筑](wasteland/README.md#荒原废弃建筑)。

## 探索路线

| 区域 | 内容 |
| --- | --- |
| 地形与环境 | [从地表到地海](terrain.md) · [地海岩顶与海床](terrain.md#地海岩顶与海床) · [区域音乐、雾与视距](environment.md) |
| [数字荒原](wasteland/README.md) | [回阶之庭](wasteland/returning-court.md) · [天象异变](wasteland/celestial-events.md) · [荒原战利品](wasteland/wasteland-loot.md) |
| [绯霞花谷](fairy-valley/README.md) | [双面机制](fairy-valley/README.md#花谷的翻面与恢复) · [小花](fairy-valley/README.md#小花) · [花谷战利品](fairy-valley/valley-loot.md) |
| [分形叠城](fractal-city/README.md) | [宝箱](fractal-city/fractal-city-chests.md) · [追猎](fractal-city/city-husk.md) · [道具与合影](fractal-city/fractal-city-items.md) |
| [考拉兹之森](collatz-forest/README.md) | [Q 祭坛](collatz-forest/q-altar.md) · [Steve](collatz-forest/steve.md) · [森林战利品](collatz-forest/forest-loot.md) |
| 装备与地海入口 | [素纹护甲](prime-armor.md) · [分布刻印台](distribution-imprinter.md) · [零点之井](zero-well.md) |

## 进出

获得数字 4 的力量后，触碰[数学殿堂](../mathematics-hall.md#王座后的数字维度门)开启的门面会弹出独立的出发确认界面。选择“我准备好了”才会前往数字荒原。选择“暂时离开”或按 Esc 关闭后，需要离开门面再接触才会重新提示。多人同行时每人单独确认。

传送门只通往数字维度。抵达后不生成回程门，旧存档中数字维度内的门面也不再传送。可以通过[回归](../systems/return.md)前往已记录的外界锚点。数字维度允许用床设置重生点，死亡后可能仍在这里重生。

有资格的玩家打开确认界面时，服务端预加载落点及周围一圈共 3×3 个区块，让原版能尽早向玩家发送落点区块。多人共用这片区域，各自持有独立的临时加载请求。确认时刷新请求。落点区块已完整加载时立即传送，否则保留界面，每刻检查一次，等到落点区块可以发送再传送，最多等待 200 刻。期间仍可取消。关闭界面即撤销本人的请求，长时间未确认的请求会自行到期。

传送前复核玩家仍在线、存活、非旁观、有资格，且仍位于原世界、距原门方块中心不足 4 格，门面仍存在。按高度图在 Z=10、X=8、10、6、12、4 依次检查支撑面、脚部和头部，避开明火、灵魂火、岩浆块、液体等危险方块。优先选择没有其他存活且非旁观玩家占用的安全位置。所有安全位置都有人时共用首个安全位置。找不到安全位置或加载超时，玩家留在原处并收到提示。传送不会改动落点方块。

入口 `block/DigitalPortalBlock`、`menu/DigitalPortalMenu`、`client/DigitalPortalScreen`、`dimension/DigitalDimension`。

有指令权限时，可以在数字维度内用 `/tp @s 0.5 8 0.5` 直接查看地下海，在海面上方留有数格空间。回地表可用 `/tp @s 8.5 130 10.5` 在创造模式飞降到初始落点附近。
