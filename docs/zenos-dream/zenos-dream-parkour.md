# 芝诺之梦：三段跑酷与悖论集合

适用MC1.21.1 / NeoForge构建及最低21.1.248 / Java21。遭遇战五波结束后生成同一张共享地图；无新维度、方块或物品注册。跑酷氛围使用独立下行负载，不改既有网络编码。

## 原始模板与拼接

三份 NBT 保留原始尺寸、坐标、方块状态、组件及拼图数据，不含已保存的实体或结构方块。

模板文件为 `trials/zenos_dream_parkour_01.nbt`、`trials/zenos_dream_parkour_02.nbt` 和 `trials/zenos_dream_parkour_03.nbt`（相对 `data/mathmaster/structure/`）。生成与落点入口 `dimension/ZenosDreamParkour`，进度与领奖入口 `dimension/ZenosDreamParkourData`。

| 模板/同名模板池ID（省略mathmaster:） | 尺寸XYZ | 固定旋转后模板原点XYZ |
|---|---|---|
| `trials/zenos_dream_parkour_01` | 25×48×48 | (52,0,10) |
| `trials/zenos_dream_parkour_02` | 25×40×48 | (100,0,10) |
| `trials/zenos_dream_parkour_03` | 25×40×48 | (148,0,10) |

全部固定COUNTERCLOCKWISE_90绕Y旋转，不镜像；本地+Z转为世界+X，本地+X转为世界−Z。首段以本地基岩(10,0,1)对齐世界(53,0,0)。后两段由保存的拼图接口计算原点：上一出口位置沿其正面移一格，减去下一入口旋转后的本地坐标；用原生JigsawBlock.canAttach核对名称/目标与朝向，同时核对出口池ID。固定链不使用随机选关或随机根朝向，不受自然结构距离筛选影响。

四个接口依次是01_out→02_in、02_out→03_in（全名`mathmaster:parkour_…`），源中joint为rollable，固定旋转后仍保持顶部向上。世界接口分别为(99,2,0)/(100,2,0)、(147,2,0)/(148,2,0)，两组各相邻一格。所有拼图方块按其final_state变为空气，不留可交互拼图方块。

三池各一个等权single_pool_element，rigid投影，processor_list为`mathmaster:zenos_dream_parkour`，只忽略模板空气，不清掉维度水层或玩家额外建设。实际放置使用原生PoolElementStructurePiece/SinglePoolElement；预先验证三池、连接、四个基岩锚点与完整包围盒，随后按固定顺序放置。不是自然生成结构，不注册structure/structure_set；不能用`/place structure`定位或触发这张地图。

## 生成时机与持久化

遭遇战complete后，包括旧存档已完成但还没有地图的情况，自动开始。地图包围范围X=52～195、Z=−14～10、Y=0～47（后两段最高保存至39）；分20个区块（chunkX=3～12、chunkZ=−1～0），每次梦境LevelTick.Post最多处理一个区块。同一块内所有相交模板都完成后才提交游标。没有永久强制加载票据，不重置遭遇战，不要求仍有合格玩家才继续生成。

保存已完成区块游标，正常卸载/停服/重启续建尚未完成的部分；游标20后不重新放置、不修补被改动/挖空的地图。所有区块完成才自动激活第三点，避免把入场或落水返回引到半张赛道。每次推进在写世界前重新核对模板接口与锚点；不自动修正损坏的源资源或人为篡改的生成记录。

## 第三至第五存档点

| 编号/用途 | 基岩XYZ | 返回脚点XYZ | 激活 |
|---|---|---|---|
| 3：赛道起点 | (53,0,0) | (53.5,1,0.5) | 地图完整生成后自动 |
| 4 | (99,1,0) | (99.5,2,0.5) | 存活生存/冒险玩家脚点距返回脚点≤2 |
| 5 | (148,1,0) | (148.5,2,0.5) | 同上 |
| 通关出口，不是存档点 | (195,7,0) | 顶部Y=8 | 本人实际踩上 |

第四/五点为三维球形距离、包含2格边界，不要求踩实/视线；创造、旁观、死亡或非玩家不激活，且对应基岩必须仍然存在。进度全服共享并只向前，不要求每人分别触发；到较早位置不会回退，第三点的自动恢复也不降级已激活的第四/五点。终点不登记第六点。

陀螺/管理员enter/其他原生入场和污染水60已加载tick返回都读取最新共享脚点。第三点以后落水返回不再等待数字5实体就绪；第一/二点保留原有坐标、资格及实体承载逻辑。死亡仍保留物品/经验并正常外界重生，离线仍按原入场位置返回，不把跑酷点当外界重生点。

## 通关与奖励

管理员可用`/zenodream reset`重开整个梦境；清除本轮完成/待发记录后可以再次领奖，已获得的物品不收回。具体恢复范围与分批规则见[重置专题](zenos-dream-reset.md)。

地图ready、遭遇战complete且玩家为存活生存/冒险模式时，原生onGround且getOnPos为终点基岩才完成。飞过、仅靠近、不在顶部或基岩被替换均不触发。通过原托管leave仅将踩到终点的本人返回其原入场维度/精确XYZ及朝向；其他玩家继续。传送被保护事件取消时，保留返回记录和领奖资格，不发奖励、不记录成功，下次仍可尝试。

首次成功返回后按UUID登记通关，免费奖励1个悖论集合。完成和待发状态不依赖背包中是否仍有物品，死亡、换维度、重登或服务器重启不重置。发放优先合并同组件的未满堆，再放主背包空槽；满包时保留待发，玩家在外界存活且腾出空间后自动补发。待发跨死亡原生clone和重启保留。

已通关玩家再次踩上终点时打开 `mathmaster:zenos_dream_exit` 确认窗口。选择「兑换并返回」可用1颗钻石换1个悖论集合，选择「直接返回」或按 Esc 免费离开。钻石不足、背包放不下或传送被取消时显示原因，可重新选择。主背包只剩支付钻石占用的位置时，若该槽只有1颗钻石，兑换可使用扣费后腾出的槽位。服务端始终核对终点与通关资格，在成功返回后才扣费和发放。菜单使用原生按钮包与菜单数据槽，入口 `menu/ZenosDreamExitMenu`、`client/ZenosDreamExitScreen`。

悖论集合沿用 `mathmaster:set`，CUSTOM_DATA `mathmaster_set_type:"paradox"`，中文“悖论集合”/英文“Paradox Set”；64 堆叠，沿用原模型、纹理、防火和熔岩漂浮。主副手均可右键开启，消耗 1 个集合并固定获得 1 枚悖论徽记（`mathmaster:paradox_emblem`）。奖励优先放入背包，放不下时在玩家身边掉落；掉落被取消则保留集合。徽记防火、单枚存放，可从 MathMaster 创造页取得，在[数学殿堂](../mathematics-hall.md)向数字 4 成功发起挑战时交出 1 枚。源码入口为 `item/SetItem#use`、`init/ModItems`，奖励表为 `mathmaster:rewards/paradox_set`。管理测试可用：

```mcfunction
/give @s mathmaster:set[minecraft:custom_data={mathmaster_set_type:"paradox"}]
```

## 清场后的天气与音乐

踩终点基岩成功返回时，保留本人正在播放的跑酷音流，在外界约3秒线性渐出至0后释放；不延迟传送或发奖，不从头重播，不影响仍在梦境中的其他玩家。服务端在原版跨维度包之前发送独立`mathmaster:zenos_dream_exit_music`（一个boolean exiting）；传送被取消时紧接发送false，取消渐出并继续原音乐，不消耗通关/领奖资格。该事件不写存档，旧音乐/天气负载布局保持。

MC1.21.1的Minecraft.setLevel会经updateScreenAndTick调用SoundManager.stop→SoundEngine.stopAll。客户端只在“终点渐出已经开始＋本次setLevel离开梦境”的这次声音清理中，临时取出唯一跑酷声道及其播放索引，让原版照常清理其他声音/队列，再放回原声道继续渐出；先flush声音线程，检查声道仍存活，避免释放后的句柄被恢复。死亡、断线、普通离场、设备/资源重载及音量关闭仍可立即清理；没有已经实际启动的音流时不额外播放尾声。渐出期间继续抑制原版背景音乐，结束释放控制。入口`client/ZenosDreamMusicController`、`ritual/ZenosDreamMusicSequence#fadeOut/cancelFade`、`mixin/client/DreamMusicTransferMixin/DreamMusicSoundEngineMixin/DreamMusicChannelsAccess`、`network/ZenosDreamExitMusicPayload`、`dimension/ZenosDreamParkour#finish`。此过程沿用已有音频资源。

地图就绪同tick从X=0启动共享黑雾，每秒1格、提前4格自动开放下一点，在X=144永久停止；接触每秒20%最大生命且不受护甲/抗性/吸收/免伤抵挡。范围、渲染限制和保存/同步见[黑雾追逐专题](zenos-dream-black-fog.md)。原有天气和音乐规则如下。

天气由本存档共享的遭遇战complete决定：第五波最后一只怪物确认清场后开始转阴，不在遭遇战中提前触发，不等待地图全部生成。旧已完成三波同样按已完成处理。客户端约5秒渐变到暗蓝灰天空，顶部`#25283E`、水平`#4A5267`、下方`#30364B`；地形雾远界从80渐变至72格，不提高原雾远界。无方块光时最多降低30%光照，满方块光保持，夜视/gamma仍由原版后续处理，保留水中/失明/黑暗视野。

转阴后首次闪电约3秒，此后每4～7秒一处，在各自玩家周围水平32～48格、Y=−3处出现。使用客户端原版LightningBolt渲染/雷声，只存在本地，visualOnly=true；无服务端雷击、伤害、点火、生物转化、避雷针或铜块变化，不改地图方块，不加区块票据。原版闪电多次闪烁保留，客户端“隐藏闪电闪光”设置仍生效；雷声走天气音量。最多保留一处闪电，即使落点区块未tick也在60个客户端tick内清理，死亡暂停新闪电，退出清理。本地随机位置/节奏不做多人同步。

地图20区块全部就绪后，存活梦境玩家循环播放`The Hunt Never Ends`，不要求走上某个特定赛道方块；第五波原Boss音乐及其既有胜利尾段优先，释放音乐后本曲约1秒渐入，不覆盖尾段。声音ID `mathmaster:music.zenos_dream.parkour`，生产`assets/mathmaster/sounds/music/zenos_dream/the_hunt_never_ends.ogg`，stream=true/原生音流循环。保留完整153.2秒，双声道44.1kHz Vorbis q2，1,659,371字节（约1.58 MiB），20ms入/60ms出，解码峰值约−3.1dB。

音乐复用`ZenosDreamMusicSequence`真实启动后渐入、5秒启动超时/2秒重试策略，跑酷和前四波只持有各自一个音流。音乐/主音量关闭、死亡、退出世界或普通离开梦境清理（终点正常离场为3秒渐出）；重新进入/加入已完成场地恢复当前天气与跑酷音乐，从本地曲首开始，不同步全服播放位置。暂停不推进本地天气/音乐过渡。

服务端从既有complete/ready派生状态，不追加SavedData或改全局原版天气。独立下行`mathmaster:zenos_dream_atmosphere`依次写两个boolean：storm、music；仅变化发送，登录/重生/换维度强制同步。离开梦境为false/false，死亡仍在梦境时保留天气但music=false；断线清客户端状态，停服清服务端发送缓存。旧`zenos_dream_music`仍恰好一个boolean，不追加字段。

入口：`dimension/ZenosDreamAtmosphere`、`network/ZenosDreamAtmospherePayload`、`client/ZenosDreamAtmosphereController/ZenosDreamEffects/ZenosDreamSky/ZenosDreamMusicController`、`init/ModSounds`。

## 保存字段与入口

原`mathmaster_zenos_dream_progress`保留`first_activated/second_activated`，追加int `parkour_checkpoint`，有效0/3/4/5；缺失为0，1/2视为0，超过5限幅5。≥3时视作第一/二点已激活；不覆盖旧两点状态和返回附件。

新梦境SavedData `mathmaster_zenos_dream_parkour`：int `placed_chunks`限幅0～20；Compound列表`completed/pending`各项UUID `id`。缺失按0/空列表，去重；pending仅接受同属completed的UUID。completed 登记本轮首次成功返回，pending仅表示尚未送入背包的1件奖励，发放后删除pending、不删除completed。不另存物品快照，不改旧附件或网络编码。此游标针对固定三份模板；更新地图资产时保留已保存的游标，避免覆盖玩家世界。

Java入口相对`src/main/java/com/freshfish/mathmaster/`：`dimension/ZenosDreamParkour`（固定拼接/分块生成、附近激活、脚踩终点/发奖）、`ZenosDreamParkourData`（游标/完成UUID）、`ZenosDreamProgress`（共享点）、`ZenosDreamCheckpoints`（玩家tick及触水返回）、`ZenosDreamEncounter#advance`（清场衔接）、`item/SetItem#createParadox/isParadox/getName`（类型/名称）。

## 测试要点

- 分别在地图生成中途和第 20 个区块完成后重启，核对拼图连接、游标、共享存档点及既有方块。检查触水、离线、死亡、终点返回被取消和满背包时的奖励记录。
- 多人分别完成首次通关与重复兑换，检查钻石扣除和未发奖励恢复。游戏内核对各段接缝、可达性、黑雾追逐、天气过渡、雷声密度与音乐循环。
