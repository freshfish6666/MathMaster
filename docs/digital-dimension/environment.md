# 地形音乐、视距与雾

## 地形音乐

| 地点 | MathMaster 曲目 | 原版曲池 |
| --- | --- | --- |
| 数字荒原 | Barren Plain | 通用、沙漠 |
| 分形叠城 | The Inverted City | 通用、末地 |
| 回阶之庭 | `pastoral_to_scaffold` | 通用、草甸 |
| 地下海 | The Pressure of an Empty Room、The Unending Prayer | 水下、深暗之域 |
| 矿洞 | The Pressure of an Empty Room | 溶洞、深暗之域 |
| 考拉兹之森 | Fractured Axiom | 通用、原始针叶林 |

普通曲目播完后重新抽选。Mod 和原版的选曲比例约为 60% 和 40%，刚播过的曲目降低重复概率。进入另一普通地形时，先继续播放，待在新地形满 8 秒后才切换曲池。新音流开始后用 3 秒交叉淡变。两个地形都使用的 Mod 曲目可直接延续，同一文件只打包一份。

区域由服务端判定。基岩隔断以下属于地下海，隔断以上低于 y=88 的石层属于矿洞，高处覆有岩顶的矿洞也可识别。回阶之庭按实际生成结构的边界判断。花谷仍按区域形态绑定音乐，进谷与翻面即时淡变，离谷先淡出再等待新地形稳定。入口 `dimension/DigitalMusicRegions`、`client/DigitalMusicController`。

[城骸全城追猎](fractal-city/city-husk.md#全城追猎)时，城内玩家跳过普通区域的 8 秒等待，循环播放 The Hunt Through Impossible。音流就绪后用 0.55 秒切入。离城交叉淡变回普通曲目，淡变中折返可继续原音流。显影触发归零时立即停曲，演出完毕恢复普通选曲。追猎状态由 `network/CityHuntStatePayload` 同步，独立于城骸实体的可见距离。

## 视距与雾

数字维度全境的区块视距上限为 7 区块（112 格）。实际视距取服务器设置、玩家设置与 7 三者中的最小值。服务端按此范围追踪和发送区块，客户端通过原版缓存半径包同步，离开时恢复目的维度的视距。模拟距离由服务器单独设置。入口为 `dimension/DimensionViewDistance`。

荒原、叠城和考拉兹之森的露天地形雾由 `client/DigitalWastelandFog` 处理，雾的远端随有效视距缩短。荒原近雾在 36 格或更近处开始。矿洞、地下海、流体内视野以及失明和黑暗状态使用各自原有的雾。

[返回数字维度](README.md)
