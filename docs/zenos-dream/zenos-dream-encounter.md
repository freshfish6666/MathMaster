# 芝诺之梦：五波混合遭遇战

MC1.21.1 / NeoForge构建及最低21.1.248 / Java21。复用共享维度、数字5、原生怪物/Boss、触水返回及三段跑酷，无新怪物注册。

## 开场、人数和波次

每个玩家首次实际成功进入梦境，仅向本人发送“你也是来找它的吗？”，按UUID保存，重复进出/死亡/重启不重复。第二存档点激活后，固定数字5就绪且有合格玩家时开波。

n为开波时梦境内存活、未移除的生存/冒险玩家总数；创造、旁观、死亡和维度外玩家排除。每波开始一次性固定完整种类/数量/UUID名单，生成后不随人员进出改变，不加IQ强化或随机buff。乘法使用long避免极大人数溢出。

| 波 | 名单 | 单人总数 | 双人总数 | 三人及以上 |
|---|---|---:|---:|---:|
| 1 | 僵尸min(6,3n)、数字9 min(5,2n) | 5 | 10 | 11 |
| 2 | 骷髅min(5,2n)、骷髅恶魔min(4,2n) | 4 | 8 | 9 |
| 3 | 僵尸min(8,4n)、数字9 min(7,3n)、数字8 min(5,2n)、数字7固定1 | 10 | 19 | 21 |
| 4 | 数字7 min(3,2n)、数字6固定1 | 3 | 4 | 4 |
| 5 | 几何持有者min(2,n) | 1 | 2 | 2 |

原生属性、护甲、攻击/阶段技能、正常掉落/经验保持；骷髅配普通弓，僵尸为成年基础个体，不随机生骑乘者，不拾取地面装备。第五波Boss保持正常脱战回血及几何集合掉落，没有增加Boss生命或额外奖励。

## 生成与清场

围绕第二点脚心(27,1,0)，水平半径≤10格内分散取点，脚底Y∈[2,3)。检查已加载且已恢复实体数据的区块、原生碰撞、距任何存活玩家至少2格、与其他存活非数字5生物的间隔；死亡残留体不参与额外间距检查。空间不足或生成被取消时保留该种类/UUID的槽位重试，不缩减、不空波跳过。

每个梦境服务端 tick 最多为4个槽位寻找落点，每个槽位最多尝试40处。失败槽位间隔8～12个运行中的遭遇战 tick 再试，由槽位 UUID 错开，等待期间其他槽位仍可生成。重试计时仅在运行期使用。

只有全部槽位结算才清场；未生成、仍存活、卸载等待或死亡被取消的个体都阻止跳波。前四波清场后等待60个服务端tick（正常3秒）才开下一波。无人或和平暂停新波、倒计时和远离兜底，保留已过时间及当前怪物；全员死亡/离线/重启不重刷已杀者。第五波必须两只Boss都确认死亡（若n=1则一只）后才complete，随后生成[跑酷地图](zenos-dream-parkour.md)，完整生成才激活第三点。

逐UUID使用原生实体存档，生命、阶段、名称、装备与位置由实体保存，不保存第二份快照。DYING/KILLED才认定确认死亡；取消/复活或仅健康值0不算。明确实际移除可结算，区块卸载/暂停追踪不算。污染水返回仍保持原实体且不回满生命，期间算存活。

每槽保存最近区块；缺UUID时仅在对应原生实体数据恢复并进入实体tick状态后判缺失，否则续短期POST_TELEPORT半径2票据等待。最多21个已知槽位，不扫描全维度，无人不刷新票据。离中心>64格连续200个有合格玩家检查tick后，先移除再按既有防卡关规则结算；返回范围清远离计时，正常落水3秒返回不会触发10秒兜底。已结算或旧波个体重载、波次个体跨维度加入仍拒绝，避免下一波后旧怪回来。

## 持续仇恨

仅本次SavedData登记的未结算UUID且带波次标记者受控制。一只同一时刻追一名合格玩家，原目标有效时保留，否则取最近者；清目标/误选非玩家/距离/遮挡不能消除该身份的仇恨。9/8/7沿用代数之环数字化免疫，不扩大到数字6、原版怪或Boss。

波次恶魔不按普通24格/遮挡100tick脱战；几何持有者的波次个体不按普通48格丢失追击。两者原生技能的视线、射程、高度、冷却和伤害不扩张；普通实例不受影响。只对登记个体禁止日照自燃、自然/和平消失，没有全局火焰免疫。

## 音乐和资源体积

前四波从第一波开始连续循环mortal_variations，3秒波间不重头。第五波停止本曲，以约1秒淡出交给既有几何持有者音乐控制；两只Boss沿用现有单主音乐对象，不叠放两份Boss曲。死亡、退出维度、断开或声音滑块关闭会停止本曲，重新入场按当前服务器阶段接入；后来加入无需等下一波，播放从本地曲目开头开始，不做全服播放位置或节拍同步。

`assets/mathmaster/sounds/music/zenos_dream/mortal_variations.ogg` 长 128.52 秒，采用双声道 44.1 kHz Vorbis q2，文件大小为 1,321,669 字节（约 1.26 MiB）。开头 20 ms 渐入，结尾 60 ms 渐出，解码峰值约 −3.3 dB。

声音ID `mathmaster:music.zenos_dream.encounter`，sounds.json设stream=true，原生循环音流，不每tick重新播放。客户端音流启动后才渐入，加载失败5秒超时、2秒后有限频率重试，意外停止也可恢复；世界加载中的服务器阶段不因短暂无玩家实体而丢失。Boss音乐优先，原版背景音乐在本曲持有时抑制。

第五波确认全部清场后天气才开始转阴；地图完全生成后接入跑酷曲`The Hunt Never Ends`，既有Boss胜利尾段优先。重新进入保留完成后的氛围，详见[跑酷专题](zenos-dream-parkour.md#清场后的天气与音乐)。前四波和第五波战斗中的天空规则不变。

## 保存与网络兼容

沿用SavedData `mathmaster_zenos_dream_encounter`：wave限幅0～5、wave_size限幅0～21、intermission限幅0～60、complete；greeted内UUID保持。members最多21项，各保留原id/spawned/resolved/chunk/far_ticks，追加字符串kind（zombie/nine/skeleton/skeleton_demon/eight/seven/six/geometry_holder）。缺失或未知kind按旧波1/2/3回退僵尸/骷髅/恶魔，其他回退僵尸，不替换已恢复UUID实体。完整种类列表及UUID随槽位保存，不重算当前波。

已完成旧三波存档的complete保持，不重新开启或撤销跑酷/奖励进度；进行中的旧波保留原种类/数量/UUID，清场后按新表继续后续波次。原100tick波间剩余超过60时限幅60。怪物persistentData原int `mathmaster_zenos_dream_wave`保持，既有实体/物品/附件ID和网络字段顺序不改。

音乐新增独立下行负载`mathmaster:zenos_dream_music`，一个boolean playing。进入/重生/换维度时强制同步，常规玩家tick仅状态变化发送；离线/停服清服务器缓存，不写客户端存档。client handler在客户端入口绑定，专用服务端不加载声音类。原负载编码保持。

## 源码入口

Java相对`src/main/java/com/freshfish/mathmaster/`：`dimension/ZenosDreamWaves`数量与种类；`ZenosDreamEncounterData`名单/持久化；`ZenosDreamEncounter`生成/清场/恢复；`ZenosDreamEncounterMusic`阶段同步；`network/ZenosDreamMusicPayload`；`client/ZenosDreamMusicController`；`ritual/ZenosDreamMusicSequence`。

波次专属行为入口`mixin/DreamEncounterMobMixin`、`entity/ai/SkeletonDemonFlightGoal`、`entity/GeometryHolderEntity#customServerAiStep`。客户端/声音注册`MathMaster/MathMasterClient`、`init/ModSounds`。

## 测试要点

- 分别以 1 人、2 人和至少 3 人开波，检查 21 个槽位保存、数字化免疫、无人暂停和 60 tick 波间。跨区块卸载及重启后，核对原 Boss 生命、阶段和名称，分别击杀双 Boss 并确认掉落、清场和跑酷衔接。
- 对照普通几何持有者的回血、选敌和生命周期。测试音乐启动超时、重试、静音与 Boss 切换，游戏中另查多人混战、音量、循环接缝和性能。
